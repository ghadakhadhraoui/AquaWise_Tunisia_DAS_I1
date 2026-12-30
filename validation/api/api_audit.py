"""Checkpoint 2, live: discovery, configuration, security, CRUD, business rules and status codes of every service.
Started by "aquawise test". It works on its own QA farm and removes what the API can remove."""
import time
from datetime import date, datetime, timedelta, timezone
from uuid import uuid4

from client import api, ok, send

NOBODY = str(uuid4())
TODAY = datetime.now(timezone(timedelta(hours=1))).date()


def codes(name, wanted, *calls):
    """Each call must answer with its status."""
    seen = [api(*call[:1], **call[1])[0] if isinstance(call, tuple) else api(call)[0] for call in calls]
    ok(name, seen == wanted, str(seen))


# ---- Spring Cloud ----
names = {a["name"]: {i["status"] for i in a["instance"]} for a in send("http://eureka:8761/eureka/apps", headers={"Accept": "application/json"})[1]["applications"]["application"]}
wanted = {"MS1-FARM-PLOT", "MS2-AGRO-ENVIRONMENT", "MS3-CROP-SUITABILITY", "MS4-WATER-DEMAND", "MS5-WATER-BUDGET", "MS6-IRRIGATION-JOURNAL", "API-GATEWAY", "LEAF-SCREENING"}
ok("Eureka: six services, Gateway and Python are UP", wanted <= set(names) and all(names[n] == {"UP"} for n in wanted))
shared = send("http://config:8888/ms4-water-demand/docker")[1]
ok("Config Server answers with the shared and the MS4 settings", {s["name"].split("/")[-1] for s in shared["propertySources"]} == {"ms4-water-demand.properties", "application.properties"})
for n in range(1, 7):
    status, doc = send(f"http://gateway:8080/ms{n}/v3/api-docs")
    operations = [o for path in doc["paths"].values() for o in path.values()]
    complete = all(any(code.startswith("2") for code in o["responses"]) and (o.get("summary") or o["operationId"].startswith(("hello", "receipt"))) for o in operations)
    ok(f"Swagger of MS{n} through the Gateway", send(f"http://gateway:8080/ms{n}/swagger-ui/index.html")[0] == 200 and complete
       and "bearerAuth" in doc["components"]["securitySchemes"], f"{len(operations)} operations")

# ---- Security ----
READS = ["/ms1/api/v1/farms", "/ms2/api/v1/environment/farms", "/ms3/api/v1/crops", f"/ms4/api/v1/water-estimates/week?plotId={NOBODY}",
         "/ms5/api/v1/water-sources", f"/ms6/api/v1/irrigation-records?plotId={NOBODY}&from=2026-01-01&to=2026-01-02", "/leaf/health"]
codes("No token: 401 on every service", [401] * 7, *[(p, {"user": None}) for p in READS])
codes("Role viewer: 403 on every service", [403] * 7, *[(p, {"user": "viewer"}) for p in READS])
ok("A changed token is refused", send("http://gateway:8080" + READS[0], headers={"Authorization": "Bearer x.y.z"})[0] == 401)
codes("Internal and Python addresses are closed", [403] * 4, f"/ms1/internal/plots/{NOBODY}/access", f"/ms3/internal/plantings/{NOBODY}",
      ("/leaf/screen", {"method": "POST"}), ("/leaf/predict-leaf", {"method": "POST"}))

# ---- MS1 ----
place = {"latitude": 35.68, "longitude": 10.1}
status, farm = api("/ms1/api/v1/farms", "POST", {"name": "QA audit " + uuid4().hex[:6], "areaM2": 20000, **place})
status2, plot = api(f"/ms1/api/v1/farms/{farm['id']}/plots", "POST", {"name": "QA audit plot", "areaM2": 5000, "irrigationMethod": "SPRINKLER", "efficiencyFraction": 0.8, "flowLps": 2, **place})
ok("MS1 creates a farm and a plot", (status, status2) == (201, 201))
P, F = plot["id"], farm["id"]
status, changed = api(f"/ms1/api/v1/plots/{P}/irrigation-setup", "PUT", {"irrigationMethod": "SPRINKLER", "efficiencyFraction": 0.75, "flowLps": 2})
ok("MS1 changes the efficiency and keeps method and flow", status == 200 and changed["efficiencyFraction"] == 0.75 and changed["irrigationMethod"] == "SPRINKLER" and changed["flowLps"] == 2)
codes("MS1 rules: bad latitude 400, plot too large 409, unknown 404, bad id 400, other farmer 403", [400, 409, 404, 400, 403],
      ("/ms1/api/v1/farms", {"method": "POST", "body": {"name": "x", "areaM2": 1, "latitude": 95, "longitude": 10}}),
      (f"/ms1/api/v1/farms/{F}/plots", {"method": "POST", "body": {"name": "big", "areaM2": 99999, **place}}),
      f"/ms1/api/v1/plots/{NOBODY}", "/ms1/api/v1/plots/abc", (f"/ms1/api/v1/plots/{P}", {"user": "farmer2"}))

