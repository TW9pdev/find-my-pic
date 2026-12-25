"""Gathers the notices of everything contained in ML Kit and ONNX Runtime into one file shown by the app.
Usage, after a build: python telephone/mentions.py        Run it again when these libraries change version.
Identical texts are written once, with the names of all the components they apply to."""
import glob, hashlib, json, os, re, urllib.request, zipfile
R = os.path.dirname(os.path.abspath(__file__)); C = os.path.join(os.environ.get("GRADLE_USER_HOME", os.path.expanduser("~/.gradle")), "caches/modules-2/files-2.1")
LIBS = """com.google.mlkit/common/18.11.0 com.google.mlkit/text-recognition/16.0.1 com.google.mlkit/text-recognition-bundled-common/17.0.0 com.google.mlkit/vision-common/17.3.0 com.google.mlkit/vision-interfaces/16.3.0
com.google.android.gms/play-services-base/18.5.0 com.google.android.gms/play-services-basement/18.4.0 com.google.android.gms/play-services-tasks/18.2.0 com.google.android.gms/play-services-mlkit-text-recognition/19.0.1
com.google.android.gms/play-services-mlkit-text-recognition-common/19.1.0 com.google.android.odml/image/1.0.0-beta1""".split()
ORT = "https://raw.githubusercontent.com/microsoft/onnxruntime/v1.32.0/ThirdPartyNotices.txt"; SOMME = "d8696258afcf9df7827a5e01d6b6d55ee9b461b4e82020f5f48242deb9cc2270"
textes = {}
for l in LIBS:
    a = glob.glob(f"{C}/{l}/*/*.aar"); assert len(a) == 1, l; z = zipfile.ZipFile(a[0]); t = z.read("third_party_licenses.txt")
    for nom, p in json.loads(z.read("third_party_licenses.json")).items():
        x = t[p["start"]:p["start"] + p["length"]].decode("utf8", "replace").replace("\r", "").strip(); textes.setdefault(re.sub(r"\s+", " ", x), (x, set()))[1].add(nom)
o = urllib.request.urlopen(ORT, timeout=60).read(); assert hashlib.sha256(o).hexdigest() == SOMME, "unexpected ONNX Runtime notices"
s = "Notices of the components contained in ML Kit and the Google Play services libraries (as supplied by Google), then in ONNX Runtime (as supplied by Microsoft).\n"
for x, noms in sorted(textes.values(), key=lambda v: sorted(v[1], key=str.lower)[0].lower()): s += "\n" + "=" * 40 + "\n" + ", ".join(sorted(noms, key=str.lower)) + "\n" + "=" * 40 + "\n" + x + "\n"
s += "\n" + "=" * 40 + "\nONNX Runtime\n" + "=" * 40 + "\n" + o.decode("utf8", "replace").replace("\r", "").strip() + "\n"
open(os.path.join(R, "app/src/main/assets/mentions.txt"), "w", encoding="utf8", newline="\n").write("\n".join(l.rstrip() for l in s.split("\n"))); print(len(textes), "texts,", len(s) // 1000, "kB")
