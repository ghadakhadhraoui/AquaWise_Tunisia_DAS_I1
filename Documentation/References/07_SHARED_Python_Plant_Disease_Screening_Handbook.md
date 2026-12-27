# Shared Python Service — Plant Disease Image Screening — Handbook

## 1. Cover

| | |
|---|---|
| Service | SHARED-PY "Plant Disease Image Screening" |
| Owner | Team / owner to assign (name: to assign) |
| Technology | Python and FastAPI, with ONE existing pretrained model. No training. |
| Own database | None in the proposal (stateless). NEEDS TEACHER CONFIRMATION: in the official deck, the shared service has its own MongoDB or PostgreSQL database. |
| Status | **PROPOSAL. NOT YET APPROVED by the professor. NOT implemented.** |
| Source | Team proposal v1; official mini-project presentation and module sheet |
| Last check of sources | 16 November 2026 |
| Read together with | `00_AquaWise_Shared_Integration_Rules.md` |

> **Today I can do:** Open one model card on Hugging Face (chapter 20 has the links). Find three things: the licence, the list of classes, and any result on real field photos. Write them in one line each.

> **No one should modify this contract without notifying:** Student 6 (MS6 is the only caller) and the whole team (the service is shared).

Status words (VERIFIED, PROPOSED, ASSUMED, TEACHING EXAMPLE and others) are explained at the top of file 00.

## 2. Simple explanation

**The farmer's problem.** Ahmed sees spots on a tomato leaf. He wonders what it could be. He has no expert nearby today.

**What we build.** A small Python service. It takes one leaf photo and answers with the name of a **possible** disease class, taken from a fixed list, and a number called confidence. Or it answers "uncertain". It uses a model that other people already trained. **We train nothing.**

**Why this service exists.** Two reasons. First, the team must show a service in a different technology than Java (reported by the team; see chapter 20). Second, model tools live in Python.

**What the farmer sees.** After uploading a photo: "Possible class: Tomato early blight. Confidence 0.91. This is a first screen by a model trained mostly on laboratory photos. It is not a diagnosis." Or: "Uncertain. Please ask an agronomist."

**Very important limits.**

- The answer is a **class from a list**, not a diagnosis.
- It says **nothing** about water. It never changes a plan or a record.
- Models that score very high on laboratory photos often fail on real field photos (chapter 10).

## 3. Story of Ahmed

All values here are a TEACHING EXAMPLE.

1. **Input.** Ahmed takes a photo of one tomato leaf and uploads it on the Plot A page. He picks the crop "tomato".
2. **Action.** MS6 checks that Ahmed owns Plot A, that the file is a JPEG or PNG and that it is not too large. Then MS6 sends the photo and the code `TOMATO` to the Python service.
3. **Action.** The Python service opens the image, makes it the size the model wants, and runs the model once.
4. **Result A.** The best class is `Tomato___Early_blight` with confidence 0.91. That is above the limit. The answer is CLASSIFIED.
5. **Result B (another photo).** The best class has confidence 0.48. The answer is UNCERTAIN. No class is shown as a result.
6. **Result C.** Ahmed picks "olive". The model has no olive classes. The answer is UNSUPPORTED_CROP. The model is not even run.
7. **Result D.** The Python service is stopped. MS6 tells Ahmed: "Leaf check unavailable." His plans and his journal still work.

Tiny prediction question: the model says `Potato___Late_blight` with confidence 0.95, but Ahmed chose "tomato". What should the service answer? (Answer in chapter 10.)

## 4. What you must learn first

**Why this chapter?** You need a few words before you can read the rest.

| Word | Plain meaning | Tiny example |
|---|---|---|
| Python | A programming language | The model tools are written for it |
| FastAPI | A Python tool to build a small web service | Like Spring Boot, but in Python |
| Route | One address plus one action in FastAPI | `POST /predict-leaf` |
| Schema | The shape of the JSON that goes out | A class with fields `status`, `topClass`, ... |
| Model | A program with many learned numbers that turns an image into scores | One score per class |
| Weights | The file with those learned numbers | We download it; we do not create it |
| Pretrained | Already trained by someone else | We only use it |
| Training | Teaching a model with many labelled photos | **We do not do this** |
| Inference | Using a trained model on one new photo | This is all we do |
| Class | One name in the model's fixed list | `Tomato___Early_blight` |
| Confidence | A number from 0 to 1 that the model gives to its best class | 0.91 |
| Licence | The rules for using the model or the photos | "Apache-2.0" |
| Multipart upload | The way a browser sends a file over HTTP | The photo travels as a file part |
| Health endpoint | An address that says "I am alive" | `GET /health` |

