<p align="center"><img src="images/logo.svg" width="112" alt="Logo de Find Meme : une loupe sur la seule tête orange d'une foule grise"></p>
<h1 align="center">Find Meme</h1>
<p align="center">Retrouve une image de ta galerie en la décrivant. Sans Internet.</p>

<p align="center"><img src="images/recherche.webp" width="270" alt="Recherche « maison en feu » : la bonne image sort en premier"> <img src="images/image.webp" width="270" alt="L'image ouverte, avec ce qui a compté pour la trouver"></p>

*Find Meme is an offline Android app that finds a picture in your gallery from a description: what it shows, the text written on it, its colours. The interface is in French.*

## Ce que l'app sait faire

- **La scène** : « chien dans une pièce en feu », « homme qui montre un papillon ».
- **Le texte écrit sur l'image**, même avec des fautes de lecture ou sans accents. Entre guillemets, le texte devient obligatoire.
- **Les couleurs** : « voiture rouge », « fond jaune ».
- **Pourquoi une image sort** : chaque résultat dit ce qui a compté.

Au premier lancement, l'app regarde toute ta galerie. La recherche par scène et par couleur est prête en premier ; les textes sont lus ensuite, pendant que tu cherches. Les nouvelles images sont ajoutées toutes seules.

## Tes images restent chez toi

- L'app **n'a pas la permission Internet** : Android bloque toute connexion. Tu peux le vérifier dans les informations de l'application.
- Pas de compte, pas de publicité, pas de statistiques. Celles que deux bibliothèques contiennent (ML Kit et ONNX Runtime) sont retirées en plus.
- L'app garde dans son espace privé une suite de nombres qui résume chaque image, ses couleurs et le texte lu dessus. Ce contenu n'est pas chiffré par l'app et n'est pas sauvegardé ailleurs. Il disparaît quand tu la désinstalles.

| Permission | Pourquoi |
|---|---|
| Photos et images | Lire la galerie. L'app ne modifie et ne supprime rien. |
| Notifications | Montrer l'avancement de l'analyse. |
| Service au premier plan, empêcher la veille | Finir l'analyse quand l'écran est éteint. |

## Installer

Télécharge l'APK dans les [versions publiées](https://github.com/TW9pdev/find-meme/releases/latest), ouvre-le sur ton téléphone et autorise l'installation si Android le demande.

Il faut **Android 10 ou plus récent**, un téléphone **64 bits (arm64)** et environ 1 Go libre pendant l'installation. L'APK pèse environ 330 Mo, car il contient le modèle.

## Limites

- L'app reconnaît des scènes, pas des gens : elle ne retrouve pas une personne par son nom.
- Seuls les textes en alphabet latin sont lus.
- Sur 40 descriptions en français et 100 mèmes connus, la bonne image sort première 39 fois. C'est un petit essai maison, pas une garantie.
- L'app a surtout été essayée sur émulateur. Les réglages affichent les temps mesurés sur ton téléphone.

## Compiler

Il faut le SDK Android 37.2, un JDK 21 et Python 3.13.

1. Fabrique le modèle : [modele/fabriquer.md](modele/fabriquer.md).
2. Dans `telephone/`, lance `./gradlew assembleGithubRelease`.

L'APK est dans `telephone/app/build/outputs/apk/github/release/`. Pour le signer, crée `telephone/signature.properties` avec `fichier`, `alias` et `motDePasse`. Ces fichiers sont ignorés par git : ne les partage jamais.

Les essais du cœur (découpage du texte, recherche, couleurs) sont dans `telephone/essais/EssaiCoeur.java`.

## Comment ça marche

[SigLIP 2](https://huggingface.co/google/siglip2-base-patch16-224) transforme une image ou une phrase en 768 nombres comparables entre eux. [ONNX Runtime](https://onnxruntime.ai) le fait tourner sur le téléphone, et ML Kit lit le texte. La recherche parcourt ensuite toute la galerie en mémoire.

## Licence

Copyright 2026 TW9pdev. Le code est sous [licence Apache 2.0](LICENSE). **ML Kit, qui lit le texte, est un composant propriétaire de Google** : l'app complète n'est donc pas entièrement libre. Détails dans [NOTICE](NOTICE).
