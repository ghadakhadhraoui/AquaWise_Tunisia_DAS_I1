# Leaf experiment: run it, check it, explain it

## Run it beside the normal application

Needs Docker with about 5 GB of free memory, and Git Bash. From the root of this branch:

```
bash validation/leaf-ai/run.sh start      # builds and starts a second AquaWise, project "aquawise-leaf-ai"
bash validation/leaf-ai/run.sh test       # the MS4 scenario, then the leaf scenario, with real tokens and photos
bash validation/leaf-ai/run.sh no-model   # hides the model file: colours must still work
bash validation/leaf-ai/run.sh model      # brings it back
bash validation/leaf-ai/run.sh stop       # keeps its data
```

Open <http://localhost:4300>, in a private window if you also use the normal site. Everything is separate: containers,
volumes and ports (site 4300, Gateway 18180, Keycloak 8280, Eureka 8861, RabbitMQ 15772). `run.sh` copies the realm and
the Nginx file to `Backend/isolated/` and changes only their ports.

Tests without Docker: `python -m pytest` in `Backend/leaf-screening`, `./mvnw -pl Backend/irrigation-journal-service test`,
and `npx ng test` in `Frontend`.

To measure the model again, clone PlantDoc, then run this in the leaf image, with `tools/` and the clone mounted and Git
installed: `python -m tools.evaluate plantdoc <clone>`.

## For the defence

**In one sentence.** Our shared Python service measures leaf colours, and on request it compares a tomato or bell pepper
photo with known disease classes, using an existing model that runs on our own machine.

**One request.** The browser sends the photo to the Gateway. MS6 checks the token, then asks MS1 who owns the plot. MS6
finds the Python service through Eureka and sends only the photo and the crop. Python measures the colours. If the farmer
asked, it reduces the photo to 224 × 224, runs the model once and applies our rules. MS6 saves the result. The photo is
dropped.

**Why another technology?** The model tools are in Python. FastAPI makes them a small service, and Eureka lets Java find it.

**What did we do ourselves?** We did not train the model. We compared seven models on the same field photos, checked for
copied photos, wrote the rules that decide when *not* to answer, and connected the service safely.

**Why is it called experimental?** Our rule was written first: at least half of the answers right, and at least half of the
photos answered. The model answers 15 % to 38 % of field photos. That misses the second half of the rule, and we did not
change the rule to make it pass.

**Is 0.88 a probability?** No. It is the raw score of the best class. Show the late blight photo: the model says "Early
blight" with 0.88, and it is wrong.

**What if the model fails?** The colours are still measured and saved, and the page says that the suggestion is not
available. `run.sh no-model` shows it live.

**Accuracy or coverage?** Accuracy: how often an answer is right. Coverage: how often there is an answer. A model that
answers once and is right has 100 % accuracy and almost no use, so we always give both.
