"""Healthy containers are not enough: the Gateway needs a few more seconds to find every service in Eureka.
Used by "aquawise start". Read-only."""
import sys
import time

from client import api, send

ADDRESSES = [f"http://frontend/api/ms{n}/v3/api-docs" for n in range(1, 7)]
stop = time.monotonic() + 120
missing = ADDRESSES
while time.monotonic() < stop:
    try:
        missing = [address for address in ADDRESSES if send(address)[0] != 200]
        # Services also find each other: MS6 asks MS1, MS3 answers its catalogue, the Gateway finds Python.
        if not missing and all(api(path)[0] == 200 for path in ("/ms1/api/v1/farms", "/ms3/api/v1/crops", "/leaf/health")):
            sys.exit(0)
    except OSError:
        pass
    time.sleep(2)
sys.exit("Not ready after two minutes: " + (", ".join(missing) or "login or Python service"))