# ---- MS2 ----
status, weather = api(f"/ms2/api/v1/environment/farms/{P}/weather")
ok("MS2 weather, climate and soil are real and sourced", status == 200 and weather["demoData"] is False and "open-meteo" in weather["weatherSnapshot"]["provider"].lower())
status, climate = api("/ms2/api/v1/climate/historical?lat=35.68&lon=10.1")
last = (TODAY - timedelta(days=5)).year - 1
ok("MS2 past climate: twelve complete months of ten full years", status == 200 and climate["demoData"] is False and (climate["fromYear"], climate["toYear"]) == (last - 9, last)
   and len(climate["months"]) == 12 and all(0 < m["et0LowMm"] <= m["et0TypicalMm"] <= m["et0HighMm"] for m in climate["months"]), f"{climate['fromYear']}-{climate['toYear']}, {climate['provider']}")
rules = f"/ms2/api/v1/environment/farms/{P}/conditions"
cold = {"name": "QA cold", "metric": "TEMPERATURE_C", "operator": "LTE", "threshold": 55, "enabled": True}
status, rule = api(rules, "POST", cold)
first, second = (api(f"/ms2/api/v1/environment/farms/{P}/evaluate", "POST")[1] for _ in range(2))
ok("MS2 condition: created, matched once, no duplicate alert", status == 201 and first["generated"] == 1 and second["generated"] == 0)
note = next(n for n in api(f"/ms2/api/v1/environment/notifications?farmId={P}")[1] if n["title"] == "QA cold")
codes("MS2 CRUD: read, change, notification read, delete, then 404", [200, 200, 200, 204, 404], f"{rules}/{rule['id']}", (f"{rules}/{rule['id']}", {"method": "PUT", "body": {**cold, "enabled": False}}),
      (f"/ms2/api/v1/environment/notifications/{note['id']}/read", {"method": "PATCH"}), (f"{rules}/{rule['id']}", {"method": "DELETE"}), f"{rules}/{rule['id']}")
codes("MS2 rules: empty 400, wrong latitude 400, other farmer 403", [400, 400, 403], (rules, {"method": "POST", "body": {}}), "/ms2/api/v1/climate/historical?lat=200&lon=10", (rules, {"user": "farmer2"}))

# ---- MS3 ----
crops = {c["code"]: c for c in api("/ms3/api/v1/crops")[1] if c["code"]}
ok("MS3 catalogue has the five reference crops", {"TOMATO", "BELL_PEPPER", "CARROT", "LETTUCE", "CELERY"} == set(crops))
tomato = crops["TOMATO"]["id"]
codes("MS3 reference crops cannot be changed", [403], (f"/ms3/api/v1/crops/{tomato}/kc-stages", {"method": "POST", "body": {"stage": "QA", "kc": 9}}))
status, check = api("/ms3/api/v1/crop-assessments", "POST", {"plotId": P, "cropId": tomato})
ok("MS3 explains its suitability checks", status == 201 and len(check["checks"]) == 3)
status, planting = api("/ms3/api/v1/plantings", "POST", {"plotId": P, "cropId": tomato, "plantedOn": str(TODAY - timedelta(days=75))})
pid = planting["publicId"]
codes("MS3 rules: second planting 409, unknown crop 404, other farmer 403", [409, 404, 403], ("/ms3/api/v1/plantings", {"method": "POST", "body": {"plotId": P, "cropId": tomato, "plantedOn": str(TODAY)}}),
      "/ms3/api/v1/crops/999999", (f"/ms3/api/v1/plantings?plotId={P}", {"user": "farmer2"}))

# ---- MS4 ----
weeks = "/ms4/api/v1/water-estimates/week"
status, week = api(weeks, "POST", {"plantingId": pid, "startDate": str(TODAY), "days": 3})
day = week["days"][0]
ok("MS4 calculation: ET0 x Kc, mm to m3, efficiency", status == 201 and all(abs(a - b) < 0.02 for a, b in ((day["etcMm"], day["et0Mm"] * day["kc"]), (day["cropUseM3"], day["etcMm"] * 5), (day["grossM3"], day["cropUseM3"] / 0.75))),
   f"{day['et0Mm']} mm x {day['kc']} -> {day['grossM3']:.2f} m3")
