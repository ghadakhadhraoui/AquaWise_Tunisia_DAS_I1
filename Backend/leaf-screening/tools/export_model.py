"""Run with local pinned Safetensors and processor files in weights/. No remote model code."""
import json
from pathlib import Path
import torch
from transformers import MobileNetV2ForImageClassification

torch.set_num_threads(2)
net = MobileNetV2ForImageClassification.from_pretrained("weights", use_safetensors=True, local_files_only=True).eval()
class Classifier(torch.nn.Module):
    def __init__(self):
        super().__init__()
        self.net = net
    def forward(self, x):
        return self.net(pixel_values=x).logits
torch.onnx.export(Classifier().eval(), torch.zeros(1,3,224,224), "candidate.onnx", opset_version=17,
                  input_names=["pixels"],output_names=["logits"])
Path("labels.json").write_text(json.dumps(net.config.id2label, indent=2))
