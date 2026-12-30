"""Live check of Gateway -> MS6 -> FastAPI -> ONNX, with real Keycloak tokens and real photos. Started by validation/ms4/check.cmd test.
It creates its own farm and plot. Argument "no-model": only the colour fallback is checked."""
import io
import json
import sys
import time
from pathlib import Path
from urllib import error, parse, request
from uuid import uuid4

from PIL import Image

G = "http://gateway:8080"
KEYCLOAK = "http://keycloak:8080/realms/aquawise/protocol/openid-connect/token"
CHECKS = "/ms6/api/v1/leaf-checks"
REALM = json.loads(Path("/realm.json").read_text(encoding="utf-8-sig"))


def send(url, method="GET", data=None, headers=None):
    try:
        with request.urlopen(request.Request(url, data=data, method=method, headers=headers or {}), timeout=60) as answer:
            status, body = answer.status, answer.read()
    except error.HTTPError as answer:
        status, body = answer.code, answer.read()
    try:
        return status, json.loads(body)
    except ValueError:
        return status, None


def token(user):
    password = next(u for u in REALM["users"] if u["username"] == user)["credentials"][0]["value"]
    form = parse.urlencode({"username": user, "password": password, "client_id": "aquawise-postman", "grant_type": "password"})
    return send(KEYCLOAK, "POST", form.encode())[1]["access_token"]


TOKENS = {user: token(user) for user in ("farmer", "farmer2", "viewer")}


def api(path, method="GET", body=None, user="farmer", kind="application/json"):
    headers = {"Content-Type": kind} if body is not None else {}
    if user:
        headers["Authorization"] = "Bearer " + TOKENS[user]
    return send(G + path, method, json.dumps(body).encode() if isinstance(body, dict) else body, headers)


def check(photo, crop="TOMATO", laboratory=None, user="farmer", kind="image/jpeg", path=CHECKS):
    edge = uuid4().hex
    fields = {"plotId": PLOT, "cropCode": crop} | ({} if laboratory is None else {"laboratory": laboratory})
    body = b"".join(f'--{edge}\r\nContent-Disposition: form-data; name="{k}"\r\n\r\n{v}\r\n'.encode() for k, v in fields.items())
    body += f'--{edge}\r\nContent-Disposition: form-data; name="file"; filename="leaf"\r\nContent-Type: {kind}\r\n\r\n'.encode()
    return api(path, "POST", body + photo + f"\r\n--{edge}--\r\n".encode(), user, f"multipart/form-data; boundary={edge}")


def ok(name, condition, detail=""):
    print("[PASS]" if condition else "[FAIL]", name, detail, flush=True)
    if not condition:
        sys.exit("LEAF SCENARIO FAILED")


def picture(size, colour, kind="PNG"):
    data = io.BytesIO()
    Image.new("RGB", size, colour).save(data, kind)
    return data.getvalue()


stop = time.monotonic() + 100
while (state := api("/leaf/health"))[0] != 200 and time.monotonic() < stop:
    time.sleep(3)
place = {"latitude": 35.68, "longitude": 10.1}
farm = api("/ms1/api/v1/farms", "POST", {"name": "QA leaf " + uuid4().hex[:6], "areaM2": 20000, **place})[1]
PLOT = api(f"/ms1/api/v1/farms/{farm['id']}/plots", "POST", {"name": "QA leaf plot", "areaM2": 5000, **place})[1]["id"]
photos = sorted(Path("/images").glob("*.jpg"))
first = photos[0].read_bytes()

if "no-model" in sys.argv:
    ok("health says that only colours work", state[1]["status"] == "ok" and state[1]["modelAvailable"] is False)
    status, saved = check(first, laboratory="true")
    ok("without the model, the colours are measured and saved", status == 201 and saved["status"] == "MODEL_UNAVAILABLE"
       and saved["greenPercent"] is not None and saved["candidateLabel"] is None)
    ok("the colour check does not change", check(first)[1]["status"] == "UNCERTAIN")
    sys.exit()

ok("model loaded, not validated in the field", state[1]["modelAvailable"] is True and state[1]["fieldValidated"] is False,
   f"{state[1]['modelName']} {state[1]['modelVersion']}, threshold {state[1]['threshold']}")
status, saved = check(first)
ok("without the option, only colours", status == 201 and saved["modelName"] == "colour-measure" and saved["candidateLabel"] is None
   and saved["experimental"] is None, f"green {saved['greenPercent']} %")
for photo in photos:
    crop = "BELL_PEPPER" if photo.stem.startswith("pepper") else "TOMATO"
    status, saved = check(photo.read_bytes(), crop, "true")
    ok(f"real photo {photo.name}", status == 201 and saved["status"] in ("CLASSIFIED", "UNCERTAIN") and saved["greenPercent"] is not None
       and (saved["candidateLabel"] is None) == (saved["status"] == "UNCERTAIN"),
       f"-> {saved['candidateLabel'] or saved['status'] + ' ' + str(saved['reason'])} {saved['modelScore'] or ''}")
saved = check(first, "LETTUCE", "true")[1]
ok("lettuce is not classified", saved["status"] == "UNSUPPORTED_CROP" and saved["candidateLabel"] is None)
saved = check(picture((400, 400), (205, 205, 210)), laboratory="true", kind="image/png")[1]
ok("a picture without a plant gets no suggestion", saved["reason"] == "TOO_LITTLE_PLANT" and saved["candidateLabel"] is None)
ok("a text file named as a photo is refused", check(b"hello", laboratory="true")[0] == 400)
ok("a PDF is refused", check(b"%PDF-1.7", kind="application/pdf")[0] == 415)
ok("more than 5 MB is refused", check(b"0" * (5 * 1024 * 1024 + 10))[0] == 413)
ok("more than 16 megapixels is refused", check(picture((4100, 4000), (40, 130, 50)), kind="image/png")[0] == 413)
ok("no token 401, viewer 403, another farmer 403",
   [check(first, laboratory="true", user=u)[0] for u in (None, "viewer", "farmer2")] == [401, 403, 403])
ok("another farmer cannot read the history", [api(f"{CHECKS}?plotId={PLOT}", user=u)[0] for u in (None, "viewer", "farmer2")] == [401, 403, 403])
status, history = api(f"{CHECKS}?plotId={PLOT}")
ok("the owner reads the checks, newest first", status == 200 and len(history) == len(photos) + 3
   and history == sorted(history, key=lambda c: c["createdAt"], reverse=True) and "ownerSub" not in history[0])
ok("the browser cannot reach the Python service", [check(first, path=p)[0] for p in ("/leaf/predict-leaf?cropCode=TOMATO", "/leaf/screen")] == [403, 403]
   and check(first, path="/leaf/predict-leaf/?cropCode=TOMATO")[0] in (403, 404))
print("LEAF SCENARIO PASSED")
