"""Evaluate the fixed PlantDoc subset. Run in a disposable container with /work/field mounted."""
import hashlib
import json
import time
import resource
from pathlib import Path
import numpy as np
import onnxruntime as ort
from PIL import Image

labels = {
    "Bell_pepper leaf": 19, "Bell_pepper leaf spot": 18, "Tomato leaf": 37,
    "Tomato Early blight leaf": 29, "Tomato Septoria leaf spot": 32,
    "Tomato leaf bacterial spot": 28, "Tomato leaf late blight": 30,
    "Tomato leaf mosaic virus": 36, "Tomato leaf yellow virus": 35, "Tomato mold leaf": 31
}
files = json.loads(Path("field-manifest.json").read_text())
assert len(files) == 86
options = ort.SessionOptions()
options.intra_op_num_threads = 2
start = time.perf_counter()
session = ort.InferenceSession("candidate.onnx", options, providers=["CPUExecutionProvider"])
load = time.perf_counter() - start
start = time.perf_counter()
correct = wrong = uncertain = 0
rows = []
for item in files:
    path = Path("field") / item["sha"]
    data = path.read_bytes()
    assert hashlib.sha1(f"blob {len(data)}\0".encode()+data).hexdigest() == item["sha"]
    expected = labels[item["path"].split("/")[1]]
    with Image.open(path) as raw:
        im = raw.convert("RGB")
        width, height = im.size
        short = min(width, height)
        im = im.resize((width*256//short,height*256//short), Image.Resampling.BILINEAR)
        x,y = (im.width-224)//2, (im.height-224)//2
        pixels = np.asarray(im.crop((x,y,x+224,y+224)),dtype=np.float32)
    logits = session.run(None, {"pixels":(pixels.transpose(2,0,1)[None]/127.5)-1})[0][0]
    scores = np.exp(logits - logits.max())
    predicted = int(scores.argmax())
    probability = float(scores[predicted]/scores.sum())
    allowed = {18,19} if expected < 20 else set(range(28,38))
    if probability < 0.85 or predicted not in allowed:
        uncertain += 1
        outcome = "uncertain"
    elif expected == predicted:
        correct += 1
        outcome = "correct"
    else:
        wrong += 1
        outcome = "wrong"
    rows.append(dict(sha=item["sha"], expected=expected, top=predicted, score=round(probability,5), outcome=outcome))
elapsed = time.perf_counter() - start
print(dict(total=len(files), unique=len({i["sha"] for i in files}), correct=correct, wrong=wrong, uncertain=uncertain,
           coverage=(correct+wrong)/len(files), accuracy=correct/max(1,correct+wrong),
           loadSeconds=load, msPerPhoto=1000*elapsed/len(files), peakMiB=resource.getrusage(resource.RUSAGE_SELF).ru_maxrss/1024))
Path("field-results.json").write_text(json.dumps(rows,indent=2))
