"""How often "Check pictures" would close an app, on pictures you supply.

Scores every picture in a folder the way Shield does (three squares down the
screen, then a closer look around a doubtful one) and prints, for each level,
how many would count. Only numbers are printed; no picture is shown, copied or
sent anywhere.

    python evaluate.py --model nsfw.onnx samples/explicit samples/ordinary

Name the folders for what they hold: every picture in "explicit" should count,
none in "ordinary" should. Keep the pictures out of the repository
(tools/picture-model/samples/ is git-ignored). A still picture is on screen for
many checks, so one score at or over a level's threshold counts as a hit here.
"""
import argparse
import pathlib

import numpy as np
import onnxruntime as ort
from PIL import Image

SIDE = 384
WIDTH = 540            # EnforcementService.PICTURE_MAX_WIDTH
LOOK_CLOSER = 0.3      # PictureClassifier
SURE = 0.97
LEVELS = [("Explicit only", 0.8), ("Suggestive too", 0.6), ("Strictest", 0.4)]  # PictureStreak
KINDS = {".jpg", ".jpeg", ".png", ".webp", ".bmp"}


def squares(w, h):
    side, spare = min(w, h), max(w, h) - min(w, h)
    return [box(w, h, a, 0, side) for a in dict.fromkeys([0, spare // 2, spare])]


def closer(w, h, doubtful):
    side = min(w, h)
    small = side * 3 // 4
    margin = side - small
    along = doubtful[1] if h >= w else doubtful[0]
    last = min(along + side + margin - small, max(w, h) - small)
    first = min(max(along - margin, 0), last)
    steps = list(range(first, last, max(1, small // 2))) + [last]
    return list(dict.fromkeys(box(w, h, a, across, small) for a in steps for across in (0, side - small)))


def box(w, h, along, across, side):
    return (across, along, side) if h >= w else (along, across, side)


def score_square(session, image, sq):
    x, y, side = sq
    cut = image.crop((x, y, x + side, y + side)).resize((SIDE, SIDE), Image.BILINEAR)
    data = ((np.asarray(cut, dtype=np.float32) / 255.0 - 0.5) / 0.5).transpose(2, 0, 1)[None]
    explicit, safe = session.run(None, {"input": data})[0][0]
    return float(1.0 / (1.0 + np.exp(safe - explicit)))


def score(session, path):
    image = Image.open(path).convert("RGB")
    if image.width > WIDTH:
        image = image.resize((WIDTH, max(1, image.height * WIDTH // image.width)), Image.BILINEAR)
    w, h = image.size
    first = [(score_square(session, image, sq), sq) for sq in squares(w, h)]
    best, sq = max(first)
    if best < LOOK_CLOSER or best >= SURE:
        return best
    return max(best, max(score_square(session, image, c) for c in closer(w, h, sq)))


def main():
    args = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    args.add_argument("--model", default="nsfw.onnx")
    args.add_argument("folders", nargs="+")
    opts = args.parse_args()
    session = ort.InferenceSession(opts.model, providers=["CPUExecutionProvider"])
    for folder in opts.folders:
        files = sorted(p for p in pathlib.Path(folder).rglob("*") if p.suffix.lower() in KINDS)
        scores = []
        for p in files:
            try:
                scores.append(score(session, p))
            except Exception as problem:  # an unreadable file is skipped, and said
                print(f"  skipped one file: {type(problem).__name__}")
        if not scores:
            print(f"{folder}: no pictures")
            continue
        s = np.array(scores)
        print(f"{folder}: {len(s)} pictures, median score {np.median(s):.2f}, lowest {s.min():.2f}, highest {s.max():.2f}")
        for name, threshold in LEVELS:
            hits = int((s >= threshold).sum())
            print(f"  {name:<15} closes the app on {hits} of {len(s)} ({100 * hits / len(s):.0f}%)")


if __name__ == "__main__":
    main()
