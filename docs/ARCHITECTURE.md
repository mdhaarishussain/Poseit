# How Poseit is built

Poseit shows a picture of someone in a pose, follows your body through the camera, tells you one thing at a time to
change and takes the photo when you match. Everything runs on the phone. This page says where things are and how a
camera picture becomes a photo. What it should look like is in [DESIGN.md](DESIGN.md).

## Two modules

| Module | What is in it |
|---|---|
| `pose-core` | Everything that can be thought through without a phone, in plain Kotlin: the 99 poses, matching, hints, the moving guide, when to take the photo. No Android, so its tests run in seconds. |
| `app` | The Android app: screens (Jetpack Compose, Material 3), camera (CameraX), body tracking (MediaPipe), voice, storage. |

`pose-core`, package `com.poseit.app.pose`:

- `Skeleton`, `Joint`, `PoseTemplate`: a pose is one figure per person, each with up to 21 joints, plus name, steps,
  category, tags and advice on where to put the phone.
- `library/`: the built-in poses, one file per category. They are written as joint angles in a small language
  (`dsl/PoseDsl.kt`; its header explains the angles), so every figure has human proportions.
- `detect/`: MediaPipe's 33 landmarks to our joints, and the filter that takes the tremble out of them.
- `match/`: score and hints. `scene/`: coordinates and the guide that follows the person. `coach/`: hold, countdown, photo.
- `io/`: the file format of poses people make themselves.

`app`, package `com.poseit.app`:

- `camera/` CameraX, frame conversion, level sensor. `detect/` the pose detector and the guide pictures. `voice/`
  speech, sounds, vibration.
- `data/` settings, poses, photos, sample pictures, credits. `AppContainer` in `PoseitApp.kt` hands them out; there is no
  dependency-injection library.
- `ui/` one package per screen, shared parts in `ui/components`, colours and type in `ui/theme`, the way between
  screens in `ui/nav/PoseitNavHost.kt`.

## From frame to photo

```mermaid
flowchart TD
    frame["Camera frame"] --> upright["FrameConverter<br>upright, cropped to the preview"]
    upright --> detector["PoseDetector<br>MediaPipe: where are the joints?"]
    detector --> smoother["LandmarkSmoother"]
    smoother --> fit["GuideFit, GuideFollower<br>lay the guide on the person"]
    smoother --> matcher["PoseMatcher<br>score and hints"]
    fit --> matcher
    matcher --> hint["HintStabilizer<br>one hint, on screen and spoken"]
    matcher --> coach["CaptureCoach<br>hold, countdown"]
    coach --> photo["PoseCamera.takePhoto<br>full resolution, Pictures/Poseit"]
```

- **Camera.** `PoseCamera` binds preview, photo and analysis with one view port, so all three show the same part of the
  world. Frames for analysis are about 640 x 480. If a phone can't do all three at once, it tries smaller streams, then
  a camera without tracking; whatever still fails ends in a message with "Try again", never in a black screen.
- **Body tracking.** `PoseDetector` wraps MediaPipe's Pose Landmarker: the lite model, or the full one with "Better body
  tracking". It runs on the processor, not the graphics chip, whose driver stalls without an error on many phones.
  One frame is in work at a time and the rest are skipped. If answers stop coming, the detector is started again once;
  after that the camera says that it can't follow you, and the shutter still works. How long an answer counts depends on
  how fast the phone gives them (`AnswerPace`). For one person it is allowed to find one: looking for two would take twice
  the time for every frame. Instead it looks afresh when the one it has is far away or at the edge (`WrongPersonWatch`).
- **Photos.** Once the shutter has been pressed the photo is taken and saved, whatever the user taps next: the camera is
  bound to a `CameraLifecycle` that outlives the screen by that moment. A phone lying on its side (`PhoneStance`) gets its
  photos turned, a hint to stand it up, and no automatic photo.
- **One thread.** `CameraViewModel` runs everything after the detector on one background thread. What changes with every
  frame (guide position, joints) is read only while drawing, so the screen isn't rebuilt per frame.

The release build is shrunk by R8. MediaPipe finds some of its classes by name, so `app/proguard-rules.pro` has to keep
them. Version 1.2.0 lacked the rule for Google's Flogger, and body tracking could not start in it at all.

## The guide that follows you

You shouldn't have to hit a spot on the floor. `GuideFit` works out, for every frame, how large the pose would have to
be and where, to lie on the person in view. Torso and head count most, so an arm that is still wrong doesn't pull the
guide away. `GuideFollower` moves the guide there smoothly, ignores swaying, and stands still while you hold the pose.
With several people it finds out who stands for whom. Drag or pinch the guide and it stays where you put it, until "Fit
to me".

What is drawn is an outline made from the cut-out sample picture (`GuideRenderer`), with the lines inside the figure
that make the pose, such as crossed arms (`InnerLines`). Settings can swap it for the see-through picture or turn it off.

