"""Measures the code that farmers use (app.main.suggest) on field photos. It never trains anything.

  python -m tools.evaluate plantdoc <git clone of PlantDoc> [ids to leave out .json]
  python -m tools.evaluate folder <folder with one sub-folder per label, for example "Early blight" or "Pepper/Healthy leaf">

The rules of the team: an answer needs the best class to belong to the selected crop and to reach the threshold.
Gate: at least 50 % accuracy on answers AND at least 50 % coverage.
"""
import io
import json
import subprocess
import sys
from collections import Counter
from pathlib import Path

from PIL import Image

from app import classifier, main

PLANTDOC = "5467f6012d78d1c446145d5f582da6096f852ae8"
FOLDERS = {
    "Bell_pepper leaf": ("BELL_PEPPER", "Healthy leaf"), "Bell_pepper leaf spot": ("BELL_PEPPER", "Bacterial spot"),
    "Tomato leaf": ("TOMATO", "Healthy leaf"), "Tomato Early blight leaf": ("TOMATO", "Early blight"),
    "Tomato Septoria leaf spot": ("TOMATO", "Septoria leaf spot"),
    "Tomato leaf bacterial spot": ("TOMATO", "Bacterial spot"), "Tomato leaf late blight": ("TOMATO", "Late blight"),
    "Tomato leaf mosaic virus": ("TOMATO", "Mosaic virus"),
    "Tomato leaf yellow virus": ("TOMATO", "Yellow leaf curl virus"), "Tomato mold leaf": ("TOMATO", "Leaf mold"),
}


def plantdoc(clone, left_out=()):
    """Reads the official test photos from Git, because some file names are not allowed on Windows."""
    def git(*words):
        return subprocess.run(["git", "-c", "safe.directory=*", "-C", clone, *words], capture_output=True, check=True).stdout
    for line in git("ls-tree", "-r", "-z", PLANTDOC, "test/").decode().split("\0"):
        if line:
            blob, path = line.split("\t")[0].split()[2], line.split("\t")[1]
            if path.split("/")[1] in FOLDERS and blob not in left_out:
                yield blob, *FOLDERS[path.split("/")[1]], io.BytesIO(git("cat-file", "blob", blob))


def folder(root):
    for path in sorted(Path(root).rglob("*.jpg")):
        yield path.name, "BELL_PEPPER" if "Pepper" in path.parts else "TOMATO", path.parent.name, path


def run(photos):
    rows = []
    kept = classifier.decide
    for name, crop, truth, source in photos:
        with Image.open(source) as image:
            photo = main.upright(image)
        seen = {}
        # One look at the photo, judged with both thresholds.
        classifier.decide = lambda c, values: {str(t): kept(c, values, t) for t in (0.85, 0.5)}
        result = main.suggest(photo, crop)
        classifier.decide = kept
        for limit in ("0.85", "0.5"):
            answer = result.get(limit, result)
            seen[limit] = answer.get("label") or answer["reason"]
        rows.append({"photo": name, "crop": crop, "truth": truth, **seen})
    return rows


def report(rows):
    for limit in ("0.85", "0.5"):
        answers = [r for r in rows if r[limit] in classifier.NAMES.values()]
        right = sum(r[limit] == r["truth"] for r in answers)
        accuracy, coverage = right / max(1, len(answers)), len(answers) / len(rows)
        print(f"threshold {limit}: {len(rows)} photos, {right} right, {len(answers) - right} wrong, "
              f"{len(rows) - len(answers)} uncertain | accuracy on answers {accuracy:.1%} | coverage {coverage:.1%} | "
              f"gate {'passed' if accuracy >= 0.5 and coverage >= 0.5 else 'NOT passed'}")
        print("   not answered:", dict(Counter(r[limit] for r in rows if r not in answers)))


if __name__ == "__main__":
    kind, place, *more = sys.argv[1:]
    result = run(plantdoc(place, json.loads(Path(more[0]).read_text()) if more else ()) if kind == "plantdoc" else folder(place))
    report(result)