Words like HTTP, JSON, status code, Docker and Eureka are explained in the Java handbooks and work the same here.

**Learning ladder**

| Level | Learn this | Where |
|---|---|---|
| 1. Essentials (must) | A FastAPI route that returns JSON; reading an uploaded file; what a class and a confidence are | FastAPI tutorial: https://fastapi.tiangolo.com/tutorial/ (standard address; not opened by the author) |
| 2. Helpful | Loading a model once at start; tests with FastAPI's test client; a Dockerfile for Python | The model card of the chosen model |
| 3. Optional | Registering a Python service in Eureka; a health page like Spring Boot Actuator | Module sheet, Workshop 2 activity: "find a solution that provides similar features in Node.js and Python" (VERIFIED) |

## 5. In scope, out of scope, and what NOT to do

**In scope**

- One real route that runs one existing model on one photo.
- A health route.
- Clear answers: CLASSIFIED, UNCERTAIN, UNSUPPORTED_CROP, INVALID_IMAGE.
- A written test of the model on real field photos **before** it is shown to anyone.

**Out of scope**

- Training or fine-tuning a model. **Forbidden in this project.**
- Any advice: no treatment, no product, no "water more", no "water less".
- Farms, plots, owners, tokens. MS6 checks the owner before it calls.
- Storing photos.

**What NOT to do. Each line would damage the team.**

| Do not | Why it hurts |
|---|---|
| Deliver only `GET /health` | The different-technology service would be hollow. It must do one real thing. |
| Show a class when the confidence is low | A wrong disease name can lead to a wrong treatment. Say UNCERTAIN. |
| Use the word "diagnosis" | The service cannot diagnose. The team cannot defend that word. |
| Let the browser call this service | It has no owner check. Only MS6 may call it. |
| Add "severity" or "recommended action" because a model card offers it | Nobody on the team can verify it. |
| Pick a model without reading its licence and class list | The team may not be allowed to use it, or it may not know our crops. |
| Connect the answer to MS4 or MS5 | A leaf class says nothing about water. |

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

## 8. Request flow

```mermaid
sequenceDiagram
    participant B as Browser
    participant G as Gateway
    participant M6 as MS6 (Java)
    participant M1 as MS1
    participant P as Python service
    B->>G: POST /api/v1/leaf-checks (photo) + token
    G->>M6: same request + token
    M6->>M1: is this plot the user's?
    M1-->>M6: yes
    M6->>M6: check file type and size
    M6->>P: POST /predict-leaf (photo, cropCode), no token
    P->>P: open image, resize, run the model once
    P-->>M6: status, class, confidence
    M6-->>B: result + limitations
```

Every arrow:

| Sender → receiver | What is sent | Why | If it fails |
|---|---|---|---|
| Browser → Gateway → MS6 | Photo and token | The Gateway is the only door. MS6 is the Java front of this feature | — |
| MS6 → MS1 | Owner check | The Python service cannot check owners | MS6 answers 503; no photo is sent on |
| MS6 → Python | Photo and crop code. **No token, no user data** | The farmer waits for the answer, so it is a REST call | MS6 answers "leaf check unavailable" (503). Nothing else in AquaWise is affected |

**Where is the JWT?** It stops at MS6. The Python service does not check tokens in this proposal. It is protected by the network: it is not published outside Docker and has no Gateway route. This is a classroom shortcut. A real product would add an identity for services.

**Timeout.** MS6 waits up to 20 seconds (ASSUMED). Measure the real time on the weakest laptop and write it down.

**Finding the service.** Simplest: MS6 uses the Docker service name. Course-friendly option: register the Python service in Eureka with a Python Eureka client library. The module sheet asks teams to look for exactly such Python solutions in Workshop 2 (VERIFIED). NEEDS TEACHER CONFIRMATION: which one she expects.

## 9. Events (asynchronous messages)

**This service does not publish and does not consume any event.**

Why: the farmer uploads a photo and waits for the answer on the screen. That is a question and an answer, so it is REST. Nothing here must be told to other services later.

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

