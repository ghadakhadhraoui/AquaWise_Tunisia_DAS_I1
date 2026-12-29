from __future__ import annotations

import io
import os
from .registry import lifespan
from . import classifier
from starlette.concurrency import run_in_threadpool
from typing import Annotated

from fastapi import FastAPI, File, HTTPException, UploadFile
from PIL import Image, UnidentifiedImageError

MAX_IMAGE_BYTES = int(os.getenv("MAX_IMAGE_BYTES", str(5 * 1024 * 1024)))
ALLOWED_TYPES = {"image/jpeg", "image/png", "image/webp"}


app = FastAPI(title="AquaWise Leaf Screening", version="2.0", lifespan=lifespan)


@app.get("/health")
def health() -> dict[str, object]:
    return {"status": "ok", "modelAvailable": classifier.session is not None, "modelLoaded": classifier.session is not None,
            "fieldValidated": False, "screeningEnabled": True}


@app.post("/predict-leaf")
async def lab(cropCode: str, file: Annotated[UploadFile, File(...)]) -> dict[str, object]:
    if file.content_type not in ALLOWED_TYPES:
        raise HTTPException(415, detail={"status":"INVALID_IMAGE"})
    payload = await file.read(MAX_IMAGE_BYTES + 1)
    if len(payload) > MAX_IMAGE_BYTES:
        raise HTTPException(413, detail={"status":"INVALID_IMAGE"})
    try:
        with Image.open(io.BytesIO(payload)) as image:
            if image.width * image.height > 16000000:
                raise HTTPException(413, detail={"status":"INVALID_IMAGE"})
            result = await run_in_threadpool(classifier.predict, image, cropCode)
    except (UnidentifiedImageError, OSError, ValueError, Image.DecompressionBombError):
        raise HTTPException(400, detail={"status":"INVALID_IMAGE"})
    return {**result, "modelName":classifier.MODEL, "modelVersion":"d3360118",
            "modelAvailable":classifier.session is not None, "preliminary":True}


@app.post("/screen")
async def screen(file: Annotated[UploadFile, File(...)]) -> dict[str, object]:
    if file.content_type not in ALLOWED_TYPES:
        raise HTTPException(status_code=415, detail={"message": "Only JPEG, PNG, and WebP images are accepted.", "modelAvailable": False})

    payload = await file.read(MAX_IMAGE_BYTES + 1)
    if not payload:
        raise HTTPException(status_code=400, detail={"message": "The uploaded image is empty.", "modelAvailable": False})
    if len(payload) > MAX_IMAGE_BYTES:
        raise HTTPException(status_code=413, detail={"message": "The image exceeds the 5 MB limit.", "modelAvailable": False})

    try:
        with Image.open(io.BytesIO(payload)) as image:
            if image.width * image.height > 16000000:
                raise HTTPException(413, detail={"message": "Choose an image below 16 megapixels."})
            image.thumbnail((480, 480))
            pixels = image.convert("RGB")
    except (UnidentifiedImageError, OSError, ValueError, Image.DecompressionBombError):
        raise HTTPException(status_code=400, detail={"message": "The upload is not a valid image.", "modelAvailable": False})

    # Measure only saturated, plant-coloured pixels. Soil, lighting and
    # background can affect the proportions, so never predict a disease.
    green = yellow = brown = 0
    for h, saturation, value in pixels.convert("HSV").getdata():
        if saturation < 55 or value < 45:
            continue
        if 48 <= h <= 115:
            green += 1
        elif 27 <= h < 48 and value >= 110:
            yellow += 1
        elif 8 <= h < 48 and value < 190:
            brown += 1
    count = green + yellow + brown
    coverage = count / (pixels.width * pixels.height)
    if coverage < 0.10:
        return {"message": "Too little plant colour. Retake a close-up in daylight against a neutral background.",
                "coveragePercent": round(100 * coverage, 1), "preliminary": True, "modelAvailable": False}
    return {
        "message": "Visible colour distribution only. Check the leaf in person before drawing conclusions.",
        "coveragePercent": round(100 * coverage, 1),
        "greenPercent": round(100 * green / count, 1),
        "yellowPercent": round(100 * yellow / count, 1),
        "brownPercent": round(100 * brown / count, 1),
        "preliminary": True, "modelAvailable": False
    }
