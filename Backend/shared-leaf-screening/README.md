# Shared Python component

FastAPI initialization for the proposed plant-disease screening service. The health route reports process availability and modelLoaded false. It is deliberately separate from the proposed model-ready health contract, which will return 503 while loading. No pretrained model is installed, no image inference runs and POST /predict-leaf is not implemented. The previous Python weather demo remains recoverable from weather-climate-service at 5ab156d.

```powershell
cd Backend/shared-leaf-screening
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
.\.venv\Scripts\python.exe -m uvicorn app:app --host 127.0.0.1 --port 8000
```

GET http://localhost:8000/health checks initialization only. See [shared contract](../../Documentation/API-Contracts/shared-leaf-screening.md). The proposed caller is MS6. A real MS6 inference call, model licence review, independent field-photo evaluation, model selection, crop coverage and professor acceptance remain pending. The service will receive no user token, owner ID or plot ID. The shared rules token-forwarding sentence therefore applies to Java-to-Java calls, with this explicit Python exception from handbook 07.
