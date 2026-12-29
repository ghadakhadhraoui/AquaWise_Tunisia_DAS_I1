# Team integration

The root Maven build, Backend/docker-compose.yml and Frontend are the active stack. Use the startup instructions in the root README. Standalone reports describe the revisions from their authors and may use different ports, Java versions and test data.

- MS1, MS2, MS5 and MS6 team revisions arrived through main at 29bcdae. The earlier MS5 gateway guide is here for reference.
- The MS4 product branch contains the dashboard and local demo history. The team runtime keeps the Java 17 Gateway, JWT relay, event delivery and weekly forecasting. The standalone MS4 service from the product and individual review branches is under implementation/ms4-standalone. Its evaluation scripts and contracts describe that standalone revision.
- The original Nour-MS3 implementation is under implementation. The separate MS3 V2 Spring module is under implementation/ms3-v2, with its original reports in this directory. The team service adds catalogue search, detail, stages and daily plot coefficients using the shared CropSeason calculations and owner checks. The Angular Crop Advisor reads the catalogue through the Gateway and uses MS3 planting records. See [Final validation](Final-validation.md).
- The two standalone crop and water modules are reference copies and are outside the root reactor. Starting them alongside the team stack can cause port collisions.

Use git log --first-parent --merges to inspect integration decisions and git show <merge>^2:<path> to recover a contributor's original file.
