FROM python:3.12-slim
WORKDIR /app
COPY requirements.txt local-build-ca.cr[t] ./
RUN if [ -s local-build-ca.crt ]; then cp local-build-ca.crt /usr/local/share/ca-certificates/ && update-ca-certificates; fi
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
EXPOSE 8000
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