## Score and hints

`PoseMatcher` compares the direction of each part of the body (torso, head, upper arms, forearms, thighs, shins) with
the pose. A part is right within a tolerance and wrong beyond a limit, with a smooth passage between. Parts that point
at the camera or are hidden count less, and what the finished photo wouldn't show isn't asked for. One plainly wrong arm
or leg spoils the score even if all else fits, and standing there with hanging arms is not enough for a pose that needs
more. Where you stand and how large you are doesn't matter. "Easy", "Normal" and "Strict" are three thresholds for that
score (`MatchThresholds`), chosen from pictures of 34 real people and the 99 rendered ones; the table beside them says
how many of each they accept.

`MatchHints` turns the largest difference into at most six words that can be followed at once: get into the picture first,
then the whole body, then the limb that is most wrong. It names the place a hand belongs, "Left hand to your waist"
(`HandPlace`), because "Raise your left hand" made people lift it over their head. "Left" and "right" are always the
person's own.

## Three coordinate systems

Mixing these up is the easiest way to break the camera.

- **Frame**: the pose's own picture, 0..1 across and down, 3:4 or 4:3.
- **Scene**: the visible preview, which is exactly the saved photo, 0..1 across and down, never mirrored. Tracking, matching
  and hints work here. `SceneMapping` goes from frame to scene.
- **View**: pixels on the screen. The front camera's preview is mirrored, so drawing turns x into 1 - x.

x and y have different units unless the picture is square: multiply x by the aspect ratio before measuring an angle or
a distance. MediaPipe gets frames that aren't mirrored, so its left and right are the person's.

## Pictures of the poses

Each built-in pose has two files in `app/src/main/assets`: `pose_samples/<id>.webp`, a rendered person in the pose, and
`pose_samples/cut/<id>.webp`, the same person on a transparent background, from which the outline is made. Both have
exactly the pose's frame: a joint at (x, y) of the pose is at (x, y) of the picture, so they must never be cropped.
`tools/pose-renders` makes them with Blender from the pose itself. 34 poses also have a photo of a real person, with its
credit, in `pose_photos/` ([POSE_PHOTOS.md](POSE_PHOTOS.md)).

"From a photo" (`ui/create`) finds up to four people in a photo you pick. The full Pose Landmarker model gives both the
joints and the pixels of each person, so one of them can be left out. The photo and the outline are stored in the app's
private folder with the pose. The drawn figure (`PoseFigure`) stands in only for poses drawn in the editor.

## What is stored, and what goes online

Settings, favourites and recent poses are in DataStore, your own poses in `custom_poses.json` in the app's private
folder, photos in the phone's gallery under `Pictures/Poseit`. The app has no server and its own code never goes online.
MediaPipe brings Google's `datatransport` library, which asks for the internet permission and sends usage statistics; the
manifest removes the permission and that library's services, and it then drops what MediaPipe hands it. `PrivacyTest`
and the device lab fail if a library ever brings the permission back. Android's own backup, if the user has it on,
includes poses, favourites and settings; the photos behind own poses (`refs/`) only go straight to a new phone
(`res/xml/data_extraction_rules.xml`, and `backup_rules.xml` before Android 12).

## Tests

```bash
./gradlew :pose-core:test           # the engine
./gradlew :app:testDebugUnitTest    # the app on the JVM (Robolectric), and a picture of every screen
```

- `RealPeopleTest` runs the matcher on joints that MediaPipe found in the 34 photos and the 99 rendered pictures, and
  fails if it becomes stricter with real people or more lenient with wrong poses.
- `HintFollowingTest` lets a pretend person do nothing but what the hints say; for every pose this must end in a match.
- `CameraPipelineTest` feeds detections through the whole camera logic: the guide moves, the hint leads to the pose, the
  ring fills. `CaptureCoachTest` does the same for hold, countdown and photo.
- `PhotoAssetsTest` checks that every pose has its picture and every photo its credit and licence text.
- `shots/*Shots.kt` draw every screen in the size of a Galaxy M32, light, dark, small and with large text, into
  `app/build/screenshots/`. They don't judge; somebody has to look.

## Device lab

`tools/device-lab` runs the real release build on Android emulators whose camera sees a person: a short video of
someone who stands there and then takes up "Hand on hip". `walk.py` goes through the app like a user, from the first
launch to deleting a photo, notes for each step whether it worked, and takes a picture. Other walks refuse the camera
permission, stay in the camera for three minutes on a slowed-down phone, or use a small dark screen with large text;
`phones.py` lists them all.

It runs on GitHub for branches named `claude/**`: every push compiles, tests and draws the screens; `[lab]` in the
commit message starts the emulators too. Pictures and a summary land on the branches `lab-results/shots-*` and
`lab-results/phone-*`. An emulator says nothing about speed or about a real camera, so a phone still has the last word.
