# Shared FastAPI screening contract

PROPOSED. Only initialization health exists. No inference, model-ready health, image storage or MS6 proxy is implemented.

## 6. Data model and ownership

**The service stores nothing in the proposal.** It has no database. Each request is handled and forgotten. This is called "stateless".

> **Architecture decision needed (database).** The official deck shows the shared service of the four-student example with its own MongoDB or PostgreSQL database (VERIFIED). The proposal is stateless. **Minimum correction if the professor asks for a database:** one table `screening_result` in PostgreSQL with `id`, `createdAt`, `cropCode`, `status`, `topClass`, `confidence`, `modelName`, `modelVersion`. No image, no user ID. Nothing else in this handbook changes. Do not build it before the professor answers.

**Data dictionary of the request**

| Part | Type | Required | Meaning |
|---|---|---|---|
| `image` | file, JPEG or PNG, at most 5 MB (ASSUMED) | yes | One photo of one leaf |
| `cropCode` | text | yes | `TOMATO` or `BELL_PEPPER` (the crops of MS3 that the model also knows) |

**Data dictionary of the answer**

| Field | Type | Always present | Meaning |
|---|---|---|---|
| `status` | CLASSIFIED, UNCERTAIN, UNSUPPORTED_CROP, INVALID_IMAGE | yes | What happened |
| `topClass` | text | only if CLASSIFIED | The best class of the model's list |
| `confidence` | number 0 to 1 | only if CLASSIFIED or UNCERTAIN | The model's score for its best class |
| `supportedCrop` | true/false | yes | Does the model have classes for this crop? |
| `threshold` | number | yes | The limit used |
| `modelName`, `modelVersion` | text | yes | Which model answered |
| `limitations` | list of text | yes | Sentences shown to the farmer |

**Ownership and security.** The service sees a photo and a crop code. It never sees a name, a token or a plot ID. It keeps no copy of the photo and writes no photo to a log.


## 7. API contract

Both routes are PROPOSED and internal. They have no Gateway route. They do not exist in a repository yet.

| Method and path | Purpose | Called by | Success | Errors |
|---|---|---|---|---|
| `GET /health` | "I am alive", and is the model loaded? | MS6, Docker, the team | 200 | 503 while the model is loading |
| `POST /predict-leaf` | Run the model on one photo | MS6 only | 200 | 400, 413, 415, 422, 503 |

**Exchange 1: a confident answer** (ILLUSTRATIVE / NOT EXECUTED)

```
POST /predict-leaf
Content-Type: multipart/form-data

image = <leaf.jpg>     cropCode = TOMATO
```

```
200 OK

{ "status": "CLASSIFIED",
  "topClass": "Tomato___Early_blight", "confidence": 0.91,
  "supportedCrop": true, "threshold": 0.85,
  "modelName": "<name of the chosen model>", "modelVersion": "<its version>",
  "limitations": [
    "Possible class from a fixed list. Not a diagnosis.",
    "The model was trained mostly on laboratory photos.",
    "This result says nothing about irrigation." ] }
```

**Exchange 2: an uncertain answer** (ILLUSTRATIVE / NOT EXECUTED)

```
200 OK

{ "status": "UNCERTAIN", "topClass": null, "confidence": 0.48,
  "supportedCrop": true, "threshold": 0.85,
  "modelName": "<name>", "modelVersion": "<version>",
  "limitations": [ "The model is not sure. Please ask an agronomist." ] }
```

**Other answers**

| Situation | Status code | Body |
|---|---|---|
| Crop not known by the model | 200 | `"status": "UNSUPPORTED_CROP", "supportedCrop": false` |
| The file is not an image that can be opened | 400 | `"status": "INVALID_IMAGE"` |
| File too large | 413 | error body |
| Not JPEG or PNG | 415 | error body |
| `cropCode` missing | 422 | error body |
| Model not loaded yet | 503 | error body |

`GET /health` answers, for example: `{ "status": "UP", "modelLoaded": true, "modelName": "<name>", "modelVersion": "<version>" }`.


## 10. Business logic

**Rule 1: check the input before the model.**

1. The file must be JPEG or PNG and at most 5 MB (ASSUMED). Else 415 or 413.
2. The image must open. Else INVALID_IMAGE.
3. The crop code must be in the model's crop list. Else UNSUPPORTED_CROP. The model is not run.

**Rule 2: prepare the image the way the model card says.** Usually: resize to 224 × 224 pixels and scale the colours. Copy these steps from the model card. Do not invent them.

**Rule 3: decide with a limit.** The model gives one score per class. Take the best one.

| Situation | Answer |
|---|---|
| Best score below the limit | UNCERTAIN |
| Best class belongs to **another crop** than the one the farmer chose | UNCERTAIN, with the reason "the model sees another crop" |
| Best score at or above the limit, and the class matches the crop | CLASSIFIED |

This answers the prediction question of chapter 3: `Potato___Late_blight` for a "tomato" photo is UNCERTAIN, even with 0.95.

**Worked example (TEACHING EXAMPLE).** Limit 0.85. Photo 1: best class `Tomato___Early_blight`, 0.91 → CLASSIFIED. Photo 2: best 0.48 → UNCERTAIN.

**What is the limit?** One candidate model card suggests 0.5 in its example and used 0.85 in its own real-photo test (VERIFIED). ASSUMED start: 0.85. The team fixes the value in the gate test below.

**What confidence does NOT mean.** 0.91 does not mean "91% chance that this is right". On photos unlike the training photos, a model can be very sure and wrong.

**The laboratory-to-field gap (VERIFIED facts).**

- A well-known study trained on laboratory leaf photos: 99.35% correct on held-out laboratory photos, 31.4% on photos taken in other conditions.
- One candidate model card reports 16.0% correct on 25 real-world photos, with a range of 6.4% to 34.7%, against its own target of 50%. It also mentions a larger test of 284 images whose numbers the author could not open.

**The gate test (do it before any integration).**

1. Collect at least 50 real field photos of tomato and bell pepper leaves that are **not** from the model's training data. Check that you may use them.
2. Write the list of photos and the pass line **before** you run anything. The team chooses the line; 50% correct among answered photos is the candidate card's own target.
3. Run the model. Count: correct, wrong, uncertain.
4. Write the real numbers in the README.

| Result | What the team does |
|---|---|
| Line reached | The feature is shown as "screening", with the measured numbers |
| Line missed | The feature stays, labelled "demonstration on laboratory-style photos", with the measured numbers on screen. Or the team picks another verified model or a professor-approved function |

Either way the service still does one real thing, and the team hides nothing.

**Edge cases**

1. A photo of a whole field, or of something that is not a leaf: the model will still give a class. Only the limit protects you. Say this in the limits text.
2. Bell pepper has only two classes in the candidate model (bacterial spot, healthy). The answer for pepper is almost a yes-or-no.



The current GET /health returns modelLoaded false and phase INITIALIZATION_ONLY. The model-ready health contract above remains future work.
