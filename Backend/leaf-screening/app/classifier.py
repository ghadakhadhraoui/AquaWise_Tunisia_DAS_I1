"""Experimental disease suggestion from a pretrained model. It did NOT pass the field test of the team: see RESULTS.md."""
import hashlib
import json
import logging
import os
from pathlib import Path

import numpy as np
import onnxruntime as ort
from PIL import Image

FOLDER = Path(__file__).parent / "model"
MODEL_NAME = "ConvNeXt-Tiny field (int8)"
MODEL_VERSION = "ef5d1fa6"  # Hugging Face revision of the weights, see model/NOTICE.md
SHA256 = "cb649236a8efedfd91870e4619f5c46b207d711d90c9755e52d832af4db1243c"
THRESHOLD = 0.85  # The rule of the team, fixed before this model was tested. 0.5 was measured too, but is not used.
SMALLEST_ALTERNATIVE = 0.01
CROPS = {"TOMATO": "Tomato___", "BELL_PEPPER": "Pepper,_bell___"}
NAMES = {
    "Bacterial_spot": "Bacterial spot", "Early_blight": "Early blight", "Late_blight": "Late blight",
    "Leaf_Mold": "Leaf mold", "Septoria_leaf_spot": "Septoria leaf spot",
    "Spider_mites Two-spotted_spider_mite": "Two-spotted spider mites", "Target_Spot": "Target spot",
    "Tomato_Yellow_Leaf_Curl_Virus": "Yellow leaf curl virus", "Tomato_mosaic_virus": "Mosaic virus",
    "healthy": "Healthy leaf",
}
LABELS = [name for _, name in sorted(json.loads((FOLDER / "labels.json").read_text()).items(), key=lambda x: int(x[0]))]


def load(path):
    """Opens the model once, when the service starts. Returns None if it cannot be used: colours still work."""
    try:
        data = Path(path).read_bytes()
        if hashlib.sha256(data).hexdigest() != SHA256:
            raise ValueError("The model file is not the one that was evaluated.")
        options = ort.SessionOptions()
        options.intra_op_num_threads = 2
        return ort.InferenceSession(data, options, providers=["CPUExecutionProvider"])
    except Exception as error:
        logging.error("Disease suggestions are off: %s", error)
        return None


session = load(os.getenv("LEAF_MODEL_PATH", FOLDER / "convnext-tiny-field-int8.onnx"))


def prepare(image):
    """The preprocessing of the model card: short side 256, centre 224 x 224, ImageNet mean and deviation."""
    scale = 256 / min(image.size)
    size = [max(224, round(side * scale)) for side in image.size]
    image = image.convert("RGB").resize(size, Image.Resampling.BILINEAR)
    left, top = (image.width - 224) // 2, (image.height - 224) // 2
    pixels = np.asarray(image.crop((left, top, left + 224, top + 224)), dtype=np.float32) / 255
    mean = np.array([0.485, 0.456, 0.406], dtype=np.float32)
    deviation = np.array([0.229, 0.224, 0.225], dtype=np.float32)
    return ((pixels - mean) / deviation).transpose(2, 0, 1)[None]


def scores(image):
    """One raw score per class. They add up to 1, but they are not probabilities of a disease."""
    logits = session.run(None, {"pixels": prepare(image)})[0][0]
    values = np.exp(logits - logits.max())
    return values / values.sum()


def decide(crop, values, threshold=THRESHOLD):
    """The rules, without any image: the same scores always give the same answer."""
    def readable(index):
        return NAMES[LABELS[index].removeprefix(CROPS[crop])]

    ranked = sorted(range(len(LABELS)), key=lambda i: -values[i])
    best = ranked[0]
    if not LABELS[best].startswith(CROPS[crop]):
        return {"status": "UNCERTAIN", "reason": "OTHER_CROP"}
    if values[best] < threshold:
        return {"status": "UNCERTAIN", "reason": "LOW_SCORE"}
    others = [i for i in ranked[1:] if LABELS[i].startswith(CROPS[crop]) and values[i] >= SMALLEST_ALTERNATIVE][:2]
    return {
        "status": "CLASSIFIED", "label": readable(best), "modelScore": round(float(values[best]), 4),
        "alternatives": [{"label": readable(i), "modelScore": round(float(values[i]), 4)} for i in others],
    }