## 11. Proposed project layout

All paths are PROPOSED. They are not paths of an existing repository.

```
shared-leaf-screening/
  requirements.txt         # list of Python libraries, with fixed versions
  Dockerfile               # how to build the box (CPU only)
  app/
    main.py                # creates the FastAPI app, loads the model once at start
    routes/
      health.py            # GET /health
      predict.py           # POST /predict-leaf
    schemas/
      prediction.py        # the shape of the JSON answer
    model_loader.py        # downloads or opens the weights, builds the model
    service/
      screening.py         # the rules of chapter 10 (no HTTP here)
    config.py              # limit, max file size, model name
  tests/
    test_rules.py          # rules with a fake model
    test_routes.py         # routes with the test client
  gate_test/
    photo_list.csv         # the fixed list of field photos and their true class
    run_gate_test.py       # runs the model on the list and counts
    RESULTS.md             # the real numbers, written after the run
```

| Folder or file | One rule |
|---|---|
| `routes` | Only receive and answer. No rule here. |
| `service` | All rules of chapter 10. Testable with a fake model. |
| `model_loader.py` | Load the model **once**, at start. Not at each request. |
| `schemas` | One answer shape for all cases. |
| `gate_test` | Proof that the team tested the model on real photos. |

## 12. Design tasks to do NOW (before approval)

The official deck says: **"No development before the design is approved."** (VERIFIED). The module sheet says Session 4 needs: an architecture diagram, task allocation, a schedule, and instructor approval. The deliverable is the team Git repository with the project documentation (VERIFIED).

So before approval you write and draw. You do not build features. A `GET /hello` is allowed only if the professor says so (reported by the team, NOT VERIFIED).

| # | Task | You produce | Done when |
|---|---|---|---|
| 1 | Read this handbook and file 00. | Your own half-page summary. | You can say chapter 2 without reading. |
| 2 | Draw your service alone: who calls you, whom you call. | One small diagram (copy chapter 8). | It matches file 00, section 2. |
| 3 | Write your data dictionary. | The table of chapter 6, checked by you. | Each field has a type, a unit and "required or optional". |
| 4 | Write your endpoint contracts. | The table of chapter 7 plus two JSON examples. | The owners of the services that call you have read it. |
| 5 | Write your acceptance tests in words. | The table of chapter 14. | Each test has one expected result. |
| 6 | Team review. | A list of questions and changes. | The team accepts or changes the contract. |
| 7 | Put all of it in the team repository as documents. | Markdown files and the diagram. | The professor can read them in Session 4. |

For this service, add two papers before Session 4: the model comparison table of chapter 20 filled by the team, and the question to the professor about the database and about Eureka (chapter 6 and chapter 8).

## 13. Implementation steps AFTER approval

Start this chapter only after the design is approved. Write down the **real** output you see at each step.

| # | You start with | Small action | Evidence you should see | If it fails |
|---|---|---|---|---|
| 1 | A laptop | Install Python and create a virtual environment. | `python --version` prints a version. | Use the version the model card asks for. |
| 2 | The environment | Install FastAPI and a server. Write `GET /health` that returns `{"status": "UP"}`. | The browser shows the JSON. | Check the port and the route. |
| 3 | The model comparison table | Choose one candidate. Read its licence and class list again. | One line in the README: model, licence, classes for our crops. | If the licence is unclear, do not use the model. |
| 4 | The chosen model | **Gate test first** (chapter 10): run the model on the fixed photo list with a small script. | `RESULTS.md` with real counts. | If the line is missed, tell the team now, not in week nine. |
| 5 | The model card | Write `model_loader.py`. Load the model once at start. | `/health` shows `"modelLoaded": true`. Write down load time and memory use. | Check the file path and the library versions. |
| 6 | Chapter 10 | Write the rules in `service/screening.py` with a fake model. | Unit tests pass for CLASSIFIED, UNCERTAIN, UNSUPPORTED_CROP. | Fix the rule, not the expected value. |
| 7 | Chapter 7 | Write `POST /predict-leaf`. Check type and size first. | A real leaf photo returns a JSON answer. Write down the time per photo. | Test with a tiny image first. |
| 8 | A PDF file, a 20 MB file | Send them. | 415 and 413. The model is not run. | Add the checks before opening the file. |
| 9 | The route | Write tests with the test client. | Tests are green on your laptop. | — |
| 10 | A working service | Write the Dockerfile (CPU only). Add the service to Docker Compose on the internal network. Do not publish its port. | From inside the network, `/health` answers. From the laptop's browser, it does not. | Remove the `ports` line. |
| 11 | MS6's client | Call the service from MS6 with one photo. | MS6 shows the answer. With the Python container stopped, MS6 shows "unavailable" and the rest works. | Check the service name and the timeout. |
| 12 | All of the above | Commit small steps. Write the README with the measured numbers. | A teammate can start the service from the README. | Commit more often. |

