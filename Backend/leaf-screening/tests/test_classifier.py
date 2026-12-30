from io import BytesIO
from pathlib import Path

import numpy as np
import pytest
from fastapi.testclient import TestClient
from PIL import Image

from app import classifier
from app.main import app

client = TestClient(app)
PHOTOS = sorted((Path(__file__).parent / "images").glob("*.jpg"))


def values(**chosen):
    """A score for each class: the named ones, and the rest shared equally."""
    result = np.full(38, (1 - sum(chosen.values())) / (38 - len(chosen)))
    for name, value in chosen.items():
        crop, disease = name.split("__")
        result[next(i for i, label in enumerate(classifier.LABELS) if label.startswith(crop) and label.endswith(disease))] = value
    return result


def ask(data, crop="TOMATO", kind="image/jpeg", path="/predict-leaf"):
    return client.post(path, params={"cropCode": crop} if crop else {}, files={"file": ("leaf", data, kind)})


def picture(size=(300, 300), colour=(40, 130, 50), kind="PNG"):
    data = BytesIO()
    Image.new("RGB", size, colour).save(data, kind)
    return data.getvalue()


def test_the_rule_of_the_team():
    sure = classifier.decide("TOMATO", values(Tomato__Early_blight=0.90, Tomato__Late_blight=0.05, Tomato__Leaf_Mold=0.02))
    assert (sure["status"], sure["label"], sure["modelScore"]) == ("CLASSIFIED", "Early blight", 0.9)
    assert [other["label"] for other in sure["alternatives"]] == ["Late blight", "Leaf mold"]
    assert classifier.THRESHOLD == 0.85
    assert classifier.decide("TOMATO", values(Tomato__Early_blight=0.84)) == {"status": "UNCERTAIN", "reason": "LOW_SCORE"}


def test_a_class_of_another_crop_is_never_an_answer():
    potato = values(Potato__Late_blight=0.97)
    assert classifier.decide("TOMATO", potato) == {"status": "UNCERTAIN", "reason": "OTHER_CROP"}
    pepper = classifier.decide("BELL_PEPPER", values(Pepper__healthy=0.90, Tomato__healthy=0.08))
    assert pepper["label"] == "Healthy leaf" and pepper["alternatives"] == []


def test_every_class_of_our_crops_has_a_readable_name():
    ours = [label for label in classifier.LABELS if label.startswith(tuple(classifier.CROPS.values()))]
    assert len(classifier.LABELS) == 38 and len(ours) == 12
    assert all(label.split("___")[1] in classifier.NAMES for label in ours)


@pytest.mark.parametrize("photo", PHOTOS, ids=lambda photo: photo.stem)
def test_a_genuine_photo_gets_the_full_answer_and_the_same_one_twice(photo):
    crop = "BELL_PEPPER" if photo.stem.startswith("pepper") else "TOMATO"
    answer = ask(photo.read_bytes(), crop).json()
    assert answer["status"] in ("CLASSIFIED", "UNCERTAIN")
    assert (answer["label"] is None) == (answer["status"] == "UNCERTAIN") == (answer["modelScore"] is None)
    assert len(answer["alternatives"]) <= 2
    assert answer["fieldValidated"] is False and answer["preliminary"] is True
    assert answer["modelVersion"] == classifier.MODEL_VERSION and answer["threshold"] == 0.85
    assert ask(photo.read_bytes(), crop).json() == answer
    text = str(answer).lower()
    assert not any(word in text for word in ("diagnosis", "treat", "spray", "probab"))


def test_an_unsupported_crop_is_not_classified(monkeypatch):
    monkeypatch.setattr(classifier, "scores", lambda photo: pytest.fail("The model must not run"))
    for crop in ("LETTUCE", "CARROT", "CELERY", "tomato", "OLIVE"):
        answer = ask(picture(), crop).json()
        assert answer["status"] == "UNSUPPORTED_CROP" and answer["label"] is None


def test_pictures_without_a_leaf_never_reach_the_model(monkeypatch):
    monkeypatch.setattr(classifier, "scores", lambda photo: pytest.fail("The model must not run"))
    assert ask(picture(colour=(200, 200, 205))).json()["reason"] == "TOO_LITTLE_PLANT"
    assert ask(picture((1200, 200))).json()["reason"] == "UNUSABLE_PHOTO"
    assert ask(picture((60, 60))).json()["reason"] == "UNUSABLE_PHOTO"


def test_wrong_files_are_refused():
    assert ask(b"not an image").status_code == 400
    assert ask(b"").status_code == 400
    assert ask(b"%PDF-1.7", kind="application/pdf").status_code == 415
    assert ask(b"0" * (5 * 1024 * 1024 + 1)).status_code == 413
    assert ask(picture((4100, 4000))).status_code == 413
    assert ask(picture(), crop=None).status_code == 422


def test_without_the_model_colours_still_work(monkeypatch):
    monkeypatch.setattr(classifier, "session", None)
    refused = ask(picture())
    assert refused.status_code == 503 and refused.json()["detail"]["status"] == "MODEL_UNAVAILABLE"
    assert ask(picture(), crop=None, path="/screen").json()["greenPercent"] == 100
    health = client.get("/health").json()
    assert health["status"] == "ok" and health["modelAvailable"] is False
    assert ask(picture(), "LETTUCE").json()["status"] == "UNSUPPORTED_CROP"


def test_a_missing_or_changed_model_file_is_not_used(tmp_path):
    assert classifier.load(tmp_path / "missing.onnx") is None
    changed = tmp_path / "changed.onnx"
    changed.write_bytes(b"something else")
    assert classifier.load(changed) is None
