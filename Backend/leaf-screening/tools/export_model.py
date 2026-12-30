"""How the bundled model file was made. Not needed to run the service.

Python 3.13, torch 2.16.0 (CPU), timm 1.0.32, safetensors, onnx, onnxruntime 1.32.0. Put branch_a_convnext_tiny.safetensors,
from the revision in app/model/NOTICE.md, in the current folder.
"""
import hashlib
from pathlib import Path

import timm
import torch
from onnxruntime.quantization import QuantType, quantize_dynamic
from safetensors.torch import load_file

SOURCE = Path("branch_a_convnext_tiny.safetensors")
assert hashlib.sha256(SOURCE.read_bytes()).hexdigest() == "d79f88465d9a7705fd32f69d6ff56a16dc0de905389bb781891ae3499b4eee2c"
model = timm.create_model("convnext_tiny", num_classes=38)
model.load_state_dict(load_file(SOURCE))
torch.onnx.export(model.eval(), torch.zeros(1, 3, 224, 224), "full.onnx", opset_version=17,
                  input_names=["pixels"], output_names=["logits"], dynamo=False)
# 111 MB become 34 MB: only the large matrix multiplications are stored with 8 bits.
quantize_dynamic("full.onnx", "convnext-tiny-field-int8.onnx", op_types_to_quantize=["MatMul", "Gemm"],
                 weight_type=QuantType.QInt8)
