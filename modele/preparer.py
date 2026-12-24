"""Fabrique les fichiers du modèle embarqué à partir de SigLIP 2 (Google, licence Apache 2.0).
Usage : python preparer.py dossier_source dossier_sortie
Source : onnx-community/siglip2-base-patch16-224-ONNX, révision dedd1e35000301332db9d8d769b3c0f9d5af72ad
  vision_model_q4.onnx, text_model_q4.onnx, tokenizer.json
Sortie : image.onnx, texte.onnx + texte.bin (table des mots, lue directement sur le disque), mots.bin (découpage du texte)
Seuls les mots en écriture latine, les symboles et les emoji sont gardés."""
import json, re, shutil, struct, sys
import numpy as np, onnx
from onnx import helper as h, numpy_helper as n, TensorProto as T
S, D = sys.argv[1], sys.argv[2]; __import__("os").makedirs(D, exist_ok=True)
t = json.load(open(f"{S}/tokenizer.json", encoding="utf8")); voc = t["model"]["vocab"]
def garde(s, i):
    if i < 4 or re.fullmatch("<0x[0-9A-F]{2}>", s): return True
    if s.startswith("<") and s.endswith(">") and len(s) > 3 or "\n" in s or "\t" in s: return False
    return all(c == "▁" or (o := ord(c)) < 0x250 or 0x300 <= o < 0x370 or 0x1E00 <= o < 0x1F00 or 0x2000 <= o < 0x2C00 or 0x1F000 <= o < 0x1FB00 or o == 0xFE0F for c in s)
old = sorted(i for s, i in voc.items() if garde(s, i)); new = {o: k for k, o in enumerate(old)}
M = []
for rang, (a, b) in enumerate(t["model"]["merges"]):
    x, y, z = (new.get(voc.get(v)) for v in (a, b, a + b))
    if None not in (x, y, z): M.append((x << 20 | y, rang, z))
M.sort(); U = sorted((ord(s), new[i]) for s, i in voc.items() if len(s) == 1 and i in new); O = [new.get(voc.get(f"<0x{b:02X}>"), 3) for b in range(256)]
with open(f"{D}/mots.bin", "wb") as f:   # petit-boutiste : tailles, octets, caractères seuls, puis fusions triées
    f.write(struct.pack("<II", len(U), len(M)) + np.array(O, "<i4").tobytes() + np.array([u[0] for u in U], "<i4").tobytes() + np.array([u[1] for u in U], "<i4").tobytes())
    f.write(np.array([m[0] for m in M], "<i8").tobytes() + np.array([m[1] for m in M], "<i4").tobytes() + np.array([m[2] for m in M], "<i4").tobytes())
m = onnx.load(f"{S}/text_model_q4.onnx"); g = m.graph
E = next(i for i in g.initializer if list(i.dims) == [256000, 768]); G = next(x for x in g.node if E.name in x.input)
A = n.to_array(E).astype(np.float32)[old]; s = np.abs(A).max(1, keepdims=True) / 127; s[s == 0] = 1
Q = np.clip(np.rint(A / s), -127, 127).astype(np.int8); g.initializer.remove(E)
e = T(name="mots_i8", data_type=T.INT8, dims=Q.shape, data_location=T.EXTERNAL)
for k, v in (("location", "texte.bin"), ("offset", "0"), ("length", str(Q.size))): x = e.external_data.add(); x.key, x.value = k, v
Q.tofile(f"{D}/texte.bin"); g.initializer.extend([e, n.from_array(s.astype(np.float32), "mots_e")])
k = list(g.node).index(G); ids, out = G.input[1], G.output[0]; g.node.remove(G)
for j, x in enumerate([h.make_node("Gather", ["mots_i8", ids], ["m_i8"], axis=0), h.make_node("Cast", ["m_i8"], ["m_f"], to=T.FLOAT), h.make_node("Gather", ["mots_e", ids], ["m_e"], axis=0), h.make_node("Mul", ["m_f", "m_e"], [out])]): g.node.insert(k + j, x)
open(f"{D}/texte.onnx", "wb").write(m.SerializeToString()); shutil.copy(f"{S}/vision_model_q4.onnx", f"{D}/image.onnx")
print(len(old), "mots,", len(M), "fusions")
