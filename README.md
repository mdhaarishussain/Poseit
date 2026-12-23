<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/images/banner-dark.webp">
  <img src="docs/images/banner-light.webp" width="100%" alt="Poseit. Copy a pose. Get the shot. A free Android camera that shows you 99 poses, follows you and takes the photo when you match. Beside it, pictures of people posing: one holds on to a hat, one makes a peace sign, one has their arms crossed, and one cheers, with a green outline around them and the words Hold still.">
</picture>

Poseit is a free camera for Android for everyone who doesn't know what to do with their arms. Pick a picture of someone
posing and stand in front of the camera. Poseit draws the pose around you, tells you one thing at a time to change, out
loud and in large letters, and takes the photo when you match. It works offline, without an account or ads.

[![Latest release](https://img.shields.io/github/v/release/mdhaarishussain/Poseit?style=flat-square&label=release&labelColor=5C4D42&color=DB340D)](https://github.com/mdhaarishussain/Poseit/releases/latest)
[![Build APK workflow status](https://img.shields.io/github/actions/workflow/status/mdhaarishussain/Poseit/android.yml?branch=main&style=flat-square&label=build&labelColor=5C4D42)](https://github.com/mdhaarishussain/Poseit/actions/workflows/android.yml)
[![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0%2B-DB340D?style=flat-square&labelColor=5C4D42)](#download)

> [!IMPORTANT]
> This page shows the next version, which isn't released yet. The download is still 1.2.0. It looks different, and its
> body tracking doesn't start, so it gives no hints and never takes the photo by itself. To try what you see here today,
> [build it from source](#build-from-source).

## Download

<a href="https://github.com/mdhaarishussain/Poseit/releases/latest"><img src="docs/images/qr-latest-release.png" width="144" align="right" alt="QR code that opens the latest Poseit release on GitHub"></a>

**[Download the latest APK](https://github.com/mdhaarishussain/Poseit/releases/latest)** from the newest
release, where it's listed under Assets. On a computer, scan the code with your phone to open the release
there. The current version is 1.2.0 ([release notes](docs/releases/v1.2.0.md)) and the file is
`Poseit-v1.2.0.apk`. Poseit needs Android 7.0 or newer.

To install, open the APK on your phone. The first time, Android asks you to allow your browser or file manager
to install unknown apps: allow it, then tap Install.

To update, install the new APK over the old one. Your poses, favourites and settings stay, because every
release is signed with the same key.

## How it works

<p>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/screens/poses-dark.webp">
    <img src="docs/images/screens/poses.webp" width="32%" alt="Poses, the first screen: a row of large pictures under Easy to start with, chips for all, standing and sitting poses, the first pictures of the grid, a Camera button, and tabs for Poses, Saved and Photos.">
  </picture>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/images/screens/pose-page-dark.webp">
    <img src="docs/images/screens/pose-page.webp" width="32%" alt="The page of the pose Hat in the wind: a large picture of a person walking with one hand on their hat, one sentence about the pose, and the button Try this pose.">
  </picture>
  <img src="docs/images/screens/camera-hint.webp" width="32%" alt="The camera: the sample picture small in the corner, a white outline of the pose around the person, a coral arrow from their left hand to the waist, and the hint Left hand to your waist in large letters.">
  <br>
  <img src="docs/images/screens/camera-match.webp" width="32%" alt="The camera a moment later: the person has a hand on their hip, the outline is green, the hint says Hold still, and a large 3 counts down to the photo.">
  <img src="docs/images/screens/camera-keep.webp" width="32%" alt="After the shot: the photo, the sample picture beside the words Keeping in 3, and buttons to share it, retake it or keep it.">
  <img src="docs/images/screens/from-a-photo.webp" width="32%" alt="Copy a pose from a photo: two example pictures, one with an outline around the person, a line on which photos work best, and the button Choose a photo.">
</p>

1. **Choose a pose.** 99 of them, each with a picture of a person doing it, steps, and where to put the phone.
2. **Put the phone down or hand it to someone**, and step back. The outline comes to you and takes your size, so you
   don't have to find a spot on the floor.
3. **Copy the picture.** Poseit says what to change: "Left hand to your waist", "Bend your right knee more". When you match, the
   outline turns green, it counts down and takes the photo.
4. **Keep it or retake it.** Photos go to your gallery, in Pictures/Poseit.

## What it can do

**Poses**

- 11 categories, from standing and sitting to selfies, couples and groups of up to four. Filter by people, place and mood, or
  search for words like "wall" or "beach".
- 34 poses also have a photo of a real person, always with its credit.
- Save favourites, flip a pose, change a copy of it by dragging its joints, or draw your own for up to four people.
- Make a pose from any photo on your phone; Poseit finds the people in it.

**Camera**

- Hints on screen and spoken, for the person posing or for whoever holds the phone.
- Three levels of how closely to match, and a countdown of 0 to 10 seconds. Prefer to press the shutter yourself? Turn
  the automatic photo off.
- Timer, a photoshoot that takes one photo after another, a raised hand that starts the countdown from afar, and the volume
  keys as a shutter.
- Outline, see-through picture or no guide at all; grid, level, brightness, flash; 3:4, 9:16 or 1:1.
- "Match the background" keeps a faded copy of the view, so that a second photo is framed like the first.

**The rest**

- Your photos by day, to zoom, share or delete. Light and dark, following your phone.
- Back up your own poses to a file and bring them back on another phone.

## Privacy

What the camera sees, your photos and your poses stay on your phone. There is no account and no server, and Poseit works
in flight mode. It asks for the camera when you first use it. Android 9 and older also ask before it may save photos,
and Android 12 and older before it may show photos from an earlier installation.

Two things to know:

- From version 1.3.0 the app has no internet permission, so Android refuses it every connection. MediaPipe, the Google
  library that finds your body in the picture, would add that permission to send usage statistics; Poseit takes it out
  again.
- If you let Android back up your apps to your Google account, Poseit's settings, your favourites and your own poses are
  part of that backup. The photos you made poses from are not. They only move when you copy your apps straight to a new
  phone.

## Status

The new version passes its tests. On an emulated phone with Android 14, whose camera sees a rendered person taking up a
pose, it also passes a walk through every screen: it gives hints, follows the person and takes the photo by itself. On
emulated Android 8 and 11 only the screens could be tested, because cameras and body tracking don't work properly there.
It has not been tried on a real phone yet. If you try it, please
[report what you see](https://github.com/mdhaarishussain/Poseit/issues/new/choose), with the phone model and Android
version.

### Known limitations

- Version 1.2.0 and older: body tracking doesn't start, so there are no hints and no automatic photos. The next version
  fixes this.
- The camera screen doesn't turn with the phone. Poses that are wider than tall, such as most groups, are drawn
  smaller when you hold it upright.
- When two people hug, body tracking often sees only one of them, and hints get less exact.
- A backup holds your own poses, but not the photos they were made from.
- Builds are signed with a public key, for easy updates. Install Poseit only from this repository, and use your own key
  (see [Releases](#releases)) before you distribute it to others.

## Build from source

You need JDK 17 or newer and the Android SDK. Or open the folder in a current Android Studio.

```bash
./gradlew :app:assembleDebug        # debug APK in app/build/outputs/apk/debug/
./gradlew :app:assembleRelease      # small APK, signed with the public key
./gradlew :pose-core:test           # tests of the engine
./gradlew :app:testDebugUnitTest    # tests of the app; pictures of every screen in app/build/screenshots/
```

The first build downloads the body-tracking models into `app/src/main/assets/models/`, so it needs a network connection.

[docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) explains how the app is built, [docs/DESIGN.md](docs/DESIGN.md) how it should
look and sound.

### Releases

Every push runs the [Build APK](.github/workflows/android.yml) workflow: tests, then debug and release APKs, which stay
available for 30 days with each [workflow run](https://github.com/mdhaarishussain/Poseit/actions/workflows/android.yml).

To publish a release, raise `versionName` and `versionCode` in `app/build.gradle.kts`, add the notes as
`docs/releases/v<versionName>.md` and push. The [Release](.github/workflows/release.yml) workflow builds the APK, creates
the tag and publishes the release. It does nothing if that release exists. A `v*` tag or running the workflow by hand
works too.

Builds are signed with the public sideload key in `app/signing/`, so that local builds, workflow builds and releases
install over each other. Because the key is public, anyone could sign an APK that installs as an update to Poseit. To
sign with your own, add the repository secrets `POSEIT_KEYSTORE_BASE64`, `POSEIT_KEYSTORE_PASSWORD`, `POSEIT_KEY_ALIAS`
and `POSEIT_KEY_PASSWORD`. People then have to uninstall the old app once before they can install yours.

## Credits

- **Body tracking**: [MediaPipe](https://github.com/google-ai-edge/mediapipe) and its Pose Landmarker models, by Google
  (Apache-2.0). The models are downloaded when the app is built and are part of the APK.
- **Pictures of the poses**: rendered for Poseit. The people don't exist; their bodies are built from the CC0 assets of the
  [MakeHuman](https://github.com/makehumancommunity/makehuman) project, everything else by the scripts in
  [tools/pose-renders](tools/pose-renders).
- **Photos of real people**: 27 stills from [Mixkit](https://mixkit.co) stock videos (Mixkit Stock Video Free License) and 7
  photos from [Wikimedia Commons](https://commons.wikimedia.org) (5 CC0, 2 CC BY 2.0). The app shows each one's credit
  under it and all of them in Settings, Credits and licences; they are also in
  [credits.json](app/src/main/assets/pose_photos/credits.json). [docs/POSE_PHOTOS.md](docs/POSE_PHOTOS.md) records their
  sources and terms, with two open questions about the Mixkit stills.
- **Typeface**: [Google Sans Flex](https://fonts.google.com/specimen/Google+Sans+Flex) (SIL Open Font License 1.1).
  **Icons**: [Material Symbols](https://fonts.google.com/icons) by Google (Apache-2.0).
- **Software**: AndroidX with Jetpack Compose, Material 3 and CameraX; Kotlin; Coil (all Apache-2.0).

The full licence texts are in [app/src/main/assets/licenses](app/src/main/assets/licenses) and in the app.

## Licence

No licence has been chosen yet, so the code is all rights reserved. You're welcome to read it, install the app
and report issues. The components, pictures and photos listed above keep their own licences.
