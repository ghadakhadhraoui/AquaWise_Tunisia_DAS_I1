from fastapi import FastAPI

app = FastAPI(title="AquaWise shared leaf screening initialization")


@app.get("/health")
def health():
    return {"status": "UP", "modelLoaded": False, "phase": "INITIALIZATION_ONLY"}
