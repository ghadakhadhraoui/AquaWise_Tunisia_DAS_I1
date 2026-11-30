from __future__ import annotations

import io
import os
from pathlib import Path
from typing import Annotated

from fastapi import FastAPI, File, HTTPException, UploadFile
from PIL import Image, UnidentifiedImageError

MAX_IMAGE_BYTES = int(os.getenv("MAX_IMAGE_BYTES", str(5 * 1024 * 1024)))
ALLOWED_TYPES = {"image/jpeg", "image/png", "image/webp"}
MODEL_PATH = Path(os.getenv("MODEL_PATH", "/models/model.onnx"))

app = FastAPI(title="AquaWise Leaf Screening Boundary", version="0.1.0")


@app.get("/health")
def health() -> dict[str, object]:
    return {"status": "ok", "modelAvailable": False, "screeningEnabled": False}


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
            image.verify()
    except (UnidentifiedImageError, OSError, ValueError):
        raise HTTPException(status_code=400, detail={"message": "The upload is not a valid image.", "modelAvailable": False})

    # The approved project has no verified pretrained model or dataset. The
    # boundary deliberately refuses to emit a guessed label.
    model_present = MODEL_PATH.is_file()
    message = (
        "A model file exists, but no validated inference adapter is configured."
        if model_present
        else "No pretrained screening model and dataset have been supplied."
    )
    raise HTTPException(
        status_code=503,
        detail={
            "message": message,
            "label": None,
            "takenAt": None,
            "preliminary": True,
            "modelAvailable": False,
            "modelId": None,
        },
    )
