"""Opt-in classroom demonstration only. See RESULTS.md for the failed field gate."""
import json
import logging
from pathlib import Path

import numpy as np
import onnxruntime as ort
from PIL import Image

HERE = Path(__file__).parent
CLASSES = {"TOMATO": range(28, 38), "BELL_PEPPER": (18, 19)}
MODEL = "PlantVillage-MobileNetV2"
NOTICE = "Laboratory demonstration only. This is not a diagnosis."
labels = json.loads((HERE / "labels.json").read_text())
options = ort.SessionOptions()
options.intra_op_num_threads = 2
try:
    session = ort.InferenceSession(str(HERE / "candidate.onnx"), options, providers=["CPUExecutionProvider"])
except Exception:
    logging.exception("Candidate unavailable. Colour screening is still available.")
    session = None


def decide(crop, index, probability):
    if crop not in CLASSES:
        return {"status":"UNSUPPORTED_CROP", "message":"The lab model supports only tomato and bell pepper."}
    if index not in CLASSES[crop] or probability < 0.85:
        return {"status":"UNCERTAIN", "message":NOTICE+" No reliable match for the selected crop."}
    name = labels[str(index)].split("___")[1].replace("_", " ")
    return {"status":"CLASSIFIED", "label":name, "confidence":round(probability,5),
            "message":f"{NOTICE} Candidate class: {name}. Model score {probability:.1%}."}


def predict(image, crop):
    if crop not in CLASSES:
        return decide(crop, -1, 0)
    if session is None:
        return {"status":"UNCERTAIN", "message":"Lab model unavailable."}
    w,h = image.size
    short = min(w,h)
    if max(w,h) > short * 12:
        return {"status":"INVALID_IMAGE","message":"Choose a less elongated image."}
    image = image.convert("RGB").resize((w*256//short,h*256//short),Image.Resampling.BILINEAR)
    x,y = (image.width-224)//2, (image.height-224)//2
    pixels = np.asarray(image.crop((x,y,x+224,y+224)),dtype=np.float32)
    logits = session.run(None,{"pixels":pixels.transpose(2,0,1)[None]/127.5-1})[0][0]
    scores = np.exp(logits-logits.max())
    return decide(crop,int(scores.argmax()),float(scores.max()/scores.sum()))
