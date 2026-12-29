from fastapi.testclient import TestClient
from app.classifier import decide
from app.main import app
from PIL import Image
from io import BytesIO

def test_lab_decisions():
    assert decide("TOMATO", 29, .93)["status"] == "CLASSIFIED"
    assert "label" not in decide("TOMATO", 29, .84)
    assert decide("TOMATO", 19, .99)["status"] == "UNCERTAIN"
    assert decide("CARROT", 29, .99)["status"] == "UNSUPPORTED_CROP"

def test_lab_upload():
    client = TestClient(app)
    url = "/predict-leaf?cropCode=TOMATO"
    assert client.post(url,files={"file":("a.jpg",b"bad","image/jpeg")}).json()["detail"]["status"] == "INVALID_IMAGE"
    data = BytesIO()
    Image.new("RGB",(256,256),"green").save(data,"PNG")
    answer = client.post(url,files={"file":("a.png",data.getvalue(),"image/png")}).json()
    assert answer["status"] in ["CLASSIFIED","UNCERTAIN"]
    assert answer["modelAvailable"] and answer["preliminary"]
