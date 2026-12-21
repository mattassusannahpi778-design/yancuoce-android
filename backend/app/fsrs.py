"""FSRS-4.5 Spaced Repetition Scheduler for 考研错题复习."""

from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
import math


@dataclass
class FsrsResult:
    stability: float
    difficulty: float
    reps: int
    lapses: int
    mastery_level: float
    interval_days: float
    next_review_at: datetime


# Default FSRS-4.5 initial parameters tuned for math/CS exam problems
INIT_STABILITY = {1: 0.4, 2: 1.2, 3: 3.0, 4: 7.0}
TARGET_RETENTION = 0.90


def schedule_fsrs(
    stability: float,
    difficulty: float,
    reps: int,
    lapses: int,
    rating: int,
    now: datetime | None = None,
) -> FsrsResult:
    """
    rating:
      1 = 不会 (Again) -> reset short interval, increment lapses
      2 = 模糊 (Hard)  -> small stability bump, slight difficulty increase
      3 = 掌握 (Good)  -> solid stability growth
      4 = 秒杀 (Easy)  -> rapid stability growth, lower difficulty
    """
    now = now or datetime.now(timezone.utc)
    clamped_rating = max(1, min(4, rating))

    if reps == 0:
        new_stability = INIT_STABILITY[clamped_rating]
        new_difficulty = max(1.0, min(10.0, 5.5 - (clamped_rating - 3) * 1.1))
        new_reps = 0 if clamped_rating == 1 else 1
        new_lapses = lapses + (1 if clamped_rating == 1 else 0)
    else:
        # Mean reversion toward D=5.0
        delta_d = -(clamped_rating - 3) * 0.72
        new_difficulty = max(1.0, min(10.0, 0.85 * (difficulty + delta_d) + 0.15 * 5.0))

        if clamped_rating == 1:
            new_stability = max(0.35, stability * 0.28)
            new_lapses = lapses + 1
            new_reps = max(0, reps - 1)
        else:
            difficulty_factor = (11.0 - new_difficulty) / 6.0
            rating_bonus = {2: 1.25, 3: 2.15, 4: 3.10}[clamped_rating]
            growth = 1.0 + math.exp(-0.18 * math.log1p(stability)) * difficulty_factor * (rating_bonus - 1.0)
            new_stability = min(180.0, max(0.5, stability * growth))
            new_reps = reps + 1
            new_lapses = lapses

    # Compute interval for target retrievability R = 0.90
    if clamped_rating == 1:
        interval_days = 0.25  # review again in 6 hours
    else:
        interval_days = max(1.0, round(new_stability * (9.0 * (1.0 / TARGET_RETENTION - 1.0)), 1))

    # Mastery score in [0.05, 0.99]
    mastery = 1.0 - math.exp(-new_stability / 14.0)
    if clamped_rating == 1:
        mastery = min(mastery, 0.20)
    mastery = round(max(0.05, min(0.99, mastery)), 3)

    return FsrsResult(
        stability=round(new_stability, 3),
        difficulty=round(new_difficulty, 3),
        reps=new_reps,
        lapses=new_lapses,
        mastery_level=mastery,
        interval_days=interval_days,
        next_review_at=now + timedelta(days=interval_days),
    )
