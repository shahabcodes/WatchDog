# The "Check pictures" model

Shield's per-app "Check pictures" runs this model on the child's phone
(`child-app/src/main/assets/picture-check-v1.onnx`, about 22 MB).

- **Source:** [Marqo/nsfw-image-detection-384](https://huggingface.co/Marqo/nsfw-image-detection-384)
  on Hugging Face, `model.safetensors`, licensed Apache 2.0. Marqo reports 98.56%
  accuracy on their own test set; we have not measured it ourselves.
- **What it is:** a ViT-Tiny (5.6 million parameters) fine-tuned to tell explicit
  pictures from safe ones. Input 384 x 384, RGB, each channel scaled to -1..1
  (mean 0.5, std 0.5). Output: two numbers, `NSFW` first, then `SFW`.
- **Conversion:** `convert.py` loads the weights with timm, exports ONNX (opset 17)
  and checks the export against PyTorch on random inputs (they agreed to 1e-6).
  No quantisation: the file holds the original 32-bit weights.

```
python -m venv venv
venv/Scripts/python -m pip install --index-url https://download.pytorch.org/whl/cpu torch
venv/Scripts/python -m pip install timm onnx onnxruntime onnxscript
venv/Scripts/python convert.py   # writes nsfw.onnx
```

In Shield: `PictureClassifier.kt` (runs it), `PictureChecker.kt` (when, and what
counts as a hit: one frame at 0.97 or two in a row at 0.80). A new model file gets
a new name (`-v2`), since Shield copies it out of the APK once by name and size.
