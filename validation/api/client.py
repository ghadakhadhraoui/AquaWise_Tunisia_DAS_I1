"""Small HTTP client for the live checks. Real Gateway, real Keycloak tokens, nothing simulated. Tokens are never printed."""
import json
import sys
from pathlib import Path
from urllib import error, parse, request

GATEWAY = "http://gateway:8080"
KEYCLOAK = "http://keycloak:8080/realms/aquawise/protocol/openid-connect/token"
REALM = json.loads(Path("/realm.json").read_text(encoding="utf-8-sig"))
_tokens = {}


def send(url, method="GET", data=None, headers=None):
    try:
        with request.urlopen(request.Request(url, data=data, method=method, headers=headers or {}), timeout=75) as answer:
            status, body = answer.status, answer.read()
    except error.HTTPError as answer:
        status, body = answer.code, answer.read()
    try:
        return status, json.loads(body)
    except ValueError:
        return status, body.decode("utf8", "replace")


def token(user):
    if user not in _tokens:
        password = next(u for u in REALM["users"] if u["username"] == user)["credentials"][0]["value"]
        form = parse.urlencode({"username": user, "password": password, "client_id": "aquawise-postman", "grant_type": "password"})
        _tokens[user] = send(KEYCLOAK, "POST", form.encode())[1]["access_token"]
    return _tokens[user]


def api(path, method="GET", body=None, user="farmer", kind="application/json"):
    headers = {"Authorization": "Bearer " + token(user)} if user else {}
    if body is not None:
        headers["Content-Type"] = kind
        body = body if isinstance(body, bytes) else json.dumps(body).encode()
    return send(GATEWAY + path, method, body, headers)


def photo(path, plot, crop, laboratory=False, user="farmer"):
    fields = {"plotId": plot, "cropCode": crop, "laboratory": str(laboratory).lower()}
    body = b"".join(f'--edge\r\nContent-Disposition: form-data; name="{k}"\r\n\r\n{v}\r\n'.encode() for k, v in fields.items())
    body += b'--edge\r\nContent-Disposition: form-data; name="file"; filename="leaf.jpg"\r\nContent-Type: image/jpeg\r\n\r\n'
    return api("/ms6/api/v1/leaf-checks", "POST", body + Path(path).read_bytes() + b"\r\n--edge--\r\n", user,
               "multipart/form-data; boundary=edge")


def ok(name, condition, detail=""):
    print("[PASS]" if condition else "[FAIL]", name, detail, flush=True)
    if not condition:
        sys.exit("STOPPED AT THE FIRST FAILURE")
