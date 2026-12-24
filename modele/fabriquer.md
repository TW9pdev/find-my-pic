# Fabriquer le modèle

Le modèle (280 Mo) n'est pas dans le dépôt : GitHub refuse les fichiers de plus de 100 Mo. Il se refabrique à l'identique, avec Python 3.13 :

```
pip install -r modele/requirements.txt
python modele/telecharger.py source
python modele/preparer.py source telephone/app/modele
cd telephone/app/modele && sha256sum -c ../../../modele/sommes.txt
```

`commun.bin` et `image4.onnx` sont déjà dans `telephone/app/src/main/assets/`. Pour les refaire :

```
python modele/commun.py source telephone/app/modele telephone/app/src/main/assets/commun.bin
python modele/rapide.py telephone/app/modele/image.onnx telephone/app/src/main/assets/image4.onnx
```
