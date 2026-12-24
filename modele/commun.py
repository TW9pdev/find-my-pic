"""Sens moyen de phrases courantes, retiré de chaque recherche : sans lui, certaines images ressemblent un peu à tout et sortent partout.
Usage : python commun.py dossier_source dossier_modele sortie/commun.bin   (dossier_modele = résultat de preparer.py)"""
import json, os, sys, numpy as np, onnxruntime as ort
from tokenizers import Tokenizer
sys.path.insert(0, os.path.dirname(__file__)); src, mod, sortie = sys.argv[1:4]
import re
voc = json.load(open(f"{src}/tokenizer.json", encoding="utf8"))["model"]["vocab"]
code = open(os.path.join(os.path.dirname(__file__), "preparer.py"), encoding="utf8").read(); exec(code[code.index("def garde"):code.index("old =")])
new = {o: k for k, o in enumerate(sorted(i for s, i in voc.items() if garde(s, i)))}; T = Tokenizer.from_file(f"{src}/tokenizer.json"); X = ort.InferenceSession(f"{mod}/texte.onnx")
def sens(q): r = X.run(["pooler_output"], {"input_ids": np.array([[new[i] for i in T.encode(q.lower()).ids]], np.int64)})[0][0]; return r / np.linalg.norm(r)
m = np.mean([sens(l.strip()) for l in open(os.path.join(os.path.dirname(__file__), "phrases.txt"), encoding="utf8") if l.strip()], 0).astype("<f4"); m.tofile(sortie); print(m.shape, float(np.linalg.norm(m)))
