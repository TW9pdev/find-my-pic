<p align="center"><img src="images/logo.svg" width="112" alt="Find My Pic logo: a magnifying glass over the only orange face in a grey crowd"></p>
<h1 align="center">Find My Pic</h1>
<p align="center">Find a picture in your Android gallery by describing it. No Internet needed.</p>

<p align="center"><img src="images/scene.webp" width="205" alt="Searching “dog running on the beach”: the right photo comes first"> <img src="images/text.webp" width="205" alt="Searching “open” in the Text filter: four open signs"> <img src="images/colour.webp" width="205" alt="Searching “green coffee cup”: the green cup comes first, for its scene and its colour"> <img src="images/why.webp" width="205" alt="The opened photo, with what counted: scene, text and colour"></p>

## What it can do

- **Scene**: “dog running on the beach”, “suitcase in an empty station”.
- **Text on the picture**, even with reading errors or missing accents. Put it in quotes to make it mandatory.
- **Colours**: “red car”, “green coffee cup”.
- **Why a picture shows up**: every result says what counted.
- **English and French**: the app follows your phone, and you can switch in the settings.

On first launch, the app goes through your whole gallery. Search by scene and colour is ready first; text is read afterwards, while you search. New pictures are added on their own.

## Your pictures stay with you

- The app **does not have the Internet permission**: Android blocks every connection. You can check this in the app's info page.
- No account, no ads, no statistics. The ones built into two libraries (ML Kit and ONNX Runtime) are removed as well.
- In its private storage, the app keeps a series of numbers that sums up each picture, its colours and the text read on it. The app does not encrypt this data, and it is not backed up anywhere. It goes away when you uninstall the app.

| Permission | Why |
|---|---|
| Photos and images | Read the gallery. The app never changes or deletes anything. |
| Notifications | Show the progress of the analysis. |
| Foreground service, prevent sleep | Finish the analysis while the screen is off. |

## Install

Download the APK from the [latest release](https://github.com/TW9pdev/find-my-pic/releases/latest), open it on your phone and allow the installation if Android asks.

The app was called Find Meme until version 1.0. Android sees version 1.1 as a different app: install it, then uninstall Find Meme.

You need **Android 10 or later**, a **64-bit (arm64)** phone and about 1 GB of free space during installation. The APK is about 330 MB because it contains the model.

## Limits

- The app recognises scenes, not people: it cannot find someone by name.
- Only text in the Latin alphabet is read.
- Two small in-house tests, not a guarantee: with 66 ordinary photos and 24 descriptions, the right one came first 23 times in English and 23 in French; with 100 well-known memes and 40 French descriptions, 39 times.
- Pictures over 250 million pixels (100 million for PNG, GIF and WebP) are skipped, and so is a picture that makes the app crash twice.
- The app has mostly been tried on an emulator. The settings page shows the timings measured on your phone.

## Build

You need the Android SDK 37.2, a JDK 21 and Python 3.13.

1. Build the model: see [modele/README.md](modele/README.md).
2. In `telephone/`, run `./gradlew assembleGithubRelease`.

The APK is in `telephone/app/build/outputs/apk/github/release/`. To sign it, create `telephone/signature.properties` with `fichier` (keystore file), `alias` and `motDePasse` (password). These files are ignored by git: never share them.

Core tests (tokenizer, search, colours) are in `telephone/essais/EssaiCoeur.java`. File and variable names in the code are in French; comments are in English.

Gradle checks every library against `telephone/gradle/verification-metadata.xml`. After changing a version, add the new checksums with `./gradlew --write-verification-metadata sha256 assembleGithubRelease`, and run `python telephone/mentions.py` if ML Kit or ONNX Runtime changed.

## Security

To report a problem privately, see [SECURITY.md](SECURITY.md).

## How it works

[SigLIP 2](https://huggingface.co/google/siglip2-base-patch16-224) turns a picture or a sentence into 768 numbers that can be compared. [ONNX Runtime](https://onnxruntime.ai) runs it on the phone, and ML Kit reads the text. Each search then scans the whole gallery in memory.

## Licence

Copyright 2026 TW9pdev. The code is under the [Apache 2.0 licence](LICENSE). **ML Kit, which reads the text, is a proprietary Google component**, so the complete app is not entirely open source. Details in [NOTICE](NOTICE). The photos in the screenshots are CC0: see the [credits](images/CREDITS.md).
