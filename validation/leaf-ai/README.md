# Leaf suggestion: check it and explain it

The experimental model is part of the normal application. Start AquaWise as the [README](../../README.md) says, open
<http://localhost:4200/leaf-check>, choose tomato or bell pepper and tick "Also suggest a possible disease". Genuine photos
to try are in [Backend/leaf-screening/tests/images](../../Backend/leaf-screening/tests/images/ATTRIBUTION.md).

From the root of the project, in CMD:

```cmd
validation\ms4\check.cmd test
validation\ms4\check.cmd test no-model
```

The first command checks the whole chain with real tokens and real photos, after the MS4 scenario. The second hides the
model file for a moment and checks that colours still work, then puts everything back.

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
available. `check.cmd test no-model` shows it live.

**Accuracy or coverage?** Accuracy: how often an answer is right. Coverage: how often there is an answer. A model that
answers once and is right has 100 % accuracy and almost no use, so we always give both.
