from fastapi.testclient import TestClient
from app.main import app

client = TestClient(app)


def test_health_separates_a_loaded_model_from_a_validated_one():
    response = client.get("/health")
    assert response.status_code == 200
    assert response.json()["screeningEnabled"] is True
    assert response.json()["modelAvailable"] is True
    assert response.json()["fieldValidated"] is False


def test_rejects_non_image_content_type():
    response = client.post("/screen", files={"file": ("notes.txt", b"not an image", "text/plain")})
    assert response.status_code == 415
    assert response.json()["detail"]["modelAvailable"] is False

def test_measures_colour_without_a_diagnosis():
    from PIL import Image
    from io import BytesIO
    data = BytesIO()
    Image.new("RGB", (10, 10), (30, 170, 50)).save(data, "PNG")
    response = client.post("/screen", files={"file": ("leaf.png", data.getvalue(), "image/png")})
    assert response.json()["greenPercent"] == 100
    assert "label" not in response.json()