W = f"{weeks}/{week['planId']}"
codes("MS4 rules: empty 400, eight days 400, unknown 404, other farmer 403", [400, 400, 404, 403], (weeks, {"method": "POST", "body": {}}),
      (weeks, {"method": "POST", "body": {"plantingId": pid, "startDate": str(TODAY), "days": 8}}), f"{weeks}/{NOBODY}", (W, {"user": "farmer2"}))
again = api(weeks, "POST", {"plantingId": pid, "startDate": str(TODAY), "days": 3})[1]
ok("MS4 duplicate request: the same plan gets a new revision, never a second plan", (again["planId"], again["revision"]) == (week["planId"], 2)
   and len(api(f"{weeks}?plotId={P}")[1]) == 1)
ok("MS4 update keeps every old revision", api(W, "PUT", {"days": 2})[1]["revision"] == 3 and [r["revision"] for r in api(W + "/revisions")[1]] == [1, 2, 3])
day = api(W)[1]["days"][0]

# ---- MS5 ----
sources = "/ms5/api/v1/water-sources"
basin = {"name": "QA basin", "type": "Basin", "region": "Kairouan", "capacityM3": 200, "currentLevelM3": 120, "farmId": F, "hasStorage": True}
status, source = api(sources, "POST", basin)
S = f"{sources}/{source['id']}"
codes("MS5 CRUD and rules: read 200, change 200, second source 409, level above capacity 400, unknown 404, other farmer 403", [200, 200, 409, 400, 404, 403], S, (S, {"method": "PUT", "body": {**basin, "currentLevelM3": 100}}),
      (sources, {"method": "POST", "body": basin}), (sources, {"method": "POST", "body": {**basin, "currentLevelM3": 900}}), f"{sources}/999999", (S, {"user": "farmer2"}))
status, delivery = api("/ms5/api/v1/water-deliveries", "POST", {"farmId": F, "expectedDate": str(TODAY), "expectedVolumeM3": 40})
D = f"/ms5/api/v1/water-deliveries/{delivery['id']}"
got = api(D + "/received", "PATCH", {"receivedDate": str(TODAY), "volumeM3": 35})[1]
ok("MS5 delivery: expected, then received", status == 201 and got["receivedVolumeM3"] == 35)

# ---- MS6 and RabbitMQ ----
records = "/ms6/api/v1/irrigation-records"
status, entry = api(records, "POST", {"plotId": P, "date": str(TODAY), "durationMin": 60, "flowLps": 2, "note": "QA"})
R = f"{records}/{entry['id']}"
ok("MS6 estimates the volume from minutes and flow", status == 201 and abs(entry["volumeM3"] - 7.2) < 1e-6 and entry["volumeKind"] == "ESTIMATED")


def eventually(test, limit=20):
    stop = time.monotonic() + limit
    while not test():
        if time.monotonic() > stop:
            return False
        time.sleep(0.5)
    return True


ok("RabbitMQ: the entry reaches MS5 with its volume", eventually(lambda: api(f"/ms5/api/v1/irrigation-receipts/{entry['id']}")[0] == 200))
days = lambda: api(f"/ms6/api/v1/irrigation-analytics?plotId={P}&from={TODAY}&to={TODAY}")[1]["days"]
ok("RabbitMQ: MS6 compares the plan of MS4 with the entry", eventually(lambda: days() and abs((days()[0]["plannedGrossM3"] or 0) - day["grossM3"]) < 0.01), f"difference {days()[0]['differenceM3']} m3")
codes("MS6 CRUD and rules: change 200, future day 400, negative 400, other farmer 403, delete 204, then 404", [200, 400, 400, 403, 204, 404], (R, {"method": "PUT", "body": {"plotId": P, "date": str(TODAY), "volumeM3": 8}}),
      (records, {"method": "POST", "body": {"plotId": P, "date": str(TODAY + timedelta(days=3)), "volumeM3": 1}}), (records, {"method": "POST", "body": {"plotId": P, "date": str(TODAY), "volumeM3": -1}}),
      (R, {"user": "farmer2"}), (R, {"method": "DELETE"}), R)

# ---- Clean up through the API ----
codes("Clean up: plan, delivery, source, planting, plot", [204, 204, 204, 200, 200], (W, {"method": "DELETE"}), (D, {"method": "DELETE"}), (S, {"method": "DELETE"}),
      (f"/ms3/api/v1/plantings/{pid}/status", {"method": "PATCH", "body": {"status": "ABANDONED"}}), (f"/ms1/api/v1/plots/{P}/archived", {"method": "PATCH", "body": {"archived": True}}))
ok("RabbitMQ: the deleted plan disappears from MS5 and MS6", eventually(lambda: all(p["planId"] != week["planId"] for p in api("/ms5/api/water-plans")[1]) and not any(d["plannedGrossM3"] for d in days())))
print("API AUDIT PASSED")
