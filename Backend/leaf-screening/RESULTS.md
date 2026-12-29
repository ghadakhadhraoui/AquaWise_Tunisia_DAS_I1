# Leaf model validation

The field gate failed. The normal farmer workflow measures visible colours. Only the explicit laboratory option runs classification. An answer is a candidate class, never a diagnosis or treatment suggestion.

## Frozen evaluation

[Gate](GATE.md) and [manifest](field-manifest.json) were written before inference. We used all 86 distinct tomato and bell pepper images in the test split of [PlantDoc](https://github.com/pratikkayal/PlantDoc-Dataset/tree/5467f6012d78d1c446145d5f582da6096f852ae8), Singh et al., CODS-COMAD 2020, [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). We did not redistribute the photographs. Folder labels were mapped to the nearest model taxonomy as recorded in [evaluate.py](tools/evaluate.py). Files were checked against the upstream Git blob identifiers. PlantDoc differs from the PlantVillage training data named on the model card, but images may overlap with the author's prior evaluation. This is a cross-dataset check, not independent clinical or local agronomic validation.

| Metric | Result |
|---|---:|
| Correct / wrong / uncertain | 15 / 12 / 59 |
| Accuracy on 27 answers | 55.56% |
| Coverage | 31.40% |
| Correct over all 86 images | 17.44% |
| Session load | 0.148 s |
| Mean wall time including image read and verification | 96.79 ms |
| Peak evaluator RSS | 282.46 MiB |

Measured in the local Linux Docker environment using CPU inference with two intra-op threads. These numbers are specific to this run. The model needed both 50% accuracy on answers and 50% coverage. Scores are raw softmax values, not calibrated probabilities of disease. [Per-image outcomes](field-results.json) include the raw top candidate even for abstentions. The farmer API omits that candidate for uncertain results.

## Model and reproducibility

[neghani/plantvillage-mobilenetv2](https://huggingface.co/neghani/plantvillage-mobilenetv2/tree/d33601185b32cf05b3942661b8d84ffb86dc48ec) is an Apache-2.0 MobileNetV2 classifier. See [notice](app/NOTICE-model.txt), [license](app/LICENSE-model.txt) and [class map](app/labels.json). We converted the pinned Safetensors weights to ONNX without retraining. Both healthy and disease classes are available for tomato (indices 28–37) and bell pepper (18–19). All other crops are unsupported in lab mode. The normal screen accepts other plants for colour analysis.

- Source weights SHA-256 `f1a98e77629c36b5fe90a0fbed7ba56f097ce419c6dad8456bd135f36ea8d426`.
- Bundled ONNX SHA-256 `c03c2a5eccf2d5bc46249ebf4c85e054fc8a64a362f9228c7d3ad0f3706003be`.
- For conversion, put the pinned model.safetensors and config.json in weights/ under a scratch directory. Run tools/export_model.py from that directory using Python 3.12, CPU PyTorch 2.6.0, transformers 4.52.4, safetensors 0.5.3 and onnx 1.17.0. Conversion is unnecessary for Docker startup.
- To repeat the evaluation, copy app/candidate.onnx and field-manifest.json to a scratch directory. Put the corresponding original PlantDoc files at field/<sha> without extensions, using each path and SHA in the manifest. From that directory run tools/evaluate.py with Pillow 12, NumPy and ONNX Runtime 1.22.1. This writes field-results.json. The preprocessing uses bilinear short-side 256, a 224 centre crop and normalization to [-1,1].
