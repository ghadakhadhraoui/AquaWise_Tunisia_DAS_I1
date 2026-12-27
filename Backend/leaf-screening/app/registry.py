"""Small Eureka REST client for the single Uvicorn process."""
import asyncio
import json
import logging
import os
import socket
from contextlib import asynccontextmanager, suppress
from urllib.request import Request, urlopen

server = os.getenv("EUREKA_URL")
host = socket.gethostname()
service = "LEAF-SCREENING"
instance = host + ":8000"
url = f"{server}/apps/{service}"


def request(method):
    body = None
    target = url + "/" + instance
    if method == "POST":
        target = url
        ip = socket.gethostbyname(host)
        body = json.dumps({"instance": {
            "instanceId": instance, "hostName": ip, "ipAddr": ip, "app": service,
            "vipAddress": "leaf-screening", "secureVipAddress": "leaf-screening",
            "status": "UP", "port": {"$": 8000, "@enabled": "true"},
            "healthCheckUrl": f"http://{ip}:8000/health",
            "dataCenterInfo": {"@class": "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo",
                               "name": "MyOwn"}
        }}).encode()
    with urlopen(Request(target, data=body, method=method,
                         headers={"Content-Type": "application/json"}), timeout=4):
        pass


async def heartbeat():
    method = "POST"
    while True:
        try:
            await asyncio.to_thread(request, method)
            method = "PUT"
            await asyncio.sleep(20)
        except OSError as error:
            logging.warning("Eureka registration retry: %s", error)
            method = "POST"
            await asyncio.sleep(3)


@asynccontextmanager
async def lifespan(app):
    if not server:
        yield
        return
    task = asyncio.create_task(heartbeat())
    try:
        yield
    finally:
        task.cancel()
        with suppress(asyncio.CancelledError):
            await task
        with suppress(OSError):
            await asyncio.to_thread(request, "DELETE")
