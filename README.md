<p align="center"><img src="images/logo.svg" width="112" alt="Find My Pic logo: a magnifying glass over the only orange face in a grey crowd"></p>
<h1 align="center">Find My Pic</h1>
<p align="center">Find a picture in your Android gallery by describing it. No Internet needed.</p>

<p align="center"><img src="images/recherche.webp" width="270" alt="Search for “maison en feu” (house on fire): the right picture comes first"> <img src="images/image.webp" width="270" alt="The opened picture, with what counted to find it"></p>

> **The app's interface is in French for now**, and it was tuned and tested with French descriptions.

## What it can do

- **Scene**: “chien dans une pièce en feu” (dog in a burning room), “homme qui montre un papillon” (man pointing at a butterfly).
- **Text on the picture**, even with reading errors or missing accents. Put it in quotes to make it mandatory.
- **Colours**: “voiture rouge” (red car), “fond jaune” (yellow background).
- **Why a picture shows up**: every result says what counted.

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
- With 40 French descriptions and 100 well-known memes, the right picture came first 39 times. This is a small in-house test, not a guarantee, and it has not been repeated yet with ordinary photos.
- The app has mostly been tried on an emulator. The settings page shows the timings measured on your phone.

## Build

You need the Android SDK 37.2, a JDK 21 and Python 3.13.

1. Build the model: see [modele/README.md](modele/README.md).
2. In `telephone/`, run `./gradlew assembleGithubRelease`.

The APK is in `telephone/app/build/outputs/apk/github/release/`. To sign it, create `telephone/signature.properties` with `fichier` (keystore file), `alias` and `motDePasse` (password). These files are ignored by git: never share them.

Core tests (tokenizer, search, colours) are in `telephone/essais/EssaiCoeur.java`. File and variable names in the code are in French; comments are in English.

## How it works

[SigLIP 2](https://huggingface.co/google/siglip2-base-patch16-224) turns a picture or a sentence into 768 numbers that can be compared. [ONNX Runtime](https://onnxruntime.ai) runs it on the phone, and ML Kit reads the text. Each search then scans the whole gallery in memory.

## Licence

Copyright 2026 TW9pdev. The code is under the [Apache 2.0 licence](LICENSE). **ML Kit, which reads the text, is a proprietary Google component**, so the complete app is not entirely open source. Details in [NOTICE](NOTICE).
