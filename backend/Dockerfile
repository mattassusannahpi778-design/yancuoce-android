FROM python:3.12-slim
WORKDIR /srv/yancuoce
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
ENV YANCUOCE_DB_PATH=/srv/yancuoce/data/yancuoce.db
EXPOSE 8000
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
