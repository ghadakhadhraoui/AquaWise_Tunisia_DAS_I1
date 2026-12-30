from __future__ import annotations

import io
import os
from typing import Annotated

from fastapi import FastAPI, File, HTTPException, UploadFile
from PIL import Image, ImageOps, UnidentifiedImageError
from starlette.concurrency import run_in_threadpool

from . import classifier
from .registry import lifespan

MAX_IMAGE_BYTES = int(os.getenv("MAX_IMAGE_BYTES", str(5 * 1024 * 1024)))
ALLOWED_TYPES = {"image/jpeg", "image/png", "image/webp"}


# Only MS6 calls /screen and /predict-leaf, inside Docker. The Gateway refuses both addresses.
app = FastAPI(title="AquaWise Leaf Screening", version="2.1", lifespan=lifespan, redirect_slashes=False)


@app.get("/health")
def health() -> dict[str, object]:
    """Status "ok" means that colours work. The disease suggestion is optional: see modelAvailable."""
    return {"status": "ok", "modelAvailable": classifier.session is not None, "screeningEnabled": True,
            "fieldValidated": False, "modelName": classifier.MODEL_NAME, "modelVersion": classifier.MODEL_VERSION,
            "threshold": classifier.THRESHOLD, "supportedCrops": list(classifier.CROPS)}


async def open_photo(file, prepare):
    """The same checks for both addresses. The photo is not kept."""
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
            return prepare(image)
    except (UnidentifiedImageError, OSError, ValueError, Image.DecompressionBombError):
        raise HTTPException(status_code=400, detail={"message": "The upload is not a valid image.", "modelAvailable": False})


def small(image):
    image.thumbnail((480, 480))
    return image.convert("RGB")


def upright(image):
    return ImageOps.exif_transpose(image).convert("RGB")


def count_colours(pixels):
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
    return green, yellow, brown


@app.post("/screen")
async def screen(file: Annotated[UploadFile, File(...)]) -> dict[str, object]:
    pixels = await open_photo(file, small)
    green, yellow, brown = count_colours(pixels)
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


def suggest(photo, crop):
    if min(photo.size) < 100 or max(photo.size) > 4 * min(photo.size):
        return {"status": "UNCERTAIN", "reason": "UNUSABLE_PHOTO"}
    preview = small(photo.copy())
    if sum(count_colours(preview)) < 0.10 * preview.width * preview.height:
        return {"status": "UNCERTAIN", "reason": "TOO_LITTLE_PLANT"}  # The model is not asked.
    return classifier.decide(crop, classifier.scores(photo))


@app.post("/predict-leaf")
async def predict_leaf(cropCode: str, file: Annotated[UploadFile, File(...)]) -> dict[str, object]:
    """Experimental. It compares the photo with known classes; it is not a diagnosis."""
    photo = await open_photo(file, upright)
    if cropCode not in classifier.CROPS:
        answer = {"status": "UNSUPPORTED_CROP", "reason": None}
    elif classifier.session is None:
        raise HTTPException(status_code=503, detail={"status": "MODEL_UNAVAILABLE", "modelAvailable": False})
    else:
        answer = await run_in_threadpool(suggest, photo, cropCode)
    return {"label": None, "modelScore": None, "alternatives": [], "reason": None, **answer,
            "threshold": classifier.THRESHOLD, "modelName": classifier.MODEL_NAME,
            "modelVersion": classifier.MODEL_VERSION, "modelAvailable": classifier.session is not None,
            "fieldValidated": False, "preliminary": True}
