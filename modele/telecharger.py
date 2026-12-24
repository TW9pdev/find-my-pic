"""Télécharge les fichiers d'origine de SigLIP 2 (850 Mo), à une révision fixe, et vérifie chaque somme.
Usage : python telecharger.py dossier_source"""
import hashlib, os, sys, urllib.request
U = "https://huggingface.co/onnx-community/siglip2-base-patch16-224-ONNX/resolve/dedd1e35000301332db9d8d769b3c0f9d5af72ad/"
F = {"tokenizer.json": "cb9140fae3ac5122c972d37adf83e1248471a38147ad76f8215c8872c6fd8322",
     "onnx/vision_model_q4.onnx": "03e61be280fb24114facd87a1e1e6b2b654aad49845686da2f930c72740914aa",
     "onnx/text_model_q4.onnx": "debdfb569a650dccafa48592aae3c6b7614b2db29a428569e30ee97f1d5f39ed"}
D = sys.argv[1]; os.makedirs(D, exist_ok=True)
def somme(p): return hashlib.file_digest(open(p, "rb"), "sha256").hexdigest()
for f, s in F.items():
    p = os.path.join(D, os.path.basename(f))
    if os.path.exists(p) and somme(p) == s: print("déjà là :", p); continue
    print("téléchargement :", f, flush=True); urllib.request.urlretrieve(U + f, p + ".tmp")
    if somme(p + ".tmp") != s: os.remove(p + ".tmp"); sys.exit(f"Somme inattendue pour {f} : fichier refusé")
    os.replace(p + ".tmp", p)
print("Tout est vérifié.")
