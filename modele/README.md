# Building the model

The model (280 MB) is not in the repository: GitHub rejects files over 100 MB. It can be rebuilt byte for byte with Python 3.13:

```
pip install -r modele/requirements.txt
python modele/telecharger.py source
python modele/preparer.py source telephone/app/modele
cd telephone/app/modele && sha256sum -c ../../../modele/sommes.txt
```

`commun.bin` and `image4.onnx` are already in `telephone/app/src/main/assets/`. To rebuild them:

```
python modele/commun.py source telephone/app/modele telephone/app/src/main/assets/commun.bin
python modele/rapide.py telephone/app/modele/image.onnx telephone/app/src/main/assets/image4.onnx
```

`requirements.txt` holds the checksum of every package, so pip refuses a modified one. It is generated from `requirements.in`; the command is at the top of the file.

`phrases.txt` holds the common French sentences used by `commun.py`.