Illustrative route (ILLUSTRATIVE / NOT EXECUTED; names are examples):

```python
@router.post("/predict-leaf", response_model=Prediction)
async def predict_leaf(image: UploadFile = File(...), cropCode: str = Form(...)):
    data = await image.read()
    check_type_and_size(image.content_type, len(data))   # 415 or 413
    return screening.screen(data, cropCode)               # the rules of chapter 10
```

## 14. Test plan

"Unit" = the rules with a fake model. "Integration" = the route with the real model. "Demo" = shown live through MS6.

| # | Kind | Scenario | Expected |
|---|---|---|---|
| 1 | Unit | Fake model says tomato class, 0.91; crop TOMATO | CLASSIFIED |
| 2 | Unit | Fake model says 0.48 | UNCERTAIN; `topClass` is `null` |
| 3 | Unit | Fake model says a potato class, 0.95; crop TOMATO | UNCERTAIN, reason "another crop" |
| 4 | Unit | Crop `OLIVE` | UNSUPPORTED_CROP; the model is not called |
| 5 | Integration | A text file renamed to `.jpg` | 400 INVALID_IMAGE |
| 6 | Integration | A PDF | 415 |
| 7 | Integration | A 20 MB image | 413 |
| 8 | Integration | `cropCode` missing | 422 |
| 9 | Integration | `GET /health` after start | `"modelLoaded": true` |
| 10 | Integration | One real leaf photo | A JSON answer with every field of chapter 6; time written down |
| 11 | Integration | The same photo twice | The same answer both times |
| 12 | Demo | Python container stopped; upload through MS6 | "Leaf check unavailable"; plans and journal still work |
| 13 | Unit | Search every answer for "diagnosis" as a claim, "treatment", "water" advice | Only the denial sentences of the limits contain these words |
| 14 | Gate | The fixed list of field photos | Real counts written in `RESULTS.md`, compared with the line fixed before |

## 15. Failure and security scenarios

| What breaks | What the user sees | What happens | No data leak because |
|---|---|---|---|
| The service is down | "Leaf check unavailable" | MS6 answers 503 for this feature only | No photo was stored |
| The model is still loading | "Try again in a moment" | 503 from `/predict-leaf` | — |
| A very large file | "File too large" | MS6 refuses it first; the Python service refuses it too | The file is dropped |
| A file that is not an image | "Not a valid image" | 400 or 415 | — |
| The laptop is slow | A long wait, then a timeout message | MS6 stops waiting after its timeout | — |
| Someone tries to call the service from outside | No answer | The port is not published; no Gateway route | — |
| The model is sure and wrong | A wrong class with high confidence | The limits text is always shown; the gate numbers are on the screen | — |

Security list: only JPEG and PNG; size limit; open the image with a safe image library; never run or save the uploaded file; never write the photo into a log.

## 16. Your work, and what you hand to teammates

**The team gives to others**

| Artifact | For whom |
|---|---|
| The JSON answer for each status (four examples) | Student 6 |
| The list of supported crop codes and their classes | Students 3 and 6, front-end owner |
| `RESULTS.md` of the gate test | The team and the professor |
| Measured load time, memory use and time per photo on the weakest laptop | The owner of Docker Compose |
| The README with licence and model card link | Everyone |

**Tell Student 6 BEFORE you change:** a status name, a field name, the limit, the size limit, or the route path.

## 17. Safe extensions

**A. Easy, inside this service only**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Return the three best classes instead of one, when CLASSIFIED | Low | More honest picture | Longer answer | MS6 | New optional field |
| A page `GET /info` with model name, licence, class list | Low | Easy to defend | None | — | New route |
| A simple check "is the photo too dark or too small?" | Low | Fewer bad inputs | False refusals | — | Only a warning text |

