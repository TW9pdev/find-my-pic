"""Fabrique image4.onnx : le même modèle d'images, calculé en entiers (rapide sur les puces ARM récentes).
Usage : python rapide.py chemin/image.onnx chemin/image4.onnx
Aucun poids n'est recopié : le fichier renvoie aux octets de image.onnx, déjà sur le téléphone. Il doit donc rester à côté de lui,
et être refabriqué si image.onnx change."""
import sys, onnx
from onnx import helper as h
S, D = sys.argv[1], sys.argv[2]; brut = open(S, "rb").read(); m = onnx.load(S); n = 0
for x in m.graph.node:
    if x.op_type == "MatMulNBits": x.attribute.append(h.make_attribute("accuracy_level", 4)); n += 1
for i in m.graph.initializer:
    if len(i.raw_data) < 1024: continue
    p = brut.find(i.raw_data); assert p >= 0, i.name; t = len(i.raw_data); i.ClearField("raw_data"); i.data_location = onnx.TensorProto.EXTERNAL
    for k, v in (("location", "image.onnx"), ("offset", str(p)), ("length", str(t))): e = i.external_data.add(); e.key, e.value = k, v
open(D, "wb").write(m.SerializeToString()); print(n, "calculs,", len(m.SerializeToString()) // 1000, "ko")
