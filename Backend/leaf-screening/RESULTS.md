# Experimental leaf classification: what was measured

**The model did not pass the field test of the team.** The service says `fieldValidated: false`, the option is off by
default, and an answer is a candidate class, never a diagnosis. The colour measurement does not use this model.

## The model

| | |
|---|---|
| Architecture | ConvNeXt-Tiny, a convolutional network of 28 million parameters, 38 classes (12 for tomato and bell pepper) |
| Source, licence, checksums | [app/model/NOTICE.md](app/model/NOTICE.md), MIT |
| Trained by its authors on | PlantVillage (laboratory photos), then about 2,000 PlantDoc field photos. We trained nothing |
| Our change | Converted to ONNX and compressed to 8 bits: 111 MB became 34 MB ([tools/export_model.py](tools/export_model.py)) |
| Preprocessing, from the model card | EXIF rotation, short side 256 px (bilinear), centre 224 × 224, ImageNet mean and deviation |

## The rules

An answer needs all of these. Otherwise the result is `UNCERTAIN` with a reason, and no disease name.

1. The photo is at least 100 px wide and high, and not longer than 4 times its short side (`UNUSABLE_PHOTO`).
2. At least 10 % of it has plant colours. If not, the model is not asked (`TOO_LITTLE_PLANT`).
3. The best of the 38 classes belongs to the crop that the farmer selected (`OTHER_CROP`).
4. Its raw score is at least **0.85** (`LOW_SCORE`).

The team fixed the threshold 0.85 and the pass line during its first trial, with another model, before this one was
known (`Backend/leaf-screening/GATE.md` on the branch `integration/team-local`): at least 50 % accuracy on answers **and** at least 50 % coverage.
The authors of this model propose 0.5. Both were measured with [tools/evaluate.py](tools/evaluate.py), which runs the
code of the service itself, in its Docker image, on 30 December 2026.

**Accuracy** is the share of right names among the answers. **Coverage** is the share of photos that got an answer.

| Field photos | Threshold | Right | Wrong | Uncertain | Accuracy | Coverage | Pass line |
|---|---|---:|---:|---:|---:|---:|---|
| PlantDoc, the 86 test photos of the team | **0.85** | 31 | 1 | 54 | 96.9 % | 37.2 % | missed |
| | 0.5 | 57 | 11 | 18 | 83.8 % | 79.1 % | reached |
| PlantDoc without 12 copied photos (74) | **0.85** | 27 | 1 | 46 | 96.4 % | 37.8 % | missed |
| | 0.5 | 49 | 10 | 15 | 83.1 % | 79.7 % | reached |
| West Java, tomato in fields (240) | **0.85** | 26 | 26 | 188 | 50.0 % | 21.7 % | missed |
| | 0.5 | 66 | 90 | 84 | 42.3 % | 65.0 % | missed |
| Abu Dhabi, tomato in a greenhouse (502) | **0.85** | 71 | 5 | 426 | 93.4 % | 15.1 % | missed |
| | 0.5 | 181 | 83 | 238 | 68.6 % | 52.6 % | reached |
| PlantWild, tomato (328) | **0.85** | 88 | 31 | 209 | 73.9 % | 36.3 % | missed |
| | 0.5 | 133 | 87 | 108 | 60.5 % | 67.1 % | reached |
| PlantWild, bell pepper (66) | **0.85** | 12 | 0 | 54 | 100 % | 18.2 % | missed |
| | 0.5 | 25 | 3 | 38 | 89.3 % | 42.4 % | missed |

We keep 0.85. The lower value would reach the pass line on some sets, but only by accepting many more wrong names
(11 instead of 1 on the 86 photos), and it still fails in West Java. Changing the threshold is a decision of the team.

For comparison, the first trial (MobileNetV2, laboratory photos only) had 15 right, 12 wrong and 59 uncertain on the
same 86 photos at 0.85: 55.6 % accuracy, 31.4 % coverage.

## Where the photos come from

| Set | Source and licence | Notes |
|---|---|---|
| PlantDoc | [Singh et al., 2020](https://github.com/pratikkayal/PlantDoc-Dataset), CC BY 4.0 | Official test photos. The model was trained on the training photos of the same collection |
| West Java | [tomatica/tomato-leaf-disease](https://huggingface.co/datasets/tomatica/tomato-leaf-disease), CC BY 4.0 | 40 random photos per class (seed 42), chosen before any test |
| Abu Dhabi | [Shafay, 2026](https://doi.org/10.6084/m9.figshare.31145998.v2), CC BY 4.0 | All 502 photos. 58 % are mosaic virus, which makes the average look better than it is |
| PlantWild | [Wei et al., 2024](https://huggingface.co/datasets/uqtwei2/PlantWild), CC BY-NC-ND 4.0 | Official test photos, without copies. Used for measuring only |

Copies between the test photos and the PlantDoc and PlantWild training photos were searched with image fingerprints.
Twelve of the 86 PlantDoc photos have one. No copy of a West Java or Abu Dhabi photo was found.

## Known failures

- **Confident and wrong.** `tests/images/tomato-late-blight-westjava.jpg` is labelled late blight. The answer is
  "Early blight" with a score of 0.88. Half of the West Java answers are wrong at 0.85.
- **Healthy leaves.** Many healthy leaves are not recognised, and a sick leaf can be called healthy. So "Healthy leaf" is
  shown with a warning.
- **Wrong crop.** 166 lettuce, celery and carrot photos were sent as "tomato": 22 of them (13 %) got a tomato answer,
  mostly a virus. Sent as "bell pepper", 2 did. The farmer must select the real crop.
- **Unknown diseases** cannot be answered: the list has 10 tomato classes and 2 bell pepper classes.
- **Labels** come from the authors of the photo sets, not from a laboratory. Two sets even give the same photo different
  names. No photo comes from Tunisia.
- **Large phone photos** above 5 MB or 16 megapixels are refused, as for the colour check.

## Speed and memory

Docker Desktop on a 12-thread laptop, one photo of 640 px, 30 requests: `/predict-leaf` 29 ms (median), `/screen` 13 ms.
The container uses 177 MiB after these requests and 217 MiB at its peak, against 45 MiB for the service without the
model. The image grows from 276 MB to 608 MB, mostly ONNX Runtime and NumPy. No graphics card, no download at run time.
