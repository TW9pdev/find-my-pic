"""Downloads the original SigLIP 2 files (850 MB), at a fixed revision, and checks every checksum.
Usage: python telecharger.py source_folder"""
import hashlib, os, sys, urllib.request
U = "https://huggingface.co/onnx-community/siglip2-base-patch16-224-ONNX/resolve/dedd1e35000301332db9d8d769b3c0f9d5af72ad/"
F = {"tokenizer.json": "cb9140fae3ac5122c972d37adf83e1248471a38147ad76f8215c8872c6fd8322",
     "onnx/vision_model_q4.onnx": "03e61be280fb24114facd87a1e1e6b2b654aad49845686da2f930c72740914aa",
     "onnx/text_model_q4.onnx": "debdfb569a650dccafa48592aae3c6b7614b2db29a428569e30ee97f1d5f39ed"}
D = sys.argv[1]; os.makedirs(D, exist_ok=True)
def somme(p): return hashlib.file_digest(open(p, "rb"), "sha256").hexdigest()
for f, s in F.items():
    p = os.path.join(D, os.path.basename(f))
    if os.path.exists(p) and somme(p) == s: print("already there:", p); continue
    print("downloading:", f, flush=True); urllib.request.urlretrieve(U + f, p + ".tmp")
    if somme(p + ".tmp") != s: os.remove(p + ".tmp"); sys.exit(f"Unexpected checksum for {f}: file rejected")
    os.replace(p + ".tmp", p)
print("Everything checked.")