**B. Needs a contract discussion**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| Register in Eureka | Low to medium | Fits the course's Workshop 2 activity | One more library | MS6 | Keep the Docker name as fallback |
| A token check between MS6 and Python | Medium | Safer | More setup in Keycloak | MS6 | Add it as an optional setting first |
| A second crop list when MS3 adds a crop | Low | Stays in step with MS3 | The model may not know the crop | MS3, MS6 | Answer UNSUPPORTED_CROP |

**C. Needs team and professor approval**

| Idea | Cost | Value | Risk | Touches | How not to break |
|---|---|---|---|---|---|
| A small PostgreSQL table of results | Medium | Matches the deck's shared service with a database | More to run | Team | Chapter 6 gives the minimum table |
| Replace the image job by climate statistics in Python | Medium | No model risk; fits the water story | Not what the professor reportedly suggested | MS2 | Decide before Session 4 |
| Fine-tune the model on Tunisian photos | High | Better results | **Forbidden: no training in this project** | — | Not allowed |

## 18. Five-minute defense

**Script (about five minutes, simple English)**

"This is the shared Python service, Plant Disease Image Screening. The problem: the farmer sees spots on a leaf and wants a first idea. The service takes one photo and answers with a possible class from a fixed list, or it says uncertain.

It is written in Python with FastAPI, because the model tools are in Python and the project needs a second technology. It uses one existing pretrained model. We trained nothing.

It has no database in our proposal. It keeps no photo.

A request comes like this. The browser sends the photo to the Gateway and to MS6. MS6 checks the owner and the file. Then MS6 calls our route `POST /predict-leaf`. We open the image, run the model once, and apply one rule: below the limit, or another crop than the farmer chose, we answer uncertain.

One failure: if our service is down, MS6 shows 'leaf check unavailable'. Plans and journal still work, because nothing in the water path uses us.

Our tests: a confident class, a low score, another crop, an unsupported crop, a file that is not an image. And a gate test on real field photos, with the pass line written before the run. Here are the real numbers.

Why not another design? We could train our own model, but that is forbidden and we have no data. We could show a class always, but a wrong disease name is worse than 'uncertain'."

**Ten questions you may get**

1. Did you train this model?
2. Which licence does it have?
3. Which crops and classes does it know?
4. What does confidence 0.91 mean?
5. How good is it on real field photos?
6. Can it tell that a plant needs water?
7. Why is there no database?
8. Why does only MS6 call it?
9. What happens when it is down?
10. Is this a diagnosis?

**Model answers**

1. No. We use existing weights. We only run inference.
2. We read it on the model card and wrote it in the README. (Say the real licence of your chosen model.)
3. Only the classes on its list. For our crops: (read your list). Olive, for example, is not supported.
4. It is the model's score for its best class. It is not the chance of being right, above all on field photos.
5. We measured it in the gate test. (Say your real numbers.) Published work shows a large drop from laboratory photos to field photos.
6. No. Its classes are diseases. It never touches water numbers.
7. The proposal is stateless. The official deck's shared service has a database, so we asked the professor. We have a small table ready if she wants one.
8. MS6 checks the owner and the file. Our service has no owner check, so it is not reachable from outside.
9. Only the leaf check is unavailable. Everything else works.
10. No. It is a first screen. The screen says so every time.

## 19. Definition of Done

You are done when you can show each line, with real evidence from your own laptop.

- [ ] `GET /health` answers and shows `"modelLoaded": true`.
- [ ] `POST /predict-leaf` returns each of the four statuses in a test.
- [ ] The README names the model, its licence, its classes for our crops, and the card link.
- [ ] `RESULTS.md` holds the real gate-test counts and the pass line written before the run.
- [ ] Load time, memory use and time per photo are measured on the weakest laptop and written down.
- [ ] The service runs in Docker Compose. Its port is not published. MS6 can call it.
- [ ] With the service stopped, the rest of AquaWise works (shown live).
- [ ] No photo is stored. No answer gives advice about treatment or water.
- [ ] Commits are regular; each team member who worked on it is visible in Git.
- [ ] Nothing was trained or fine-tuned.

