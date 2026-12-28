from fastapi.testclient import TestClient
from app.main import app

client = TestClient(app)


def test_health_marks_model_unavailable():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["screeningEnabled"] is False


def test_rejects_non_image_content_type():
    response = client.post("/screen", files={"file": ("notes.txt", b"not an image", "text/plain")})
    assert response.status_code == 415
    assert response.json()["detail"]["modelAvailable"] is False
