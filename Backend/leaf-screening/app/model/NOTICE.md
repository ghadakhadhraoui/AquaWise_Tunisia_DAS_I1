# Model notice

**ConvNeXt-Tiny field classifier** (branch A of "Hybrid crop disease classifier"), by Akbarali Orazimbetov and
Mirzaakbar Hudayberdiev, Tashkent University of Information Technologies. MIT License, see LICENSE-model.txt.

- Weights: <https://huggingface.co/Artikbayevich/crop-disease-hybrid>, revision `ef5d1fa636af5e93f867abca0ffca21027ddfd3e`
- Code: <https://github.com/Artikbayevich/crop-disease-hybrid>
- Source file `branch_a_convnext_tiny.safetensors`, SHA-256 `d79f88465d9a7705fd32f69d6ff56a16dc0de905389bb781891ae3499b4eee2c`
- File here `convnext-tiny-field-int8.onnx`, SHA-256 `cb649236a8efedfd91870e4619f5c46b207d711d90c9755e52d832af4db1243c`

Changes made by AquaWise: converted to ONNX and compressed to 8 bits (`tools/export_model.py`). No retraining.
The second branch (U²-Net and EfficientNetV2-S) is not used: its author found no significant gain from it (p = 0.55).

The authors trained it on PlantVillage (<https://github.com/spMohanty/PlantVillage-Dataset>) and on the training photos of
PlantDoc, Singh et al., CODS-COMAD 2020 (<https://github.com/pratikkayal/PlantDoc-Dataset>, CC BY 4.0). They ask
to check both licences before any commercial use.
