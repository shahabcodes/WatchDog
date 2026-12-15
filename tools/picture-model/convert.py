"""Exports Marqo/nsfw-image-detection-384 to ONNX and checks it against PyTorch. See README.md."""
import json, sys, numpy as np, torch, timm, onnxruntime as ort
m = timm.create_model("hf_hub:Marqo/nsfw-image-detection-384", pretrained=True).eval()
cfg = timm.data.resolve_model_data_config(m)
print("data_config", cfg)
print("labels", m.pretrained_cfg.get("label_names"))
print("params", sum(p.numel() for p in m.parameters()))
x = torch.randn(1, 3, 384, 384)
torch.onnx.export(m, x, "nsfw.onnx", input_names=["input"], output_names=["logits"], opset_version=17, dynamo=False)
s = ort.InferenceSession("nsfw.onnx", providers=["CPUExecutionProvider"])
worst = 0.0
for i in range(5):
    x = torch.randn(1, 3, 384, 384)
    with torch.no_grad(): a = m(x).numpy()
    b = s.run(None, {"input": x.numpy()})[0]
    worst = max(worst, float(np.abs(a - b).max()))
print("max abs logit difference torch vs onnx", worst)
import time; t=time.time()
for _ in range(5): s.run(None, {"input": x.numpy()})
print("ms per run on this PC", (time.time()-t)/5*1000)
