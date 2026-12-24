"""Builds image4.onnx: the same image model, computed with integers (fast on recent ARM chips).
Usage: python rapide.py path/image.onnx path/image4.onnx
No weights are copied: the file points to the bytes of image.onnx, already on the phone. It must therefore stay next to it,
and be rebuilt if image.onnx changes."""
import sys, onnx
from onnx import helper as h
S, D = sys.argv[1], sys.argv[2]; brut = open(S, "rb").read(); m = onnx.load(S); n = 0
for x in m.graph.node:
    if x.op_type == "MatMulNBits": x.attribute.append(h.make_attribute("accuracy_level", 4)); n += 1
for i in m.graph.initializer:
    if len(i.raw_data) < 1024: continue
    p = brut.find(i.raw_data); assert p >= 0, i.name; t = len(i.raw_data); i.ClearField("raw_data"); i.data_location = onnx.TensorProto.EXTERNAL
    for k, v in (("location", "image.onnx"), ("offset", str(p)), ("length", str(t))): e = i.external_data.add(); e.key, e.value = k, v
open(D, "wb").write(m.SerializeToString()); print(n, "operators,", len(m.SerializeToString()) // 1000, "kB")
