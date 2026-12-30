# Shared FastAPI leaf service: contract

**Status: colours are the normal check. The disease suggestion is an experiment: optional, off by default, and not
validated in the field. The team still has to review it.**
The first proposal, written before any code, is in [the handbook](../References/07_SHARED_Python_Plant_Disease_Screening_Handbook.md).

```
Angular → Gateway → MS6 → (Eureka) → FastAPI → ONNX model
```

- Only MS6 calls the Python service. The Gateway refuses `/leaf/screen` and `/leaf/predict-leaf`; it lets a farmer read `/leaf/health`.
- MS6 checks the token and the owner of the plot **before** the photo leaves it. Python receives only the photo and the crop.
- Nobody stores the photo. MS6 stores the result.

## Python, inside Docker

| Address | Answer |
|---|---|
| `GET /health` | `status` "ok" (colours work), `modelAvailable`, `fieldValidated: false`, `modelName`, `modelVersion`, `threshold`, `supportedCrops` |
| `POST /screen` (`file`) | Green, yellow and brown shares. Unchanged |
| `POST /predict-leaf?cropCode=TOMATO` (`file`) | Experimental candidate |

```json
{ "status": "CLASSIFIED", "reason": null, "label": "Early blight", "modelScore": 0.8755,
  "alternatives": [ { "label": "Bacterial spot", "modelScore": 0.0232 } ],
  "threshold": 0.85, "modelName": "ConvNeXt-Tiny field (int8)", "modelVersion": "ef5d1fa6",
  "modelAvailable": true, "fieldValidated": false, "preliminary": true }
```

This is a real answer, and a wrong one: the dataset labels this photo late blight.

| `status` | Meaning |
|---|---|
| `CLASSIFIED` | One candidate and at most two alternatives of the same crop, each with a score of 0.01 or more |
| `UNCERTAIN` | No name. `reason`: `LOW_SCORE`, `OTHER_CROP`, `TOO_LITTLE_PLANT` or `UNUSABLE_PHOTO` |
| `UNSUPPORTED_CROP` | Not `TOMATO` or `BELL_PEPPER`. The model is not asked |

Errors: 400 not a photo, 413 above 5 MB or 16 megapixels, 415 not JPEG, PNG or WebP, 422 no crop,
503 `MODEL_UNAVAILABLE`. A missing or changed model file does not stop the service: colours still work.

`modelScore` is the raw output of the model, from 0 to 1. It is **not** the probability that the leaf has the disease.

## MS6, for the front end

`POST /api/v1/leaf-checks` with `plotId`, `cropCode`, `file` and the new optional `laboratory` (default `false`).
Without it the answer is the same as before, with new fields that are empty. With `laboratory=true`:

| New field | Meaning |
|---|---|
| `experimental` | `true` when the farmer asked for a suggestion, else null |
| `status` | One of the values above, or `MODEL_UNAVAILABLE`: the colours are saved without a suggestion |
| `reason`, `candidateLabel`, `modelScore`, `modelThreshold`, `alternatives` | As answered by Python |
| `modelName`, `modelVersion`, `createdAt` | Which model answered, and when |

`GET /api/v1/leaf-checks?plotId=` returns the last 20 checks of a plot to its owner. 401 without a token, 403 for another
farmer or a viewer. The six new columns of `leaf_check` accept null, so older rows stay valid.

Measurements and limits: [RESULTS.md](../../Backend/leaf-screening/RESULTS.md). How to check it: [validation/leaf-ai](../../validation/leaf-ai/README.md).