**Say it without notes:** "Our service solves the question 'which known leaf-disease class does this photo look like, if any?'. It receives one photo and a crop code from MS6. It stores nothing. It sends back a class with a confidence, or 'uncertain', or 'unsupported crop'. It uses Python and FastAPI because the model tools are in Python and the course asks for a different technology. If it fails, only the leaf check is unavailable; all water features keep working."

## 20. Sources, assumptions, open decisions, handoff

**Sources**

| Source | Status |
|---|---|
| Official mini-project presentation (13 slides) | VERIFIED, read on 16 November 2026 |
| Official module sheet | VERIFIED, read on 16 November 2026 |
| Team proposal "AquaWise Technical Architecture Proposal v1" | Read in full. PROPOSED, not approved. |
| Professor's messages to the team; team repository | NOT SEEN by the author |
| Vendor pages listed in file 00, section 13 | VERIFIED on the dates given there |

**Model candidates. None is chosen. None is accepted.**

| Candidate | What the author saw | Licence | Our crops | Field evidence | Status |
|---|---|---|---|---|---|
| `neghani/plantvillage-mobilenetv2`, https://huggingface.co/neghani/plantvillage-mobilenetv2 | Card opened on 14 November 2026. MobileNetV2, about 2.31 million numbers, Safetensors file, 38 classes for 14 crops | Apache-2.0 for the model. The licence of the main training photos is not stated on the card | Tomato: 10 classes. Bell pepper: 2 classes | Self-reported: 16.0% on 25 real-world photos; a 284-image test is mentioned without numbers. No test by other people | VERIFIED card; model NOT tested by us |
| `Abuzaid01/plant-disease-classifier`, https://huggingface.co/Abuzaid01/plant-disease-classifier | Search excerpt on 16 November 2026. EfficientNet-B2, 14 classes | Not seen | Tomato yes (6 classes). Pepper no | Only a laboratory-style test split is reported (about 99%) | NOT opened in full |
| `wambugu71/crop_leaf_diseases_vit`, https://huggingface.co/wambugu71/crop_leaf_diseases_vit | Search excerpt on 16 November 2026. Small Vision Transformer | Apache 2.0 on the card (another page of the same project shows a different licence) | Corn, potato, rice, wheat. **No tomato, no pepper** | Not seen | NOT opened in full; does not fit our crops |
| `Daksh159/plant-disease-mobilenetv2`, https://huggingface.co/Daksh159/plant-disease-mobilenetv2 | Search excerpt on 16 November 2026. MobileNetV2, 38 classes | Not seen | Probably tomato and pepper (same 38-class data) | Only a validation score on similar photos (95%) | NOT opened in full. Its card offers "severity" and "recommended action": do not use those |

How to read the table: a high score on laboratory-style photos is **not** evidence for field photos. The study behind this warning: Mohanty, Hughes and Salathé, 2016, https://arxiv.org/abs/1604.03169 (VERIFIED on 14 November 2026: 99.35% against 31.4%).

**What the team must check for the chosen model:** licence of the model **and** of its training photos; exact class list; file format; memory and time on a laptop CPU (the cards seen give no CPU numbers); the gate test.

**Assumptions (ASSUMED)**

- Limit 0.85 to start. File limit 5 MB. JPEG and PNG only. MS6 timeout 20 seconds.
- The service is reached by its Docker name unless the professor asks for Eureka.

**Open decisions (NEEDS TEACHER CONFIRMATION)**

- Is a stateless Python service without a database accepted as the shared, different-technology service?
- Is one such service enough for a team of six?
- Is the image model expected, or only one possible idea?
- Should the Python service register in Eureka?

**Handoff.** Student 6 needs the four example answers and the route path. The owner of Docker Compose needs the measured memory use.

**This handbook is a proposed plan. It is not deployed code. No output in it was produced by running a program.**

## Self-test

Try to answer before you look at the answer key below.

1. Does the team train the model?
2. The best score is 0.48 and the limit is 0.85. What is the status?
3. The farmer chose "tomato" and the model says a potato class with 0.95. What is the status?
4. Who is allowed to call this service?
5. What must be written **before** the gate test is run?
6. The service is down. What still works?

## Answer key

1. No. It uses an existing pretrained model. Training is forbidden in this project.
2. UNCERTAIN.
3. UNCERTAIN, because the class belongs to another crop.
4. Only MS6, from inside the Docker network.
5. The fixed list of photos and the pass line.
6. Everything except the leaf check.
