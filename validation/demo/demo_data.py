"""One demonstration farm, created through the real API: "aquawise demo-data". It invents no result: MS4 calculates the water,
Open-Meteo gives the weather, and the leaf photo is a real one. Running it twice changes nothing."""
import sys
from datetime import datetime, timedelta, timezone

from client import api, ok, photo

USER = sys.argv[1] if len(sys.argv) > 1 else "farmer"
FARM = "Demonstration farm, Kairouan"
TODAY = datetime.now(timezone(timedelta(hours=1))).date()
call = lambda path, method="GET", body=None: api(path, method, body, USER)


def create(name, path, body, method="POST"):
    status, result = call(path, method, body)
    ok(name, status in (200, 201), "" if status in (200, 201) else f"{status} {result}")
    return result


if any(farm["name"] == FARM for farm in call("/ms1/api/v1/farms")[1]):
    sys.exit(f"The account {USER} already has the demonstration farm. Nothing was changed.")
place = {"latitude": 35.68, "longitude": 10.1}
farm = create("Farm of 2 ha", "/ms1/api/v1/farms", {"name": FARM, "areaM2": 20000, **place})
plots = f"/ms1/api/v1/farms/{farm['id']}/plots"
tomato = create("Tomato plot, drip, 90 % efficiency", plots, {"name": "Tomato plot", "areaM2": 5000, "irrigationMethod": "DRIP", "efficiencyFraction": 0.9, "flowLps": 1.5, **place})
pepper = create("Pepper plot, sprinkler, 75 % efficiency", plots, {"name": "Pepper plot", "areaM2": 3000, "irrigationMethod": "SPRINKLER", "efficiencyFraction": 0.75, "flowLps": 2, **place})
crops = {crop["code"]: crop["id"] for crop in call("/ms3/api/v1/crops")[1]}
create("Suitability of tomato", "/ms3/api/v1/crop-assessments", {"plotId": tomato["id"], "cropId": crops["TOMATO"]})
planting = create("Tomatoes planted 75 days ago", "/ms3/api/v1/plantings", {"plotId": tomato["id"], "cropId": crops["TOMATO"], "plantedOn": str(TODAY - timedelta(days=75))})
create("Basin of 200 m3 with 120 m3", "/ms5/api/v1/water-sources", {"name": "Main basin", "type": "Basin", "region": "Kairouan", "capacityM3": 200, "currentLevelM3": 120, "farmId": farm["id"], "hasStorage": True})
create("Delivery expected in three days", "/ms5/api/v1/water-deliveries", {"farmId": farm["id"], "expectedDate": str(TODAY + timedelta(days=3)), "expectedVolumeM3": 40})
week = create("Water plan of seven days", "/ms4/api/v1/water-estimates/week", {"plantingId": planting["publicId"], "startDate": str(TODAY), "days": 7})
create("Second revision, five days", f"/ms4/api/v1/water-estimates/week/{week['planId']}", {"days": 5}, "PUT")
seasons = "/ms4/api/v1/water-estimates/season"
for months, label in ((2, "Two months"), (3, "Three months")):
    create(f"Saved seasonal estimate: {label.lower()}", seasons, {"plantingId": planting["publicId"], "fromMonth": f"{TODAY:%Y-%m}", "months": months, "label": label})
create("Water applied today", "/ms6/api/v1/irrigation-records", {"plotId": tomato["id"], "date": str(TODAY), "volumeM3": 12, "note": "Morning irrigation"})
create("Alert when the maximum temperature reaches 35 degrees", f"/ms2/api/v1/environment/farms/{tomato['id']}/conditions", {"name": "Heat", "metric": "DAILY_MAX_TEMPERATURE_C", "operator": "GTE", "threshold": 35, "enabled": True})
for name, plot, crop in (("tomato-healthy-westjava", tomato, "TOMATO"), ("pepper-bacterial-spot-plantdoc", pepper, "BELL_PEPPER")):
    status, check = photo(f"/images/{name}.jpg", plot["id"], crop, True, USER)
    ok(f"Leaf photo {name}", status == 201, check["candidateLabel"] or check["reason"])
print(f"DEMONSTRATION DATA READY for {USER}: open http://localhost:4200 and choose the plot \"Tomato plot\".")
