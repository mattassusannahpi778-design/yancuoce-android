export interface FormulaCard {
  id: string;
  no: number;
  module: string;
  tag: string;
  title: string;
  prompt: string;
  answer: string;
}

export interface FormulaDeck {
  id: string;
  title: string;
  subtitle: string;
  items: FormulaCard[];
}

export const FORMULA_DECKS: FormulaDeck[] = [
  {
    "id": "kaoyan-math-108",
    "title": "考研数学核心公式默写大全",
    "subtitle": "数二主干（1–97）· 附数一/数三高频（98–108）· 共 108 题",
    "items": [
      {
        "id": "f108-1",
        "no": 1,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "一阶三角",
        "prompt": "当 $x \\to 0$ 时，写出 $\\sin x$、$\\tan x$、$\\arcsin x$、$\\arctan x$ 的等价无穷小：",
        "answer": "$\\sin x \\sim x,\\quad \\tan x \\sim x,\\quad \\arcsin x \\sim x,\\quad \\arctan x \\sim x$"
      },
      {
        "id": "f108-2",
        "no": 2,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "一阶指数",
        "prompt": "当 $x \\to 0$ 时，写出 $e^x - 1$ 与 $a^x - 1\\;(a>0,a\\neq 1)$ 的等价无穷小：",
        "answer": "$e^x - 1 \\sim x;\\quad a^x - 1 \\sim x\\ln a\\;(a>0, a\\neq 1)$"
      },
      {
        "id": "f108-3",
        "no": 3,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "一阶对数",
        "prompt": "当 $x \\to 0$ 时，写出 $\\ln(1+x)$ 与 $\\log_a(1+x)\\;(a>0,a\\neq 1)$ 的等价无穷小：",
        "answer": "$\\ln(1+x) \\sim x;\\quad \\log_a(1+x) \\sim \\dfrac{x}{\\ln a}\\;(a>0,a\\neq 1)$"
      },
      {
        "id": "f108-4",
        "no": 4,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "一阶幂指/根式",
        "prompt": "当 $x \\to 0$ 时，写出 $(1+x)^\\alpha - 1$ 与特例 $\\sqrt[n]{1+x}-1$ 的等价无穷小：",
        "answer": "$(1+x)^\\alpha - 1 \\sim \\alpha x;\\quad \\text{特例 }\\sqrt[n]{1+x} - 1 \\sim \\dfrac{x}{n}$"
      },
      {
        "id": "f108-5",
        "no": 5,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "二阶余弦",
        "prompt": "当 $x \\to 0$ 时，$1 - \\cos x \\sim$ ______",
        "answer": "$1 - \\cos x \\sim \\dfrac{1}{2}x^2$"
      },
      {
        "id": "f108-6",
        "no": 6,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "二阶广义余弦",
        "prompt": "当 $x \\to 0$ 时，$1 - \\cos^\\alpha x \\sim$ ______",
        "answer": "$1 - \\cos^\\alpha x \\sim \\dfrac{\\alpha}{2}x^2$"
      },
      {
        "id": "f108-7",
        "no": 7,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "二阶对数差",
        "prompt": "当 $x \\to 0$ 时，$x - \\ln(1+x) \\sim$ ______",
        "answer": "$x - \\ln(1+x) \\sim \\dfrac{1}{2}x^2$"
      },
      {
        "id": "f108-8",
        "no": 8,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "二阶指数差",
        "prompt": "当 $x \\to 0$ 时，$e^x - 1 - x \\sim$ ______",
        "answer": "$e^x - 1 - x \\sim \\dfrac{1}{2}x^2$"
      },
      {
        "id": "f108-9",
        "no": 9,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "二阶一般指数差",
        "prompt": "当 $x \\to 0$ 时，$a^x - 1 - x\\ln a \\sim$ ______（$a>0, a\\neq 1$）",
        "answer": "$a^x - 1 - x\\ln a \\sim \\dfrac{(\\ln a)^2}{2}x^2\\;(a>0,a\\neq 1)$"
      },
      {
        "id": "f108-10",
        "no": 10,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "三阶高阶等价（正弦）",
        "prompt": "当 $x \\to 0$ 时，$x - \\sin x \\sim$ ______",
        "answer": "$x - \\sin x \\sim \\dfrac{1}{6}x^3$"
      },
      {
        "id": "f108-11",
        "no": 11,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "三阶高阶等价（正切）",
        "prompt": "当 $x \\to 0$ 时，$\\tan x - x \\sim$ ______",
        "answer": "$\\tan x - x \\sim \\dfrac{1}{3}x^3$"
      },
      {
        "id": "f108-12",
        "no": 12,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "三阶高阶等价（反正弦）",
        "prompt": "当 $x \\to 0$ 时，$\\arcsin x - x \\sim$ ______",
        "answer": "$\\arcsin x - x \\sim \\dfrac{1}{6}x^3$"
      },
      {
        "id": "f108-13",
        "no": 13,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "三阶高阶等价（反正切）",
        "prompt": "当 $x \\to 0$ 时，$x - \\arctan x \\sim$ ______",
        "answer": "$x - \\arctan x \\sim \\dfrac{1}{3}x^3$"
      },
      {
        "id": "f108-14",
        "no": 14,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "三阶高阶等价（切弦差）",
        "prompt": "当 $x \\to 0$ 时，$\\tan x - \\sin x \\sim$ ______",
        "answer": "$\\tan x - \\sin x \\sim \\dfrac{1}{2}x^3$"
      },
      {
        "id": "f108-15",
        "no": 15,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "第一重要极限及推广",
        "prompt": "写出 $\\lim\\limits_{u\\to 0}\\dfrac{\\sin u}{u}$ 及对数、指数推广极限：",
        "answer": "$\\lim\\limits_{u\\to 0}\\dfrac{\\sin u}{u}=1;\\quad \\lim\\limits_{x\\to 0}\\dfrac{\\ln(1+x)}{x}=1,\\quad \\lim\\limits_{x\\to 0}\\dfrac{e^x-1}{x}=1$"
      },
      {
        "id": "f108-16",
        "no": 16,
        "module": "一、等价无穷小与重要极限",
        "tag": "通用",
        "title": "第二重要极限与 1^∞ 快捷公式",
        "prompt": "写出 $e$ 的两种极限定义，以及 $\\lim \\alpha(x)=0,\\;\\lim \\beta(x)=\\infty$ 且 $\\lim \\alpha(x)\\beta(x)=A$ 时的 $1^\\infty$ 快捷公式：",
        "answer": "$$\\lim_{u\\to 0}(1+u)^{1/u}=\\lim_{x\\to\\infty}\\left(1+\\frac{1}{x}\\right)^x=e;\\qquad \\lim [1+\\alpha(x)]^{\\beta(x)}=e^{\\lim \\alpha(x)\\beta(x)}=e^A$$"
      },
      {
        "id": "f108-17",
        "no": 17,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "带皮亚诺余项的泰勒公式",
        "prompt": "设 $f(x)$ 在 $x_0$ 处具有 $n$ 阶导数，写出带皮亚诺余项的泰勒公式：",
        "answer": "$$f(x)=\\sum_{k=0}^{n}\\frac{f^{(k)}(x_0)}{k!}(x-x_0)^k + o\\big((x-x_0)^n\\big)$$"
      },
      {
        "id": "f108-18",
        "no": 18,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "带拉格朗日余项的泰勒公式",
        "prompt": "设 $f(x)$ 在含 $x_0$ 的区间内具有 $n+1$ 阶导数，存在 $\\xi$ 介于 $x_0$ 与 $x$ 之间，写出带拉格朗日余项的泰勒公式：",
        "answer": "$$f(x)=\\sum_{k=0}^{n}\\frac{f^{(k)}(x_0)}{k!}(x-x_0)^k + \\frac{f^{(n+1)}(\\xi)}{(n+1)!}(x-x_0)^{n+1}$$"
      },
      {
        "id": "f108-19",
        "no": 19,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "指数函数展开",
        "prompt": "写出 $e^x$ 的麦克劳林展开式（至 $x^n$ 项及皮亚诺余项）：",
        "answer": "$$e^x = 1 + x + \\frac{x^2}{2!} + \\frac{x^3}{3!} + \\cdots + \\frac{x^n}{n!} + o(x^n)$$"
      },
      {
        "id": "f108-20",
        "no": 20,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "正弦函数展开",
        "prompt": "写出 $\\sin x$ 的麦克劳林展开式（至 $x^{2n+1}$ 项及余项）：",
        "answer": "$$\\sin x = x - \\frac{x^3}{3!} + \\frac{x^5}{5!} - \\cdots + (-1)^n \\frac{x^{2n+1}}{(2n+1)!} + o(x^{2n+1})$$"
      },
      {
        "id": "f108-21",
        "no": 21,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "余弦函数展开",
        "prompt": "写出 $\\cos x$ 的麦克劳林展开式（至 $x^{2n}$ 项及余项）：",
        "answer": "$$\\cos x = 1 - \\frac{x^2}{2!} + \\frac{x^4}{4!} - \\cdots + (-1)^n \\frac{x^{2n}}{(2n)!} + o(x^{2n})$$"
      },
      {
        "id": "f108-22",
        "no": 22,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "正切函数展开",
        "prompt": "写出 $\\tan x$ 的麦克劳林展开式（至 $x^5$ 项及余项）：",
        "answer": "$$\\tan x = x + \\frac{x^3}{3} + \\frac{2x^5}{15} + o(x^5)$$"
      },
      {
        "id": "f108-23",
        "no": 23,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "反正弦函数展开",
        "prompt": "写出 $\\arcsin x$ 的麦克劳林展开式（至 $x^5$ 项及余项）：",
        "answer": "$$\\arcsin x = x + \\frac{x^3}{6} + \\frac{3x^5}{40} + o(x^5)$$"
      },
      {
        "id": "f108-24",
        "no": 24,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "反正切函数展开",
        "prompt": "写出 $\\arctan x$ 的麦克劳林展开式（至 $x^{2n+1}$ 项及余项）：",
        "answer": "$$\\arctan x = x - \\frac{x^3}{3} + \\frac{x^5}{5} - \\cdots + (-1)^n \\frac{x^{2n+1}}{2n+1} + o(x^{2n+1})$$"
      },
      {
        "id": "f108-25",
        "no": 25,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "对数函数展开",
        "prompt": "写出 $\\ln(1+x)$ 的麦克劳林展开式（至 $x^n$ 项及余项）：",
        "answer": "$$\\ln(1+x) = x - \\frac{x^2}{2} + \\frac{x^3}{3} - \\cdots + (-1)^{n-1}\\frac{x^n}{n} + o(x^n)$$"
      },
      {
        "id": "f108-26",
        "no": 26,
        "module": "二、泰勒/麦克劳林展开",
        "tag": "通用",
        "title": "几何型与广义二项式展开",
        "prompt": "分别写出 $\\dfrac{1}{1-x}$、$\\dfrac{1}{1+x}$ 与 $(1+x)^\\alpha$ 的 $n$ 阶麦克劳林展开式：",
        "answer": "$$\\frac{1}{1-x}=1+x+x^2+\\cdots+x^n+o(x^n),\\qquad \\frac{1}{1+x}=1-x+x^2-\\cdots+(-1)^n x^n+o(x^n)$$ $$(1+x)^\\alpha = 1 + \\alpha x + \\frac{\\alpha(\\alpha-1)}{2!}x^2 + \\cdots + \\frac{\\alpha(\\alpha-1)\\cdots(\\alpha-n+1)}{n!}x^n + o(x^n)$$"
      },
      {
        "id": "f108-27",
        "no": 27,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "导数定义",
        "prompt": "写出 $f(x)$ 在 $x_0$ 处导数 $f'(x_0)$ 的两种常用极限定义：",
        "answer": "$$f'(x_0)=\\lim_{\\Delta x\\to 0}\\frac{f(x_0+\\Delta x)-f(x_0)}{\\Delta x}=\\lim_{x\\to x_0}\\frac{f(x)-f(x_0)}{x-x_0}$$"
      },
      {
        "id": "f108-28",
        "no": 28,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "基本求导表",
        "prompt": "补全常用初等函数导数：$(x^\\alpha)'$、$(a^x)'$、$(\\log_a x)'$、$(\\tan x)'$、$(\\cot x)'$、$(\\sec x)'$、$(\\csc x)'$：",
        "answer": "$(x^\\alpha)'=\\alpha x^{\\alpha-1},\\quad (a^x)'=a^x\\ln a,\\quad (\\log_a x)'=\\dfrac{1}{x\\ln a},\\quad (\\tan x)'=\\sec^2 x,\\quad (\\cot x)'=-\\csc^2 x,\\quad (\\sec x)'=\\sec x\\tan x,\\quad (\\csc x)'=-\\csc x\\cot x$"
      },
      {
        "id": "f108-29",
        "no": 29,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "反三角求导",
        "prompt": "写出 $(\\arcsin x)'$、$(\\arccos x)'$、$(\\arctan x)'$、$(\\operatorname{arccot} x)'$：",
        "answer": "$(\\arcsin x)'=\\dfrac{1}{\\sqrt{1-x^2}},\\quad (\\arccos x)'=-\\dfrac{1}{\\sqrt{1-x^2}},\\quad (\\arctan x)'=\\dfrac{1}{1+x^2},\\quad (\\operatorname{arccot} x)'=-\\dfrac{1}{1+x^2}$"
      },
      {
        "id": "f108-30",
        "no": 30,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "反函数一阶与二阶导",
        "prompt": "设 $y=f(x)$ 的反函数为 $x=\\varphi(y)\\;(y'\\neq 0)$，写出 $\\dfrac{dx}{dy}$ 与 $\\dfrac{d^2x}{dy^2}$：",
        "answer": "$\\dfrac{dx}{dy}=\\dfrac{1}{y'},\\qquad \\dfrac{d^2x}{dy^2}=-\\dfrac{y''}{(y')^3}$"
      },
      {
        "id": "f108-31",
        "no": 31,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "参数方程一阶与二阶导",
        "prompt": "设 $\\begin{cases}x=\\varphi(t)\\\\ y=\\psi(t)\\end{cases}\\;(\\varphi'(t)\\neq 0)$，写出 $\\dfrac{dy}{dx}$ 与 $\\dfrac{d^2y}{dx^2}$：",
        "answer": "$$\\frac{dy}{dx}=\\frac{\\psi'(t)}{\\varphi'(t)};\\qquad \\frac{d^2y}{dx^2}=\\frac{d}{dt}\\!\\left(\\frac{\\psi'(t)}{\\varphi'(t)}\\right)\\cdot\\frac{1}{\\varphi'(t)}=\\frac{\\psi''(t)\\varphi'(t)-\\varphi''(t)\\psi'(t)}{[\\varphi'(t)]^3}$$"
      },
      {
        "id": "f108-32",
        "no": 32,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "常见 n 阶导数",
        "prompt": "写出 $(e^{ax})^{(n)}$、$(a^x)^{(n)}$、$[\\sin(ax+b)]^{(n)}$、$[\\cos(ax+b)]^{(n)}$、$[\\ln(ax+b)]^{(n)}$、$\\left(\\dfrac{1}{ax+b}\\right)^{(n)}$（$a\\neq 0$）：",
        "answer": "$(e^{ax})^{(n)}=a^n e^{ax},\\quad (a^x)^{(n)}=a^x(\\ln a)^n,\\quad [\\sin(ax+b)]^{(n)}=a^n\\sin\\!\\left(ax+b+\\dfrac{n\\pi}{2}\\right),\\quad [\\cos(ax+b)]^{(n)}=a^n\\cos\\!\\left(ax+b+\\dfrac{n\\pi}{2}\\right),\\quad [\\ln(ax+b)]^{(n)}=(-1)^{n-1}\\dfrac{(n-1)!\\,a^n}{(ax+b)^n},\\quad \\left(\\dfrac{1}{ax+b}\\right)^{(n)}=(-1)^n\\dfrac{n!\\,a^n}{(ax+b)^{n+1}}$"
      },
      {
        "id": "f108-33",
        "no": 33,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "莱布尼茨公式",
        "prompt": "设 $u,v$ 均 $n$ 阶可导，写出乘积 $(uv)^{(n)}$ 的展开公式：",
        "answer": "$$(uv)^{(n)} = \\sum_{k=0}^{n}\\mathrm{C}_n^k\\,u^{(n-k)}v^{(k)}$$"
      },
      {
        "id": "f108-34",
        "no": 34,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "切线与法线",
        "prompt": "写出曲线 $y=f(x)$ 在点 $(x_0,y_0)$ 处（$f'(x_0)\\neq 0$）的切线方程与法线方程：",
        "answer": "切线：$y-y_0 = f'(x_0)(x-x_0)$；法线：$y-y_0 = -\\dfrac{1}{f'(x_0)}(x-x_0)$"
      },
      {
        "id": "f108-35",
        "no": 35,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "曲率与曲率半径",
        "prompt": "写出直角坐标 $y=f(x)$ 与参数方程下曲线的曲率 $K$ 及曲率半径 $R$：",
        "answer": "$$K=\\frac{|y''|}{(1+y'^2)^{3/2}}=\\frac{|x'y''-x''y'|}{(x'^2+y'^2)^{3/2}};\\qquad R=\\frac{1}{K}\\;(K\\neq 0)$$"
      },
      {
        "id": "f108-36",
        "no": 36,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "极值与拐点第二充分条件",
        "prompt": "写出驻点 $f'(x_0)=0$ 判定极值，以及 $f''(x_0)=0$ 判定拐点（设三阶导存在）的条件：",
        "answer": "$f''(x_0)>0$ 取极小值，$f''(x_0)<0$ 取极大值；$f''(x_0)=0$ 且 $f'''(x_0)\\neq 0$ 时 $(x_0,f(x_0))$ 为拐点。"
      },
      {
        "id": "f108-37",
        "no": 37,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "三类渐近线",
        "prompt": "写出函数 $y=f(x)$ 的铅直、水平及斜渐近线（$y=ax+b$）的判定公式：",
        "answer": "铅直：$\\lim\\limits_{x\\to x_0^\\pm}f(x)=\\infty$；水平：$\\lim\\limits_{x\\to\\pm\\infty}f(x)=A$；斜：$a=\\lim\\limits_{x\\to\\pm\\infty}\\dfrac{f(x)}{x}\\;(\\neq 0),\\; b=\\lim\\limits_{x\\to\\pm\\infty}[f(x)-ax]$。"
      },
      {
        "id": "f108-38",
        "no": 38,
        "module": "三、导数、高阶导与几何应用",
        "tag": "通用",
        "title": "泰勒系数与高阶导 / 奇偶性",
        "prompt": "若 $f(x)=\\sum_{k=0}^n a_k x^k + o(x^n)$，写出 $f^{(n)}(0)$ 与系数关系，及偶函数/奇函数导数的奇偶性：",
        "answer": "$f^{(n)}(0)=n!\\,a_n$；偶函数的导函数是奇函数，奇函数的导函数是偶函数。"
      },
      {
        "id": "f108-39",
        "no": 39,
        "module": "四、微分中值定理",
        "tag": "通用",
        "title": "费马引理",
        "prompt": "设 $f(x)$ 在 $x_0$ 的某邻域内有定义，在 $x_0$ 处可导，且在 $x_0$ 处取得极值，则：",
        "answer": "$f'(x_0)=0$"
      },
      {
        "id": "f108-40",
        "no": 40,
        "module": "四、微分中值定理",
        "tag": "通用",
        "title": "罗尔定理",
        "prompt": "若 $f(x)$ 在 $[a,b]$ 连续、在 $(a,b)$ 可导，且满足 $f(a)=f(b)$，则结论为：",
        "answer": "至少存在一点 $\\xi\\in(a,b)$，使得 $f'(\\xi)=0$。"
      },
      {
        "id": "f108-41",
        "no": 41,
        "module": "四、微分中值定理",
        "tag": "通用",
        "title": "拉格朗日中值定理",
        "prompt": "若 $f(x)$ 在 $[a,b]$ 连续、在 $(a,b)$ 可导，写出商式与增量两种形式：",
        "answer": "存在 $\\xi\\in(a,b)$，使 $f'(\\xi)=\\dfrac{f(b)-f(a)}{b-a}$，等价于 $f(b)-f(a)=f'(\\xi)(b-a)$。"
      },
      {
        "id": "f108-42",
        "no": 42,
        "module": "四、微分中值定理",
        "tag": "通用",
        "title": "柯西中值定理",
        "prompt": "若 $f,g$ 在 $[a,b]$ 连续、在 $(a,b)$ 可导，且对任意 $x\\in(a,b)$ 有 $g'(x)\\neq 0$，则：",
        "answer": "存在 $\\xi\\in(a,b)$，使得 $\\dfrac{f(b)-f(a)}{g(b)-g(a)}=\\dfrac{f'(\\xi)}{g'(\\xi)}$。"
      },
      {
        "id": "f108-43",
        "no": 43,
        "module": "四、微分中值定理",
        "tag": "通用",
        "title": "泰勒中值定理应用时机",
        "prompt": "说明题目出现何种条件时优先使用泰勒中值定理（及拉格朗日余项/皮亚诺余项选择）：",
        "answer": "出现高阶导数（$f'', f'''$）或某点导数与区间端点函数值关系时用**拉格朗日余项**；求极限/阶数比较用**皮亚诺余项**。"
      },
      {
        "id": "f108-44",
        "no": 44,
        "module": "四、微分中值定理",
        "tag": "通用",
        "title": "积分第一中值定理",
        "prompt": "若 $f(x)$ 在 $[a,b]$ 上连续，写出积分第一中值定理及推广形式：",
        "answer": "$\\int_a^b f(x)\\,dx = f(\\xi)(b-a)$（若 $g(x)\\ge 0$ 且连续，则 $\\int_a^b f(x)g(x)\\,dx = f(\\xi)\\int_a^b g(x)\\,dx$）。"
      },
      {
        "id": "f108-45",
        "no": 45,
        "module": "四、微分中值定理",
        "tag": "通用",
        "title": "微分中值定理常用辅助函数",
        "prompt": "写出以下 4 类结论对应的辅助函数 $F(x)$（构造后用罗尔定理）：(1) $f'(\\xi)+p(\\xi)f(\\xi)=0$；(2) $f'(\\xi)g(\\xi)+f(\\xi)g'(\\xi)=0$；(3) $f'(\\xi)g(\\xi)-f(\\xi)g'(\\xi)=0$；(4) $f''(\\xi)f(\\xi)-[f'(\\xi)]^2=0$",
        "answer": "(1) $F(x)=f(x)e^{\\int p(x)\\,dx}$；(2) $F(x)=f(x)g(x)$；(3) $F(x)=\\dfrac{f(x)}{g(x)}$；(4) $F(x)=\\dfrac{f'(x)}{f(x)}$"
      },
      {
        "id": "f108-46",
        "no": 46,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "基本不定积分表",
        "prompt": "补全 $\\int x^\\alpha dx$、$\\int \\frac{1}{x}dx$、$\\int a^x dx$、$\\int \\sec^2 x\\,dx$、$\\int \\csc^2 x\\,dx$、$\\int \\sec x\\tan x\\,dx$：",
        "answer": "$\\int x^\\alpha dx=\\dfrac{x^{\\alpha+1}}{\\alpha+1}+C\\;(\\alpha\\neq -1),\\;\\int\\dfrac{1}{x}dx=\\ln|x|+C,\\;\\int a^x dx=\\dfrac{a^x}{\\ln a}+C,\\;\\int\\sec^2 x\\,dx=\\tan x+C,\\;\\int\\csc^2 x\\,dx=-\\cot x+C,\\;\\int\\sec x\\tan x\\,dx=\\sec x+C$"
      },
      {
        "id": "f108-47",
        "no": 47,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "含二次式基本积分表",
        "prompt": "补全 4 个高频公式（$a>0$）：$\\int\\frac{dx}{a^2+x^2}$、$\\int\\frac{dx}{x^2-a^2}$、$\\int\\frac{dx}{\\sqrt{a^2-x^2}}$、$\\int\\frac{dx}{\\sqrt{x^2\\pm a^2}}$：",
        "answer": "$$\\int\\frac{dx}{a^2+x^2}=\\frac{1}{a}\\arctan\\frac{x}{a}+C,\\qquad \\int\\frac{dx}{x^2-a^2}=\\frac{1}{2a}\\ln\\left|\\frac{x-a}{x+a}\\right|+C$$ $$\\int\\frac{dx}{\\sqrt{a^2-x^2}}=\\arcsin\\frac{x}{a}+C,\\qquad \\int\\frac{dx}{\\sqrt{x^2\\pm a^2}}=\\ln\\left|x+\\sqrt{x^2\\pm a^2}\\right|+C$$"
      },
      {
        "id": "f108-48",
        "no": 48,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "三角函数积分",
        "prompt": "补全 $\\tan x,\\;\\cot x,\\;\\sec x,\\;\\csc x$ 的不定积分：",
        "answer": "$\\int\\tan x\\,dx=-\\ln|\\cos x|+C,\\quad \\int\\cot x\\,dx=\\ln|\\sin x|+C,\\quad \\int\\sec x\\,dx=\\ln|\\sec x+\\tan x|+C,\\quad \\int\\csc x\\,dx=\\ln|\\csc x-\\cot x|+C$"
      },
      {
        "id": "f108-49",
        "no": 49,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "分部积分公式与选 u 口诀",
        "prompt": "写出分部积分公式及选 $u$ 的常见口诀（从前到后）：",
        "answer": "$\\int u\\,dv = uv - \\int v\\,du$；选 $u$ 口诀：**反、对、幂、指、三**。"
      },
      {
        "id": "f108-50",
        "no": 50,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "变限积分求导",
        "prompt": "设 $\\Phi(x)=\\int_{\\varphi(x)}^{\\psi(x)} f(t)\\,dt$（$f$ 连续，$\\varphi,\\psi$ 可导），写出 $\\Phi'(x)$：",
        "answer": "$\\Phi'(x) = f(\\psi(x))\\psi'(x) - f(\\varphi(x))\\varphi'(x)$"
      },
      {
        "id": "f108-51",
        "no": 51,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "牛顿-莱布尼茨公式",
        "prompt": "若 $F'(x)=f(x)$ 且 $f$ 在 $[a,b]$ 连续，写出牛顿-莱布尼茨公式：",
        "answer": "$\\int_a^b f(x)\\,dx = F(b)-F(a) = F(x)\\big|_a^b$"
      },
      {
        "id": "f108-52",
        "no": 52,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "奇偶与周期性质",
        "prompt": "写出 $[-a,a]$ 上奇偶函数积分，以及周期为 $T$ 的函数在一个周期上的积分性质：",
        "answer": "奇：$\\int_{-a}^a f(x)\\,dx=0$；偶：$\\int_{-a}^a f(x)\\,dx=2\\int_0^a f(x)\\,dx$；周期：$\\int_a^{a+T}f(x)\\,dx=\\int_0^T f(x)\\,dx$"
      },
      {
        "id": "f108-53",
        "no": 53,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "区间再现公式",
        "prompt": "写出 $\\int_a^b f(x)\\,dx$ 的区间再现公式，及 $\\int_0^\\pi x f(\\sin x)\\,dx$ 的常用结论：",
        "answer": "$$\\int_a^b f(x)\\,dx = \\int_a^b f(a+b-x)\\,dx;\\qquad \\int_0^\\pi x f(\\sin x)\\,dx = \\frac{\\pi}{2}\\int_0^\\pi f(\\sin x)\\,dx$$"
      },
      {
        "id": "f108-54",
        "no": 54,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "华里士（Wallis/点火）公式",
        "prompt": "写出 $I_n=\\int_0^{\\pi/2}\\sin^n x\\,dx=\\int_0^{\\pi/2}\\cos^n x\\,dx$ 在 $n$ 为正奇数与正偶数时的结果：",
        "answer": "$n$ 为奇数：$I_n=\\dfrac{n-1}{n}\\cdot\\dfrac{n-3}{n-2}\\cdots\\dfrac{2}{3}\\cdot 1$；$n$ 为偶数：$I_n=\\dfrac{n-1}{n}\\cdot\\dfrac{n-3}{n-2}\\cdots\\dfrac{1}{2}\\cdot\\dfrac{\\pi}{2}$"
      },
      {
        "id": "f108-55",
        "no": 55,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "定积分定义（黎曼和）",
        "prompt": "写出将 $[0,1]$ 等分为 $n$ 份及一般区间 $[a,b]$ 的定积分极限形式：",
        "answer": "$$\\lim_{n\\to\\infty}\\frac{1}{n}\\sum_{k=1}^n f\\!\\left(\\frac{k}{n}\\right)=\\int_0^1 f(x)\\,dx,\\qquad \\lim_{n\\to\\infty}\\frac{b-a}{n}\\sum_{k=1}^n f\\!\\left(a+\\frac{k(b-a)}{n}\\right)=\\int_a^b f(x)\\,dx$$"
      },
      {
        "id": "f108-56",
        "no": 56,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "无穷区间 p-判别",
        "prompt": "反常积分 $\\int_a^{+\\infty}\\dfrac{dx}{x^p}\\;(a>0)$ 何时收敛、何时发散？",
        "answer": "当 $p>1$ 时收敛，当 $p\\le 1$ 时发散。"
      },
      {
        "id": "f108-57",
        "no": 57,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "瑕积分 p-判别",
        "prompt": "瑕积分 $\\int_a^b\\dfrac{dx}{(x-a)^p}$ 何时收敛、何时发散？",
        "answer": "当 $p<1$ 时收敛，当 $p\\ge 1$ 时发散。"
      },
      {
        "id": "f108-58",
        "no": 58,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "平面图形面积",
        "prompt": "分别写出直角坐标（$x\\in[a,b],y_2\\ge y_1$）与极坐标（$\\theta\\in[\\alpha,\\beta]$）的面积公式：",
        "answer": "直角：$S=\\int_a^b [y_2(x)-y_1(x)]\\,dx$；极坐标：$S=\\dfrac{1}{2}\\int_\\alpha^\\beta r^2(\\theta)\\,d\\theta$"
      },
      {
        "id": "f108-59",
        "no": 59,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "旋转体体积",
        "prompt": "写出 $y=f(x)\\;(x\\in[a,b],a\\ge 0)$ 绕 $x$ 轴与绕 $y$ 轴（柱壳法）旋转的体积公式：",
        "answer": "绕 $x$ 轴：$V_x=\\pi\\int_a^b f^2(x)\\,dx$；绕 $y$ 轴：$V_y=2\\pi\\int_a^b x|f(x)|\\,dx$"
      },
      {
        "id": "f108-60",
        "no": 60,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "平面曲线弧长",
        "prompt": "写出直角坐标 $y=f(x)$、参数方程 $(x(t),y(t))$ 及极坐标 $r=r(\\theta)$ 的弧长积分：",
        "answer": "$$s=\\int_a^b\\sqrt{1+y'^2}\\,dx=\\int_\\alpha^\\beta\\sqrt{x'^2(t)+y'^2(t)}\\,dt=\\int_{\\theta_1}^{\\theta_2}\\sqrt{r^2(\\theta)+r'^2(\\theta)}\\,d\\theta$$"
      },
      {
        "id": "f108-61",
        "no": 61,
        "module": "五、积分与反常积分",
        "tag": "通用",
        "title": "旋转曲面侧面积",
        "prompt": "写出曲线 $y=f(x)\\;(x\\in[a,b])$ 绕 $x$ 轴旋转所得曲面的侧面积公式：",
        "answer": "$S_{\\text{侧}}=2\\pi\\int_a^b |f(x)|\\sqrt{1+f'^2(x)}\\,dx$"
      },
      {
        "id": "f108-62",
        "no": 62,
        "module": "五、积分与反常积分",
        "tag": "数二高频",
        "title": "物理应用（变力做功与水压力）",
        "prompt": "写出变力做功 $W$ 与液体对铅直平面的侧压力 $P$（水深 $h(y)$、宽 $w(y)$）积分公式：",
        "answer": "$W=\\int_a^b F(x)\\,dx;\\qquad P=\\rho g\\int_a^b h(y)\\,w(y)\\,dy$（其中 $\\rho$ 为液体密度）"
      },
      {
        "id": "f108-63",
        "no": 63,
        "module": "六、多元微分与二重积分",
        "tag": "通用",
        "title": "二元函数可微定义",
        "prompt": "写出 $z=f(x,y)$ 在 $(x_0,y_0)$ 处可微的等价极限式（$\\rho=\\sqrt{(\\Delta x)^2+(\\Delta y)^2}$）：",
        "answer": "$$\\lim_{\\rho\\to 0}\\frac{f(x_0+\\Delta x,y_0+\\Delta y)-f(x_0,y_0)-A\\Delta x-B\\Delta y}{\\sqrt{(\\Delta x)^2+(\\Delta y)^2}}=0,\\quad \\text{此时 }A=f'_x(x_0,y_0),\\;B=f'_y(x_0,y_0)$$"
      },
      {
        "id": "f108-64",
        "no": 64,
        "module": "六、多元微分与二重积分",
        "tag": "通用",
        "title": "可微逻辑关系",
        "prompt": "用「$\\Rightarrow$」或「$\\not\\Rightarrow$」串出偏导连续、可微、连续与偏导存在的关系：",
        "answer": "一阶偏导连续 $\\Rightarrow$ 可微 $\\Rightarrow$ 连续 且 偏导存在（逆命题一般均不成立）"
      },
      {
        "id": "f108-65",
        "no": 65,
        "module": "六、多元微分与二重积分",
        "tag": "通用",
        "title": "全微分与链式求导",
        "prompt": "写出 $z=f(x,y)$ 的全微分，以及 $z=f(u(x,y),v(x,y))$ 对 $x$ 的偏导公式：",
        "answer": "$dz=\\dfrac{\\partial z}{\\partial x}dx+\\dfrac{\\partial z}{\\partial y}dy;\\qquad \\dfrac{\\partial z}{\\partial x}=\\dfrac{\\partial f}{\\partial u}\\dfrac{\\partial u}{\\partial x}+\\dfrac{\\partial f}{\\partial v}\\dfrac{\\partial v}{\\partial x}$"
      },
      {
        "id": "f108-66",
        "no": 66,
        "module": "六、多元微分与二重积分",
        "tag": "通用",
        "title": "隐函数求导",
        "prompt": "写出 $F(x,y)=0$ 确定的 $\\dfrac{dy}{dx}$，及 $F(x,y,z)=0$ 确定的 $\\dfrac{\\partial z}{\\partial x},\\;\\dfrac{\\partial z}{\\partial y}$：",
        "answer": "$\\dfrac{dy}{dx}=-\\dfrac{F'_x}{F'_y}\\;(F'_y\\neq 0);\\qquad \\dfrac{\\partial z}{\\partial x}=-\\dfrac{F'_x}{F'_z},\\;\\dfrac{\\partial z}{\\partial y}=-\\dfrac{F'_y}{F'_z}\\;(F'_z\\neq 0)$"
      },
      {
        "id": "f108-67",
        "no": 67,
        "module": "六、多元微分与二重积分",
        "tag": "通用",
        "title": "二元无条件极值判别",
        "prompt": "设驻点 $(x_0,y_0)$ 处 $A=f''_{xx},\\;B=f''_{xy},\\;C=f''_{yy}$，写出四种判别结论：",
        "answer": "(1) $AC-B^2>0$ 且 $A>0$：极小值；(2) $AC-B^2>0$ 且 $A<0$：极大值；(3) $AC-B^2<0$：非极值；(4) $AC-B^2=0$：判别法失效（需另行判定）。"
      },
      {
        "id": "f108-68",
        "no": 68,
        "module": "六、多元微分与二重积分",
        "tag": "通用",
        "title": "条件极值·拉格朗日乘数法",
        "prompt": "写出求 $u=f(x,y,z)$ 在约束 $\\varphi(x,y,z)=0$（及 $\\psi(x,y,z)=0$）下可能极值点的步骤：",
        "answer": "构造拉格朗日函数 $L(x,y,z,\\lambda)=f(x,y,z)+\\lambda\\varphi(x,y,z)$（双约束则再加 $\\mu\\psi(x,y,z)$）；联立方程组 $L'_x=0,\\;L'_y=0,\\;L'_z=0,\\;L'_\\lambda=\\varphi(x,y,z)=0$ 解出所有驻点后比较函数值。"
      },
      {
        "id": "f108-69",
        "no": 69,
        "module": "六、多元微分与二重积分",
        "tag": "通用",
        "title": "闭区域最值流程",
        "prompt": "写出求连续函数 $f(x,y)$ 在有界闭区域 $D$ 上最大值与最小值的三步流程：",
        "answer": "① 求 $D$ 内部驻点及偏导不存在点；② 用代入法或拉格朗日乘数法求边界 $\\partial D$ 上的可能最值点；③ 汇总所有候选点比较 $f$ 值。"
      },
      {
        "id": "f108-70",
        "no": 70,
        "module": "六、多元微分与二重积分",
        "tag": "通用",
        "title": "二重积分对称性",
        "prompt": "说明 $D$ 关于 $y$ 轴对称、关于 $x$ 轴对称及轮换对称时的简化规则：",
        "answer": "关于 $y$ 轴对称：$x$ 奇积分为 $0$，偶为 $2$ 倍；关于 $x$ 轴对称：$y$ 奇积分为 $0$；轮换对称：$\\iint_D f(x,y)\\,d\\sigma = \\iint_D f(y,x)\\,d\\sigma$。"
      },
      {
        "id": "f108-71",
        "no": 71,
        "module": "六、多元微分与二重积分",
        "tag": "通用",
        "title": "二重积分极坐标转换",
        "prompt": "写出直角坐标与极坐标互换公式（$x=r\\cos\\theta,\\;y=r\\sin\\theta$）：",
        "answer": "$$\\iint_D f(x,y)\\,dx\\,dy = \\iint_D f(r\\cos\\theta, r\\sin\\theta)\\,r\\,dr\\,d\\theta\\quad(\\text{注意面积元素多乘一个 }r)$$"
      },
      {
        "id": "f108-72",
        "no": 72,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "可分离变量方程",
        "prompt": "对于 $\\dfrac{dy}{dx}=f(x)g(y)\\;(g(y)\\neq 0)$，写出分离变量后的积分通解形式：",
        "answer": "$\\int\\dfrac{dy}{g(y)}=\\int f(x)\\,dx + C$（注意检验 $g(y)=0$ 对应的常数解是否遗漏）"
      },
      {
        "id": "f108-73",
        "no": 73,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "一阶齐次方程",
        "prompt": "对于 $\\dfrac{dy}{dx}=f\\!\\left(\\dfrac{y}{x}\\right)$，写出换元及代换后的微分方程：",
        "answer": "令 $u=\\dfrac{y}{x}$（即 $y=ux$），则 $\\dfrac{dy}{dx}=u+x\\dfrac{du}{dx}$，化为 $x\\dfrac{du}{dx}=f(u)-u$（可分离变量）。"
      },
      {
        "id": "f108-74",
        "no": 74,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "一阶线性方程通解公式",
        "prompt": "对于 $y'+P(x)y=Q(x)$，分别写出齐次通解与非齐次通解公式：",
        "answer": "齐次（$Q\\equiv 0$）：$y=Ce^{-\\int P(x)\\,dx}$；非齐次：$y=e^{-\\int P(x)\\,dx}\\!\\left(\\int Q(x)e^{\\int P(x)\\,dx}\\,dx+C\\right)$"
      },
      {
        "id": "f108-75",
        "no": 75,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "伯努利（Bernoulli）方程",
        "prompt": "对于 $y'+P(x)y=Q(x)y^n\\;(n\\neq 0,1)$，写出换元与化简后的一阶线性方程：",
        "answer": "令 $z=y^{1-n}$，两边同乘 $(1-n)y^{-n}$ 得 $\\dfrac{dz}{dx}+(1-n)P(x)z=(1-n)Q(x)$。"
      },
      {
        "id": "f108-76",
        "no": 76,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "可降阶高阶方程三类",
        "prompt": "写出三类可降阶方程的标准降阶换元法：(1) $y^{(n)}=f(x)$；(2) $y''=f(x,y')$；(3) $y''=f(y,y')$",
        "answer": "(1) $y^{(n)}=f(x)$：逐次积分 $n$ 次；(2) 不显含 $y$：令 $p=y',\\;y''=p'$；(3) 不显含 $x$：令 $p=y',\\;y''=p\\dfrac{dp}{dy}$。"
      },
      {
        "id": "f108-77",
        "no": 77,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "线性方程解的结构",
        "prompt": "若 $y_1,y_2$ 为二阶非齐次线性方程特解，$Y$ 为对应齐次通解，写出解的结构与叠加原理：",
        "answer": "$y_1-y_2$ 是对应齐次方程的解；非齐次通解为 $y=Y+y^*$；叠加原理：$f_1+f_2$ 的特解为 $y_1^*+y_2^*$。"
      },
      {
        "id": "f108-78",
        "no": 78,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "二阶常系数齐次通解",
        "prompt": "方程 $y''+py'+qy=0$，特征方程 $r^2+pr+q=0$，写出 $\\Delta>0,\\;\\Delta=0,\\;\\Delta<0$ 三种通解：",
        "answer": "(1) $\\Delta>0$（$r_1\\neq r_2$）：$y=C_1 e^{r_1 x}+C_2 e^{r_2 x}$；(2) $\\Delta=0$（重根 $r$）：$y=(C_1+C_2 x)e^{rx}$；(3) $\\Delta<0$（$\\alpha\\pm\\beta i$）：$y=e^{\\alpha x}(C_1\\cos\\beta x+C_2\\sin\\beta x)$"
      },
      {
        "id": "f108-79",
        "no": 79,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "非齐次特解设定（I）",
        "prompt": "$f(x)=P_m(x)e^{\\lambda x}$（$Q_m(x)$ 为 $m$ 次一般多项式），写出特解 $y^*$ 形式及 $k$ 取值：",
        "answer": "$$y^*=x^k Q_m(x)e^{\\lambda x};\\quad k=\\begin{cases}0,&\\lambda\\text{ 不是特征根}\\\\ 1,&\\lambda\\text{ 是单特征根}\\\\ 2,&\\lambda\\text{ 是二重特征根}\\end{cases}$$"
      },
      {
        "id": "f108-80",
        "no": 80,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "非齐次特解设定（II）",
        "prompt": "$f(x)=e^{\\alpha x}[P_l(x)\\cos\\beta x + Q_n(x)\\sin\\beta x]\\;(m=\\max\\{l,n\\})$，写出 $y^*$ 形式及 $k$ 取值：",
        "answer": "$y^*=x^k e^{\\alpha x}\\big[R_m^{(1)}(x)\\cos\\beta x + R_m^{(2)}(x)\\sin\\beta x\\big]$；$k=0$（$\\alpha\\pm\\beta i$ 非特征根）或 $k=1$（是特征根）。"
      },
      {
        "id": "f108-81",
        "no": 81,
        "module": "七、常微分方程",
        "tag": "通用",
        "title": "欧拉（Euler）方程",
        "prompt": "对于 $x^2 y''+pxy'+qy=f(x)\\;(x>0)$，写出换元及 $xy',\\;x^2 y''$ 的替换（令 $D=\\frac{d}{dt}$）：",
        "answer": "令 $x=e^t\\;(t=\\ln x)$，则 $xy'=Dy,\\quad x^2y''=D(D-1)y$，化为常系数线性微分方程。"
      },
      {
        "id": "f108-82",
        "no": 82,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "行列式展开与拉普拉斯分块",
        "prompt": "写出按第 $i$ 行展开式及分块行列式 $\\begin{vmatrix}A&C\\\\O&B\\end{vmatrix}$ 与 $\\begin{vmatrix}O&A\\\\B&C\\end{vmatrix}$（$A$ 为 $m$ 阶，$B$ 为 $n$ 阶）：",
        "answer": "$$|A|=\\sum_{j=1}^n a_{ij}A_{ij};\\qquad \\begin{vmatrix}A&C\\\\O&B\\end{vmatrix}=|A||B|;\\qquad \\begin{vmatrix}O&A\\\\B&C\\end{vmatrix}=(-1)^{mn}|A||B|$$"
      },
      {
        "id": "f108-83",
        "no": 83,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "范德蒙德行列式",
        "prompt": "写出 $n$ 阶范德蒙德行列式 $V(x_1,x_2,\\dots,x_n)=|x_j^{i-1}|$ 的连乘结果：",
        "answer": "$$\\prod_{1\\le j<i\\le n}(x_i - x_j)\\quad(\\text{大下标减小的所有因子之积})$$"
      },
      {
        "id": "f108-84",
        "no": 84,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "伴随矩阵核心恒等式",
        "prompt": "设 $A$ 为 $n$ 阶方阵（$n\\ge 2$），写出 $AA^*$、$|A^*|$、$(A^*)^{-1}$ 及 $(A^*)^*$：",
        "answer": "$AA^*=A^*A=|A|E;\\quad |A^*|=|A|^{n-1};\\quad (A^*)^{-1}=\\dfrac{A}{|A|};\\quad (A^*)^*=|A|^{n-2}A$"
      },
      {
        "id": "f108-85",
        "no": 85,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "逆矩阵与分块求逆",
        "prompt": "写出 $(AB)^{-1}$、$(kA)^{-1}$ 及对角分块 $\\begin{pmatrix}A&O\\\\O&B\\end{pmatrix}^{-1}$ 与副对角 $\\begin{pmatrix}O&A\\\\B&O\\end{pmatrix}^{-1}$：",
        "answer": "$$(AB)^{-1}=B^{-1}A^{-1};\\;(kA)^{-1}=\\frac{1}{k}A^{-1};\\;\\begin{pmatrix}A&O\\\\O&B\\end{pmatrix}^{-1}=\\begin{pmatrix}A^{-1}&O\\\\O&B^{-1}\\end{pmatrix};\\;\\begin{pmatrix}O&A\\\\B&O\\end{pmatrix}^{-1}=\\begin{pmatrix}O&B^{-1}\\\\A^{-1}&O\\end{pmatrix}$$"
      },
      {
        "id": "f108-86",
        "no": 86,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "秩一矩阵幂",
        "prompt": "若 $A=\\alpha\\beta^T$（$\\alpha,\\beta$ 为 $n$ 维列向量），写出 $\\operatorname{tr}(A)$ 与 $A^k\\;(k\\ge 1)$：",
        "answer": "$\\operatorname{tr}(A)=\\beta^T\\alpha$，且 $A^k=(\\beta^T\\alpha)^{k-1}A\\;(k\\ge 1)$。"
      },
      {
        "id": "f108-87",
        "no": 87,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "矩阵秩的 6 条高频不等式",
        "prompt": "补全 $A_{m\\times s},\\;B_{s\\times n}$ 时的 6 条常用秩不等式/等式：",
        "answer": "(1) $r(A+B)\\le r(A)+r(B)$；(2) $r(AB)\\le \\min\\{r(A),r(B)\\}$；(3) $r(AB)\\ge r(A)+r(B)-s$；(4) 若 $AB=O$，则 $r(A)+r(B)\\le s$；(5) $r(A^TA)=r(AA^T)=r(A)$；(6) $\\max\\{r(A),r(B)\\}\\le r(A,B)\\le r(A)+r(B)$"
      },
      {
        "id": "f108-88",
        "no": 88,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "伴随矩阵的秩",
        "prompt": "设 $A$ 为 $n$ 阶方阵（$n\\ge 2$），写出 $r(A^*)$ 的分段公式：",
        "answer": "$$r(A^*)=\\begin{cases}n,& r(A)=n\\\\ 1,& r(A)=n-1\\\\ 0,& r(A)<n-1\\end{cases}$$"
      },
      {
        "id": "f108-89",
        "no": 89,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "线性相关与秩（可逆等价刻画）",
        "prompt": "写出 $n$ 阶方阵 $A$ 可逆（即 $|A|\\neq 0$）的 4 条以上等价刻画：",
        "answer": "$r(A)=n \\iff$ 行/列向量组线性无关 $\\iff Ax=0$ 只有零解 $\\iff 0$ 不是 $A$ 的特征值 $\\iff A$ 可表为初等矩阵乘积。"
      },
      {
        "id": "f108-90",
        "no": 90,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "齐次方程组解结构",
        "prompt": "写出 $A_{m\\times n}x=0$ 的基础解系含向量个数及通解形式：",
        "answer": "基础解系含 $n-r(A)$ 个线性无关解向量；通解为 $x=\\sum_{i=1}^{n-r(A)} k_i\\xi_i$。"
      },
      {
        "id": "f108-91",
        "no": 91,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "非齐次方程组的判定",
        "prompt": "写出 $A_{m\\times n}x=b$ 无解、唯一解、无穷多解的秩条件及通解结构：",
        "answer": "无解：$r(A)<r(A,b)$；唯一解：$r(A)=r(A,b)=n$；无穷多解：$r(A)=r(A,b)<n$；通解 $x=\\eta^*+\\sum k_i\\xi_i$。"
      },
      {
        "id": "f108-92",
        "no": 92,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "特征值性质与变形",
        "prompt": "设 $A$ 的特征值为 $\\lambda_1,\\dots,\\lambda_n$，写出迹、行列式关系及 $kA, A^m, A^{-1}, A^*, f(A)$ 的特征值：",
        "answer": "$\\sum\\lambda_i=\\operatorname{tr}(A),\\;\\prod\\lambda_i=|A|$；对应特征值：$k\\lambda_i,\\;\\lambda_i^m,\\;\\lambda_i^{-1},\\;|A|/\\lambda_i,\\;f(\\lambda_i)$"
      },
      {
        "id": "f108-93",
        "no": 93,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "相似对角化充要条件",
        "prompt": "写出 $n$ 阶方阵 $A$ 可相似对角化（$P^{-1}AP=\\Lambda$）的充要条件：",
        "answer": "$A$ 有 $n$ 个线性无关特征向量 $\\iff$ 每个 $k_i$ 重特征值 $\\lambda_i$ 满足 $n-r(\\lambda_i E-A)=k_i$。"
      },
      {
        "id": "f108-94",
        "no": 94,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "实对称矩阵与正交对角化",
        "prompt": "写出实对称矩阵 $A^T=A$ 的 4 条核心性质及正交对角化（$Q^TAQ=\\Lambda$）流程：",
        "answer": "性质：① 特征值全为实数；② 不同特征值的特征向量必正交；③ 必可正交相似对角化；④ 迹与行列式不变。\\n步骤：① 求特征值与特征向量；② 重根内施密特正交化；③ 全部单位化；④ 按列拼成正交阵 $Q$。"
      },
      {
        "id": "f108-95",
        "no": 95,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "正交矩阵判定",
        "prompt": "写出 $n$ 阶方阵 $Q$ 为正交矩阵的等价判定及性质：",
        "answer": "$Q^TQ=E \\iff Q^{-1}=Q^T$；且 $|Q|=\\pm 1$，行/列向量组为标准正交基。"
      },
      {
        "id": "f108-96",
        "no": 96,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "二次型合同与惯性定理",
        "prompt": "写出实对称矩阵 $A,B$ 合同（$\\exists$ 可逆 $C$ 使 $C^TAC=B$）的充要条件：",
        "answer": "$A$ 与 $B$ 的正惯性指数 $p$ 与负惯性指数 $q$ 分别相等（即规范形完全相同，且秩 $r=p+q$ 相等）。"
      },
      {
        "id": "f108-97",
        "no": 97,
        "module": "八、线性代数核心公式",
        "tag": "通用",
        "title": "正定矩阵判定",
        "prompt": "写出实对称矩阵 $A$（及二次型 $f=x^TAx$）正定的 5 个充要条件：",
        "answer": "① $\\forall x\\neq 0,\\;x^TAx>0$；② 特征值全大于 $0$；③ 正惯性指数 $p=n$；④ 各阶顺序主子式全 $>0$；⑤ $A$ 合同于 $E$（存在可逆 $C$ 使 $A=C^TC$）。"
      },
      {
        "id": "f108-98",
        "no": 98,
        "module": "附录、数一/数三高频补充",
        "tag": "数一/三",
        "title": "正项级数审敛",
        "prompt": "设 $\\sum u_n$ 为正项级数，写出比值审敛法（达朗贝尔）与根值审敛法（柯西）：",
        "answer": "$\\rho=\\lim\\limits_{n\\to\\infty}\\dfrac{u_{n+1}}{u_n}$ 或 $\\rho=\\lim\\limits_{n\\to\\infty}\\sqrt[n]{u_n}$：$\\rho<1$ 收敛，$\\rho>1$ 发散，$\\rho=1$ 不定。"
      },
      {
        "id": "f108-99",
        "no": 99,
        "module": "附录、数一/数三高频补充",
        "tag": "数一/三",
        "title": "p-级数与交错级数",
        "prompt": "写出 $p$-级数 $\\sum\\dfrac{1}{n^p}$ 敛散性及交错级数莱布尼茨条件：",
        "answer": "$\\sum\\dfrac{1}{n^p}$ 当 $p>1$ 收敛、$p\\le 1$ 发散；交错级数莱布尼茨条件：$u_n\\ge u_{n+1}$ 且 $\\lim\\limits_{n\\to\\infty}u_n=0$。"
      },
      {
        "id": "f108-100",
        "no": 100,
        "module": "附录、数一/数三高频补充",
        "tag": "数一/三",
        "title": "幂级数收敛半径",
        "prompt": "对于 $\\sum a_n x^n$，写出收敛半径 $R$ 的求法及边界特例：",
        "answer": "若 $\\rho=\\lim\\left|\\dfrac{a_{n+1}}{a_n}\\right|$ 或 $\\lim\\sqrt[n]{|a_n|}$，则 $R=\\dfrac{1}{\\rho}$（$\\rho=0$ 时 $R=+\\infty$；$\\rho=+\\infty$ 时 $R=0$）。"
      },
      {
        "id": "f108-101",
        "no": 101,
        "module": "附录、数一/数三高频补充",
        "tag": "数一",
        "title": "格林公式",
        "prompt": "$L$ 为闭区域 $D$ 的正向边界曲线，$P,Q$ 有一阶连续偏导，写出格林公式：",
        "answer": "$$\\oint_L P\\,dx + Q\\,dy = \\iint_D\\left(\\frac{\\partial Q}{\\partial x}-\\frac{\\partial P}{\\partial y}\\right)dx\\,dy$$"
      },
      {
        "id": "f108-102",
        "no": 102,
        "module": "附录、数一/数三高频补充",
        "tag": "数一",
        "title": "高斯公式",
        "prompt": "$\\Sigma$ 为空间闭区域 $\\Omega$ 的外侧边界曲面，$P,Q,R$ 有一阶连续偏导，写出高斯公式：",
        "answer": "$$\\iint_\\Sigma P\\,dy\\,dz + Q\\,dz\\,dx + R\\,dx\\,dy = \\iiint_\\Omega\\left(\\frac{\\partial P}{\\partial x}+\\frac{\\partial Q}{\\partial y}+\\frac{\\partial R}{\\partial z}\\right)dv$$"
      },
      {
        "id": "f108-103",
        "no": 103,
        "module": "附录、数一/数三高频补充",
        "tag": "数一",
        "title": "斯托克斯公式",
        "prompt": "$\\Gamma$ 为有向曲面 $\\Sigma$ 的边界曲线（右手定则定正向），写出斯托克斯公式：",
        "answer": "$$\\oint_\\Gamma P\\,dx+Q\\,dy+R\\,dz = \\iint_\\Sigma \\begin{vmatrix}dy\\,dz & dz\\,dx & dx\\,dy\\\\ \\frac{\\partial}{\\partial x} & \\frac{\\partial}{\\partial y} & \\frac{\\partial}{\\partial z}\\\\ P & Q & R\\end{vmatrix}$$"
      },
      {
        "id": "f108-104",
        "no": 104,
        "module": "附录、数一/数三高频补充",
        "tag": "数一",
        "title": "方向导数与梯度",
        "prompt": "写出函数 $u(x,y,z)$ 沿单位方向向量 $\\boldsymbol{l}=(\\cos\\alpha,\\cos\\beta,\\cos\\gamma)$ 的方向导数及梯度 $\\operatorname{grad}u$：",
        "answer": "$\\dfrac{\\partial u}{\\partial\\boldsymbol{l}}=u'_x\\cos\\alpha+u'_y\\cos\\beta+u'_z\\cos\\gamma=\\operatorname{grad}u\\cdot\\boldsymbol{l};\\qquad \\operatorname{grad}u=(u'_x,u'_y,u'_z)$"
      },
      {
        "id": "f108-105",
        "no": 105,
        "module": "附录、数一/数三高频补充",
        "tag": "数一",
        "title": "空间曲面切平面与法线",
        "prompt": "写出曲面 $F(x,y,z)=0$ 在点 $M_0(x_0,y_0,z_0)$ 处的切平面与法线方程：",
        "answer": "切平面：$F'_x(M_0)(x-x_0)+F'_y(M_0)(y-y_0)+F'_z(M_0)(z-z_0)=0$；法线：$\\dfrac{x-x_0}{F'_x(M_0)}=\\dfrac{y-y_0}{F'_y(M_0)}=\\dfrac{z-z_0}{F'_z(M_0)}$"
      },
      {
        "id": "f108-106",
        "no": 106,
        "module": "附录、数一/数三高频补充",
        "tag": "数一/三",
        "title": "常见离散型分布期望与方差",
        "prompt": "补全 0–1 分布 $B(1,p)$、二项分布 $B(n,p)$、泊松分布 $P(\\lambda)$、几何分布 $G(p)$ 的概率律、期望 $E(X)$ 与方差 $D(X)$：",
        "answer": "| 分布 | 概率律 $P(X=k)$ | 期望 $E(X)$ | 方差 $D(X)$ |\n|---|---|---|---|\n| 0–1 分布 $B(1,p)$ | $p^k(1-p)^{1-k}\\;(k=0,1)$ | $p$ | $p(1-p)$ |\n| 二项分布 $B(n,p)$ | $\\mathrm{C}_n^k p^k(1-p)^{n-k}$ | $np$ | $np(1-p)$ |\n| 泊松分布 $P(\\lambda)$ | $\\dfrac{\\lambda^k}{k!}e^{-\\lambda}\\;(k=0,1,\\dots)$ | $\\lambda$ | $\\lambda$ |\n| 几何分布 $G(p)$ | $(1-p)^{k-1}p\\;(k=1,2,\\dots)$ | $\\dfrac{1}{p}$ | $\\dfrac{1-p}{p^2}$ |"
      },
      {
        "id": "f108-107",
        "no": 107,
        "module": "附录、数一/数三高频补充",
        "tag": "数一/三",
        "title": "常见连续型分布期望与方差",
        "prompt": "补全均匀分布 $U(a,b)$、指数分布 $E(\\lambda)$、正态分布 $N(\\mu,\\sigma^2)$ 的概率密度 $f(x)$、期望 $E(X)$ 与方差 $D(X)$：",
        "answer": "| 分布 | 概率密度 $f(x)$ | 期望 $E(X)$ | 方差 $D(X)$ |\n|---|---|---|---|\n| 均匀分布 $U(a,b)$ | $\\dfrac{1}{b-a}\\;(a<x<b)$ | $\\dfrac{a+b}{2}$ | $\\dfrac{(b-a)^2}{12}$ |\n| 指数分布 $E(\\lambda)$ | $\\lambda e^{-\\lambda x}\\;(x>0)$ | $\\dfrac{1}{\\lambda}$ | $\\dfrac{1}{\\lambda^2}$ |\n| 正态分布 $N(\\mu,\\sigma^2)$ | $\\dfrac{1}{\\sqrt{2\\pi}\\sigma}e^{-\\frac{(x-\\mu)^2}{2\\sigma^2}}$ | $\\mu$ | $\\sigma^2$ |"
      },
      {
        "id": "f108-108",
        "no": 108,
        "module": "附录、数一/数三高频补充",
        "tag": "数一/三",
        "title": "数字特征与三大抽样分布",
        "prompt": "写出协方差 $\\operatorname{Cov}(X,Y)$、$D(X\\pm Y)$、相关系数 $\\rho_{XY}$ 以及 $\\chi^2(n),\\;t(n),\\;F(n_1,n_2)$ 的构造定义：",
        "answer": "$$\\operatorname{Cov}(X,Y)=E(XY)-E(X)E(Y);\\quad D(X\\pm Y)=D(X)+D(Y)\\pm 2\\operatorname{Cov}(X,Y);\\quad \\rho_{XY}=\\frac{\\operatorname{Cov}(X,Y)}{\\sqrt{D(X)D(Y)}}$$ $$\\chi^2(n)=\\sum_{i=1}^n X_i^2\\;(X_i\\stackrel{\\text{i.i.d.}}{\\sim}N(0,1));\\quad t(n)=\\frac{X}{\\sqrt{Y/n}}\\;(X\\sim N(0,1),Y\\sim\\chi^2(n));\\quad F(n_1,n_2)=\\frac{X/n_1}{Y/n_2}$$"
      }
    ]
  },
  {
    "id": "yijian-yixiang-26-01",
    "title": "26 考研数学一见一想（第一期）",
    "subtitle": "高频题眼条件反射 · 通用 1–39 题 + 数一/三专属 40–53 题 · 共 53 题",
    "items": [
      {
        "id": "yj-1",
        "no": 1,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "凑微分凑常数项",
        "prompt": "见 $\\displaystyle\\int_0^1 \\ln(x+1)\\,d(x^2)$，想：",
        "answer": "想：$\\displaystyle\\int_0^1 \\ln(x+1)\\,d(x^2 - 1)$（分部积分后 $(x^2-1)$ 与 $(x+1)$ 约去分母！）"
      },
      {
        "id": "yj-2",
        "no": 2,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "变限三角幂积分周期性",
        "prompt": "见 $n$ 为正整数，$\\displaystyle\\int_0^x \\sin^n t\\,dt$ 为周期函数，想：",
        "answer": "想：$n$ 必为**奇数**（偶次幂 $\\sin^{2k}t \\ge 0$ 积分严格单调增，不可能周期）。"
      },
      {
        "id": "yj-3",
        "no": 3,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "多元微分先代后求",
        "prompt": "见多元微分求导数或者求极限，后续操作和 $y$ 无关，想：",
        "answer": "想：**先代后求**（先代入固定的 $y_0$ 降为一元函数再求导/求极限）。"
      },
      {
        "id": "yj-4",
        "no": 4,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "代数余子式二次型化逆矩阵",
        "prompt": "见 $g(x_1,x_2,x_3)=\\displaystyle\\sum_{i=1}^3\\sum_{j=1}^3 \\frac{A_{ij}}{|A|}x_i x_j$，想：",
        "answer": "想：$g = x^T A^{-1} x$（因为 $A^{-1}=\\dfrac{A^*}{|A|}$）。"
      },
      {
        "id": "yj-5",
        "no": 5,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "常用三角不等式",
        "prompt": "见 $x>0$ 时，出现 $a\\sin 1,\\;a,\\;\\sin x,\\;x$ 等，想：",
        "answer": "想：$\\sin x < x$（$x>0$）。"
      },
      {
        "id": "yj-6",
        "no": 6,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "找间断点防漏点",
        "prompt": "见找间断点、无定义点处，想：",
        "answer": "想：**不着急化简**（先找原式全部无定义点，再分别求极限判类型）。"
      },
      {
        "id": "yj-7",
        "no": 7,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "被积函数含低次高次幂",
        "prompt": "见被积函数含 $\\square,\\;\\square^2,\\;\\square^3$（如 $x,x^2,x^3$ 或 $e^x,e^{2x},e^{3x}$），想：",
        "answer": "想：**凑高次**（凑微分将低次凑入 $d(\\text{高次})$）。"
      },
      {
        "id": "yj-8",
        "no": 8,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "文字最值信号",
        "prompt": "见「最」长、短、高、低、大、小等，想：",
        "answer": "想：**（多元）极值**（或条件极值）。"
      },
      {
        "id": "yj-9",
        "no": 9,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "向量分量之和矩阵化",
        "prompt": "见 $A\\eta$ 的各分量之和为 $a$，想：",
        "answer": "想：$(1,1,1)A\\eta = a$"
      },
      {
        "id": "yj-10",
        "no": 10,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "根式加减",
        "prompt": "见 $\\sqrt{\\phantom{xxx}} \\pm \\square$，想：",
        "answer": "想：**有理化**（分子或分母有理化）。"
      },
      {
        "id": "yj-11",
        "no": 11,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "定积分定义取点位置",
        "prompt": "见定积分定义 $\\lim\\limits_{n\\to\\infty}\\displaystyle\\sum_{k=1}^n f\\!\\left(\\frac{2k-1}{2n}\\right)\\frac{1}{n}$，想：",
        "answer": "想：$\\lim\\limits_{n\\to\\infty}\\displaystyle\\sum_{k=1}^n f\\!\\left(\\frac{\\triangle}{n}\\right)\\frac{1}{n}$ 中的 $\\triangle$ 介于 $k$ 与 $k-1$ 之间即可（均等于 $\\int_0^1 f(x)\\,dx$）。"
      },
      {
        "id": "yj-12",
        "no": 12,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "二元极限直接读可微与偏导",
        "prompt": "见 $f(x,y)$ 在 $(1,2)$ 连续，有 $\\lim\\limits_{\\substack{x\\to 1\\\\y\\to 2}}\\dfrac{f(x,y)-3x+2y-1}{\\sqrt{(x-1)^2+(y-2)^2}}=0$，想：",
        "answer": "想：在 $(1,2)$ 处**可微**且 $f'_x(1,2)=3,\\quad f'_y(1,2)=-2$（由 $3x-2y+1=3(x-1)-2(y-2)$ 且 $f(1,2)=0$）。"
      },
      {
        "id": "yj-13",
        "no": 13,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "非特征值信号",
        "prompt": "见 $2$ 不是 $A$ 的特征值，想：",
        "answer": "想：$|2E - A| \\neq 0$（即 $2E - A$ 可逆）。"
      },
      {
        "id": "yj-14",
        "no": 14,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "指数差提公因式",
        "prompt": "见极限中 $e^\\triangle - e^\\square$，想：",
        "answer": "想：提走 $e^\\square$，化为 $e^\\square(e^{\\triangle-\\square}-1) \\sim e^\\square(\\triangle-\\square)$。"
      },
      {
        "id": "yj-15",
        "no": 15,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "函数方程倒数替换",
        "prompt": "见含有 $f(x)$、$f\\!\\left(\\dfrac{1}{x}\\right)$ 的方程，求 $f(x)$，想：",
        "answer": "想：**联立方程组**（用 $\\frac{1}{x}$ 替换 $x$ 消去 $f(\\frac{1}{x})$）。"
      },
      {
        "id": "yj-16",
        "no": 16,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "非常规一阶微分方程",
        "prompt": "见一阶微分方程直接凑不出常见形式，想：",
        "answer": "想：**换元法**（或把 $x$ 看作 $y$ 的函数互换自变量与因变量）。"
      },
      {
        "id": "yj-17",
        "no": 17,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "列元素之和与特征值",
        "prompt": "见 $A$ 的各列元素之和为 $3$，且出现 $3E-A$，想：",
        "answer": "想：$3E-A$ 各列元素之和为 $0$（故 $|3E-A|=0$，$3$ 是 $A$ 的特征值）。"
      },
      {
        "id": "yj-18",
        "no": 18,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "∞−∞ 型极限拆存在",
        "prompt": "见 $\\infty-\\infty$ 型，如 $x\\to 0,\\;\\dfrac{1+x}{\\sin x}-\\dfrac{1}{x}$ 或 $x\\to+\\infty,\\;(ax+b)e^{1/x}-x$ 或含变限积分，想：",
        "answer": "想：**拆存在**（将可单独存在极限的部分拆出，化简剩余部分）。"
      },
      {
        "id": "yj-19",
        "no": 19,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "高次幂因子积分",
        "prompt": "见积分中出现 $x(x+c)^3$，想：",
        "answer": "想：**高次换元**（令 $t=x+c$，将多项式低次展开）。"
      },
      {
        "id": "yj-20",
        "no": 20,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "误差/距离翻译",
        "prompt": "见 $X$ 与 $Y$ 的误差/距离不超过 $x$，想：",
        "answer": "想：$|X - Y| \\le x$"
      },
      {
        "id": "yj-21",
        "no": 21,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "嵌套行列式标量性质",
        "prompt": "见 $\\big|\\,|A|\\cdot B\\,\\big|$，想：",
        "answer": "想：$|A|$ 为一个**数**（若 $B$ 为 $n$ 阶阵，则 $\\big|\\,|A|\\cdot B\\,\\big| = |A|^n |B|$）。"
      },
      {
        "id": "yj-22",
        "no": 22,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "乘积分母裂项",
        "prompt": "见 $\\dfrac{1}{n(n+1)}$、$\\dfrac{1}{\\triangle\\cdot\\square}$，想：",
        "answer": "想：**裂项**（部分分式拆项相消）。"
      },
      {
        "id": "yj-23",
        "no": 23,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "三角定积分区间转化",
        "prompt": "见 $\\displaystyle\\int_0^\\pi$、$\\displaystyle\\int_0^{2\\pi}$、$\\displaystyle\\int_0^{\\pi/4}$，想：",
        "answer": "想：转化到 $\\displaystyle\\int_0^{\\pi/2}$（利用对称性/区间再现/点火公式）。"
      },
      {
        "id": "yj-24",
        "no": 24,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "二元极限定号判极值",
        "prompt": "见 $\\lim\\limits_{(x,y)\\to(1,1)}\\dfrac{f(x,y)}{(x-1)^2+(y-1)^2}=1$，涉及 $f(1,1)$ 是极大值还是极小值，想：",
        "answer": "想：**保号性**（由极限 $>0$ 且分母 $>0$ 得去心邻域内 $f(x,y)>0=f(1,1)$，取极小值）。"
      },
      {
        "id": "yj-25",
        "no": 25,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "向量线性关系写齐次方程",
        "prompt": "见 $\\alpha_1+2\\alpha_2=3\\alpha_3$，涉及 $A=(\\alpha_1,\\alpha_2,\\alpha_3)$ 的行列式，想：",
        "answer": "想：$A\\alpha = 0\\alpha$，或 $Ax=0$ 有非零解 $(1,2,-3)^T$（故 $|A|=0$）。"
      },
      {
        "id": "yj-26",
        "no": 26,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "幂函数趋零讨论指数符号",
        "prompt": "见 $x\\to 0,\\;x^a$，想：",
        "answer": "想：讨论 $a$ 的**正负**（$a>0$ 趋于 $0$，$a=0$ 为 $1$，$a<0$ 趋于 $\\infty$）。"
      },
      {
        "id": "yj-27",
        "no": 27,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "半角/二倍角展开",
        "prompt": "见积分中单独的 $(1-\\cos t)^2$、$(1-\\cos t)^3$，想：",
        "answer": "想：**打开次幂**（直接展开或利用 $1-\\cos t = 2\\sin^2\\frac{t}{2}$ 降幂）。"
      },
      {
        "id": "yj-28",
        "no": 28,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "根式方程反解变量",
        "prompt": "见 $p - \\sqrt{1+p^2} = (1+x)^{-1}$，需要求 $p$，想：",
        "answer": "想：**根式有理化**（得 $p+\\sqrt{1+p^2}=-(1+x)$，两式相加即得 $2p$）。"
      },
      {
        "id": "yj-29",
        "no": 29,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "列满秩方程解的情况",
        "prompt": "见 $A_{m\\times n}x=\\beta$，有 $r(A_{m\\times n})=n$，需要判解的情况，想：",
        "answer": "想：**不可能有无穷多解**（列满秩只能唯一解或无解）。"
      },
      {
        "id": "yj-30",
        "no": 30,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "立方差凑分母",
        "prompt": "见 $\\dfrac{1}{1+x+x^2}$，需要 $\\dfrac{1}{1-x^3}$，想：",
        "answer": "想：上下同乘 $(1-x)$ 化为 $\\dfrac{1-x}{1-x^3}$。"
      },
      {
        "id": "yj-31",
        "no": 31,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "积分区域轮换对称",
        "prompt": "见交换区域 $D$ 中的 $x,y$，区域 $D$ 保持不变，想：",
        "answer": "想：**关于 $y=x$ 对称**（轮换对称性 $\\iint_D f(x,y)\\,d\\sigma=\\iint_D f(y,x)\\,d\\sigma$）。"
      },
      {
        "id": "yj-32",
        "no": 32,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "几何最远/最近距离",
        "prompt": "见在曲线、曲面上求点到面的距离最长/最短，想：",
        "answer": "想：**条件最值**（拉格朗日乘数法，目标函数可取距离平方 $d^2$）。"
      },
      {
        "id": "yj-33",
        "no": 33,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "二次型分块行列式",
        "prompt": "见 $\\begin{vmatrix}A & x\\\\ 0 & x^T A x\\end{vmatrix}$，想：",
        "answer": "想：$x^T A x$ 为一个**数**（$1\\times 1$ 块，分块行列式 $=|A|\\cdot(x^TAx)$）。"
      },
      {
        "id": "yj-34",
        "no": 34,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "秩+行和+迹秒出特征值",
        "prompt": "见三阶阵 $r(A)=2$，$A$ 的各行元素之和均为 $2$，$\\operatorname{tr}(A)=4$，想：",
        "answer": "想：直接定出三个特征值 $\\lambda_1=0,\\;\\lambda_2=2,\\;\\lambda_3=2$（不满秩有 $0$、行和为 $2$ 有 $2$、迹为 $4$ 得第三根为 $2$）。"
      },
      {
        "id": "yj-35",
        "no": 35,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "二阶导与一阶导平方差",
        "prompt": "见 $f(x)f''(x) \\ge [f'(x)]^2$，想：",
        "answer": "想：**导原原导**（构造 $\\left(\\dfrac{f'(x)}{f(x)}\\right)'=\\dfrac{f''(x)f(x)-[f'(x)]^2}{[f(x)]^2} \\ge 0$，即 $[\\ln|f(x)|]''\\ge 0$）。"
      },
      {
        "id": "yj-36",
        "no": 36,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "0·∞ 型幂函数下放分母",
        "prompt": "见 $x^a f(x)$，想：",
        "answer": "想：化为 $\\dfrac{f(x)}{\\dfrac{1}{x^a}}$（再用洛必达法则）。"
      },
      {
        "id": "yj-37",
        "no": 37,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "偏积分的常数变函数",
        "prompt": "见对 $\\dfrac{\\partial f}{\\partial x}$ 的偏积分求 $f(x,y)$，想：",
        "answer": "想：积分常数 $c \\to c(y)$（关于另一变量 $y$ 的任意函数！）。"
      },
      {
        "id": "yj-38",
        "no": 38,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "主对角代数余子式之和",
        "prompt": "见 $A^{-1}$ 的特征值为 $1,2,3$，需要求 $A_{11}+A_{22}+A_{33}$，想：",
        "answer": "想：$\\operatorname{tr}(A^*)=\\lambda_1^*+\\lambda_2^*+\\lambda_3^*$（伴随阵主对角线元素正是 $A_{11},A_{22},A_{33}$）。"
      },
      {
        "id": "yj-39",
        "no": 39,
        "module": "数一/二/三通用高频（1–39）",
        "tag": "通用",
        "title": "A^T A x = 0 同解性",
        "prompt": "见 $A$ 矩阵已知，让找 $(A^T A)x=0$ 的解，想：",
        "answer": "想：直接求 $Ax=0$ 的解（$A^TAx=0$ 与 $Ax=0$ 同解！）。"
      },
      {
        "id": "yj-40",
        "no": 40,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "无穷积分识别指数分布",
        "prompt": "见 $\\displaystyle\\int_0^{+\\infty}(x-a)e^{-(x-a)t}\\,dt$、$\\displaystyle\\int_0^{+\\infty}\\frac{1}{2\\sigma^2}e^{-\\frac{1}{2\\sigma^2}x}\\,dx$ 等，想：",
        "answer": "想：**指数分布**（概率密度在 $(0,+\\infty)$ 上积分为 $1$，直接秒算！）。"
      },
      {
        "id": "yj-41",
        "no": 41,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "成功次数识别二项分布",
        "prompt": "见样本（独立、简单随机）容量 $n$ 中「取、成功、等于」的个数，想：",
        "answer": "想：**二项分布** $B(n,p)$。"
      },
      {
        "id": "yj-42",
        "no": 42,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "t 分布分母绝对值",
        "prompt": "见 $\\dfrac{\\sqrt{2}(x_1+x_2+x_3)}{\\sqrt{3}|x_2-x_3|}\\sim t(1)$，看见分母的 $|x_2-x_3|$，想：",
        "answer": "想：根号下一个 $\\chi^2(1)$（即 $|x_2-x_3|=\\sqrt{(x_2-x_3)^2}$）。"
      },
      {
        "id": "yj-43",
        "no": 43,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "密度函数定待定常数",
        "prompt": "见概率密度 $f(x)=ce^{-x^2/2}$，定 $c$，想：",
        "answer": "想：归一性 $\\displaystyle\\int_{-\\infty}^{+\\infty}f(x)\\,dx=1$。"
      },
      {
        "id": "yj-44",
        "no": 44,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "和的方差",
        "prompt": "见 $D(X+Y)$，想：",
        "answer": "想：**独立与相关性**（$D(X+Y)=D(X)+D(Y)+2\\operatorname{Cov}(X,Y)$）。"
      },
      {
        "id": "yj-45",
        "no": 45,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "离散型数字特征通法",
        "prompt": "见求离散的分布律、分布函数、期望、方差等，想：",
        "answer": "想：先**找全部取值和对应概率**（列分布律表）。"
      },
      {
        "id": "yj-46",
        "no": 46,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "阶乘加交错符号级数",
        "prompt": "见分母含阶乘，还有 $(-1)^n$，想：",
        "answer": "想：$\\sin x$、$\\cos x$ 的麦克劳林展开。"
      },
      {
        "id": "yj-47",
        "no": 47,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "高阶无穷大分母级数",
        "prompt": "见 $\\displaystyle\\sum\\frac{n}{3^n}$、$\\displaystyle\\sum\\frac{n!}{n^n}$ 等分母比分子高一档，想：",
        "answer": "想：**收敛**（用比值/根值法秒判收敛）。"
      },
      {
        "id": "yj-48",
        "no": 48,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "奇次分母幂级数求和",
        "prompt": "见 $\\displaystyle\\sum_{n=1}^\\infty \\frac{x^n}{2n-1}$ 求和，想：",
        "answer": "想：令 $x=t^2$（凑出 $t^{2n-1}$ 方便逐项求导/积分！）。"
      },
      {
        "id": "yj-49",
        "no": 49,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一/三",
        "title": "递推数列幂级数求和",
        "prompt": "见 $a_n,\\;a_{n+1},\\;a_{n+2}$ 的等式求幂级数和函数，想：",
        "answer": "想：构造和函数 $S(x)$ 的**微分方程**。"
      },
      {
        "id": "yj-50",
        "no": 50,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一",
        "title": "椭球面切平面速写",
        "prompt": "见椭球面 $\\dfrac{x^2}{a^2}+\\dfrac{y^2}{b^2}+\\dfrac{z^2}{c^2}=1$ 在点 $P(x_0,y_0,z_0)$ 处的切平面，想：",
        "answer": "想：$\\dfrac{xx_0}{a^2}+\\dfrac{yy_0}{b^2}+\\dfrac{zz_0}{c^2}=1$"
      },
      {
        "id": "yj-51",
        "no": 51,
        "module": "数一/三专属高频（40–53）",
        "tag": "数一",
        "title": "第一类曲面积分代入方程",
        "prompt": "见 $\\displaystyle\\iint_\\Sigma f\\!\\left(\\sqrt{x^2+y^2+z^2}+5\\right)dS$，其中 $\\Sigma: z=\\sqrt{1-x^2-y^2}$，想：",
        "answer": "想：将**曲面方程直接代入被积函数**（如 $x^2+y^2+z^2=1$，化简为常数再乘曲面面积！）。"
      },
      {
        "id": "yj-52",
        "no": 52,
        "module": "数一/三专属高频（40–53）",
        "tag": "数三",
        "title": "经济学最大需求",
        "prompt": "见需求最大，想：",
        "answer": "想：价格 $P=0$。"
      },
      {
        "id": "yj-53",
        "no": 53,
        "module": "数一/三专属高频（40–53）",
        "tag": "数三",
        "title": "价格变动与总收益弹性",
        "prompt": "见价格上涨 $1\\%$，涉及总收益变化，想：",
        "answer": "想：总收益 $R$ 对价格 $P$ 的**弹性**（$E_R = \\dfrac{dR}{dP}\\cdot\\dfrac{P}{R} = 1 + E_Q$）。"
      }
    ]
  }
];
