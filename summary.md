## denied: 13 of 13 steps passed, 0 failed

API 34, 720x1600, 64 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | Search opens | pass |  | 03-search-opens.jpg |
| 4 | Search finds the pose | pass |  | 04-search-finds-the-pose.jpg |
| 5 | Pose page | pass |  | 05-pose-page.jpg |
| 6 | Try this pose | pass |  | 06-try-this-pose.jpg |
| 7 | Refuse the camera | pass |  | 07-refuse-the-camera.jpg |
| 8 | Refuse it again | pass |  | 08-refuse-it-again.jpg |
| 9 | For good: the way to the phone's settings | pass | com.android.settings/.homepage.DeepLinkHomepageActivity | 09-for-good-the-way-to-the-phone-s-settings.jpg |
| 10 | Allowed there, back in the app | pass |  | 10-allowed-there-back-in-the-app.jpg |
| 11 | The camera shows a picture | pass | brightness 175, change 3.47 | 11-the-camera-shows-a-picture.jpg |
| 12 | It takes the photo by itself | pass | photo after 8 s; said: Hand on hip; Left hand to your waist; Hold still | 12-it-takes-the-photo-by-itself.jpg |
| 13 | Taken away while in the background | pass |  | 13-taken-away-while-in-the-background.jpg |

Controls that are hard to hit or have no words:

- no words: control at (190, 1063) (first in 04-search-finds-the-pose)
- no words: control at (530, 1063) (first in 04-search-finds-the-pose)
## long: 12 of 12 steps passed, 0 failed

API 34, 720x1600, 302 s

In the camera (frame times in ms):

| Time | Memory MB | Java | Native | Graphics | CPU % | Frames | Slow % | 50th | 90th | 95th | 99th |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 21 s | 151 | 7 | 110 | 0 | 41 | 124 | 99.19 | 150 | 350 | 450 | 750 |
| 41 s | 154 | 8 | 112 | 0 | 54 | 149 | 100.00 | 150 | 300 | 300 | 350 |
| 62 s | 158 | 11 | 113 | 0 | 41 | 145 | 100.00 | 150 | 200 | 250 | 350 |
| 83 s | 161 | 11 | 115 | 0 | 42 | 156 | 100.00 | 150 | 300 | 300 | 450 |
| 103 s | 147 | 6 | 107 | 0 | 60 | 146 | 100.00 | 150 | 250 | 300 | 350 |
| 123 s | 153 | 10 | 109 | 0 | 65 | 160 | 99.38 | 150 | 250 | 250 | 350 |
| 143 s | 151 | 9 | 109 | 0 | 72 | 159 | 99.37 | 150 | 250 | 250 | 300 |
| 164 s | 149 | 7 | 108 | 0 | 61 | 173 | 99.42 | 125 | 200 | 200 | 250 |
| 184 s | 148 | 5 | 109 | 0 | 78 | 165 | 100.00 | 150 | 250 | 300 | 400 |

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | Search opens | pass |  | 03-search-opens.jpg |
| 4 | Search finds the pose | pass |  | 04-search-finds-the-pose.jpg |
| 5 | Pose page | pass |  | 05-pose-page.jpg |
| 6 | To the camera | pass |  | 06-to-the-camera.jpg |
| 7 | The camera shows a picture | pass | brightness 161, change 44.59, but only after 8 s | 07-the-camera-shows-a-picture.jpg |
| 8 | Memory stays level | pass | 151 MB at first, 148 MB at the end | 08-memory-stays-level.jpg |
| 9 | Still live after three minutes | pass | brightness 168, change 7.3 | 09-still-live-after-three-minutes.jpg |
| 10 | Photos were taken | pass | photos on the phone: 6 | 10-photos-were-taken.jpg |
| 11 | Out and in ten times | pass | 152 MB before, 148 MB after | 11-out-and-in-ten-times.jpg |
| 12 | Still live | pass | brightness 175, change 2.93, but only after 4 s | 12-still-live.jpg |

Controls that are hard to hit or have no words:

- no words: control at (190, 1063) (first in 04-search-finds-the-pose)
- no words: control at (530, 1063) (first in 04-search-finds-the-pose)
- no words: control at (360, 1455) (first in 07-the-camera-shows-a-picture)
- no words: control at (584, 1455) (first in 07-the-camera-shows-a-picture)
## main-api26: 79 of 84 steps passed, 2 failed

API 26, 720x1600, 540 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | It has no way to go online | pass | asks for CAMERA, READ_EXTERNAL_STORAGE, VIBRATE, WRITE_EXTERNAL_STORAGE | 03-it-has-no-way-to-go-online.jpg |
| 4 | Scroll the poses | pass |  | 04-scroll-the-poses.jpg |
| 5 | Back to the top | pass |  | 05-back-to-the-top.jpg |
| 6 | A category | pass |  | 06-a-category.jpg |
| 7 | All poses again | pass |  | 07-all-poses-again.jpg |
| 8 | Filters | pass |  | 08-filters.jpg |
| 9 | Filter by people | pass |  | 09-filter-by-people.jpg |
| 10 | Filters closed | pass |  | 10-filters-closed.jpg |
| 11 | Filters cleared | pass |  | 11-filters-cleared.jpg |
| 12 | Search inside a category still finds everything | pass |  | 12-search-inside-a-category-still-finds-everything.jpg |
| 13 | Search closed | pass |  | 13-search-closed.jpg |
| 14 | Search opens | pass |  | 14-search-opens.jpg |
| 15 | Search finds the pose | pass |  | 15-search-finds-the-pose.jpg |
| 16 | Pose page | pass |  | 16-pose-page.jpg |
| 17 | Save it as a favourite | pass |  | 17-save-it-as-a-favourite.jpg |
| 18 | How to do it | pass |  | 18-how-to-do-it.jpg |
| 19 | More like this | pass |  | 19-more-like-this.jpg |
| 20 | Flip | pass |  | 20-flip.jpg |
| 21 | Flip back | pass |  | 21-flip-back.jpg |
| 22 | Try this pose asks for the camera | pass | photos on the phone: 0 | 22-try-this-pose-asks-for-the-camera.jpg |
| 23 | Allow the camera | pass |  | 23-allow-the-camera.jpg |
| 24 | The camera shows a picture | pass | brightness 171, change 2.83 | 24-the-camera-shows-a-picture.jpg |
| 25 | It takes the photo by itself | skipped | the x86_64 body tracking doesn't run on this Android | 25-it-takes-the-photo-by-itself.jpg |
| 26 | After the shot | skipped | "Keep/Retake" did not appear; on the screen: Home / Back / Overview / Close camera / Timer off / More / Camera picture with the outline of the pose. Drag, pinch or twist to move the outline, tap to focus.  | 26-after-the-shot.jpg |
| 27 | Keep | pass |  | 27-keep.jpg |
| 28 | The photo is on the phone | skipped | the x86_64 body tracking doesn't run on this Android | 28-the-photo-is-on-the-phone.jpg |
| 29 | The sample picture opens large | pass |  | 29-the-sample-picture-opens-large.jpg |
| 30 | and closes again | pass |  | 30-and-closes-again.jpg |
| 30 | The app is still running | **FAIL** | it had stopped; started again |  |
| 31 | Back closes it too | pass |  | 31-back-closes-it-too.jpg |
| 32 | More | pass |  | 32-more.jpg |
| 33 | Take photos by hand | pass |  | 33-take-photos-by-hand.jpg |
| 34 | More closed | pass |  | 34-more-closed.jpg |
| 35 | Retake deletes the photo | pass | photos on the phone: 0 | 35-retake-deletes-the-photo.jpg |
| 36 | Shutter, and home at once | pass | Starting: Intent { cmp=com.poseit.app/.MainActivity } Warning: Activity not started, its current task has been brought to the front Status: ok Activity: com.poseit.app/.MainActivity ThisTime: 168 TotalTime: 168 WaitTime: 176 Complete | 36-shutter-and-home-at-once.jpg |
| 37 | Shutter | pass | photos on the phone: 2 | 37-shutter.jpg |
| 38 | Keep the second one | pass |  | 38-keep-the-second-one.jpg |
| 39 | Another pose from the strip | pass |  | 39-another-pose-from-the-strip.jpg |
| 40 | Strip closed | pass |  | 40-strip-closed.jpg |
| 41 | Front camera | pass | brightness 89, change 4.56 | 41-front-camera.jpg |
| 42 | Rear camera again | pass | brightness 171, change 7.29 | 42-rear-camera-again.jpg |
| 43 | Home and back | pass | brightness 171, change 4.09 | 43-home-and-back.jpg |
| 44 | Leave the camera | pass |  | 44-leave-the-camera.jpg |
| 45 | Photos tab | pass |  | 45-photos-tab.jpg |
| 46 | Back ends selecting | pass |  | 46-back-ends-selecting.jpg |
| 47 | Photo viewer | pass |  | 47-photo-viewer.jpg |
| 48 | Share | pass | android/com.android.internal.app.ChooserActivity | 48-share.jpg |
| 49 | Share closed | pass |  | 49-share-closed.jpg |
| 50 | Delete a photo | pass | photos on the phone: 2 | 50-delete-a-photo.jpg |
| 51 | Deleted | pass | photos on the phone: 1 | 51-deleted.jpg |
| 52 | Back to the tabs | pass |  | 52-back-to-the-tabs.jpg |
| 53 | Back ends a search | pass |  | 53-back-ends-a-search.jpg |
| 54 | My poses | pass |  | 54-my-poses.jpg |
| 55 | A pose page for editing | pass |  | 55-a-pose-page-for-editing.jpg |
| 56 | Search opens | pass |  | 56-search-opens.jpg |
| 57 | Search finds the pose | pass |  | 57-search-finds-the-pose.jpg |
| 58 | Pose page | pass |  | 58-pose-page.jpg |
| 59 | Editor | pass |  | 59-editor.jpg |
| 60 | Move an arm | pass |  | 60-move-an-arm.jpg |
| 61 | Back asks before the work is lost | pass |  | 61-back-asks-before-the-work-is-lost.jpg |
| 62 | Stay | pass |  | 62-stay.jpg |
| 63 | Save sheet | pass |  | 63-save-sheet.jpg |
| 64 | Saved as my pose | pass |  | 64-saved-as-my-pose.jpg |
| 65 | It is under My poses | pass |  | 65-it-is-under-my-poses.jpg |
| 66 | Create from a photo | **FAIL** | "Save pose/Nobody found/Too little/Can't look/doesn't open/isn't supported/No one found/Couldn't trace" did not appear; on the screen: Home / Back / Overview / Show roots / Recent / List view / More options / Modified / Descending / No items / Android System notification: USB debugging connecte | 66-create-from-a-photo.jpg |
| 67 | Back again | pass |  | 67-back-again.jpg |
| 68 | Settings | pass |  | 68-settings.jpg |
| 69 | Strict, and back to normal | pass |  | 69-strict-and-back-to-normal.jpg |
| 70 | Further down | pass |  | 70-further-down.jpg |
| 71 | Back up my poses | pass | com.android.documentsui/.picker.PickActivity | 71-back-up-my-poses.jpg |
| 72 | The back-up is saved | pass |  | 72-the-back-up-is-saved.jpg |
| 73 | Credits | pass |  | 73-credits.jpg |
| 74 | A photo's credit | pass |  | 74-a-photo-s-credit.jpg |
| 75 | Its licence | pass |  | 75-its-licence.jpg |
| 76 | Back leads to the credit, then to the list | pass |  | 76-back-leads-to-the-credit-then-to-the-list.jpg |
| 77 | Out of settings | pass |  | 77-out-of-settings.jpg |
| 78 | The app survives being closed | pass | TotalTime: 633 | 78-the-app-survives-being-closed.jpg |
| 79 | Search opens | pass |  | 79-search-opens.jpg |
| 80 | Search finds the pose | pass |  | 80-search-finds-the-pose.jpg |
| 81 | Pose page | pass |  | 81-pose-page.jpg |
| 82 | Killed in the background on a pose page | pass | process 10268 became 10268 | 82-killed-in-the-background-on-a-pose-page.jpg |
| 83 | Frames while scrolling the poses | pass | frames: frames 390, janky 100.00, p50 46, p90 65, p95 73, p99 81 | 83-frames-while-scrolling-the-poses.jpg |

Controls that are hard to hit or have no words:

- no words: control at (190, 1063) (first in 12-search-inside-a-category-still-finds-everything)
- no words: control at (530, 1063) (first in 12-search-inside-a-category-still-finds-everything)
- no words: control at (190, 951) (first in 14-search-opens)
- no words: control at (530, 951) (first in 14-search-opens)
- small: unnamed 328x2dp (first in 72-the-back-up-is-saved)
- no words: control at (360, 1357) (first in 72-the-back-up-is-saved)
- no words: control at (190, 999) (first in 79-search-opens)
- no words: control at (530, 999) (first in 79-search-opens)
- no words: control at (190, 1111) (first in 80-search-finds-the-pose)
- no words: control at (530, 1111) (first in 80-search-finds-the-pose)

Errors in the log:

```
06:09:38.269 E CameraViewModel: Pose detector (accurate=false, people=1) could not be created, attempt 1   (x8)
06:09:38.269 E CameraViewModel: java.lang.IllegalStateException: Pose detection isn't supported on this device   (x8)
06:09:38.269 E CameraViewModel: 	at lz2.<init>(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:117)   (x20)
06:09:38.269 E CameraViewModel: 	at p20.j(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:114)   (x12)
06:09:38.269 E CameraViewModel: 	at h20.q(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:136)   (x8)
06:09:38.269 E CameraViewModel: 	at cm.f(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:8)   (x8)
06:09:38.269 E CameraViewModel: 	at xo0.run(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:104)   (x8)
06:09:38.269 E CameraViewModel: 	at dg0.run(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:114)   (x8)
06:09:38.269 E CameraViewModel: Caused by: java.lang.UnsatisfiedLinkError: dlopen failed: cannot locate symbol "aligned_alloc" referenced by "/data/app/com.poseit.app-to5TTB3ha567u_851Ii9zQ==/base.apk!/lib/x86_64/libmediapipe_tasks_vision_jni.so"...   (x8)
06:09:38.269 E CameraViewModel: 	at java.lang.Runtime.loadLibrary0(Runtime.java:1016)   (x8)
06:09:38.269 E CameraViewModel: 	at java.lang.System.loadLibrary(System.java:1657)   (x8)
06:09:38.269 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.<clinit>(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:24)   (x8)
06:09:38.269 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:1)   (x12)
06:09:38.269 E CameraViewModel: 	at lz2.b(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:92)   (x12)
06:09:38.269 E CameraViewModel: 	... 5 more   (x15)
06:09:38.873 E CameraViewModel: 	at j10.q(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:13)   (x4)
06:09:38.873 E CameraViewModel: Caused by: java.lang.NoClassDefFoundError: com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker   (x7)
06:09:38.988 E EGL_emulation: eglQueryContext 32c0  EGL_BAD_ATTRIBUTE   (x10)
06:09:38.988 E EGL_emulation: tid 6116: eglQueryContext(1873): error 0x3004 (EGL_BAD_ATTRIBUTE)   (x10)
06:12:33.425 E BufferQueueProducer: [SurfaceTexture-1-4788-1] queueBuffer: BufferQueue has been abandoned   (x2)
06:13:16.829 E BufferQueueProducer: [SurfaceTexture-1-4788-9] dequeueBuffer: BufferQueue has been abandoned   (x2)
06:13:24.364 E BufferItemConsumer: [ImageReader-640x480f23m4-4788-10] Failed to release buffer: Unknown error -1 (1)   (x2)
```
## main-api30: 65 of 83 steps passed, 5 failed

API 30, 720x1600, 610 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | It has no way to go online | pass | asks for CAMERA, READ_EXTERNAL_STORAGE, VIBRATE | 03-it-has-no-way-to-go-online.jpg |
| 4 | Scroll the poses | pass |  | 04-scroll-the-poses.jpg |
| 5 | Back to the top | pass |  | 05-back-to-the-top.jpg |
| 6 | A category | pass |  | 06-a-category.jpg |
| 7 | All poses again | pass |  | 07-all-poses-again.jpg |
| 8 | Filters | pass |  | 08-filters.jpg |
| 9 | Filter by people | pass |  | 09-filter-by-people.jpg |
| 10 | Filters closed | pass |  | 10-filters-closed.jpg |
| 11 | Filters cleared | pass |  | 11-filters-cleared.jpg |
| 12 | Search inside a category still finds everything | pass |  | 12-search-inside-a-category-still-finds-everything.jpg |
| 13 | Search closed | pass |  | 13-search-closed.jpg |
| 14 | Search opens | pass |  | 14-search-opens.jpg |
| 15 | Search finds the pose | pass |  | 15-search-finds-the-pose.jpg |
| 16 | Pose page | pass |  | 16-pose-page.jpg |
| 17 | Save it as a favourite | pass |  | 17-save-it-as-a-favourite.jpg |
| 18 | How to do it | pass |  | 18-how-to-do-it.jpg |
| 19 | More like this | pass |  | 19-more-like-this.jpg |
| 20 | Flip | pass |  | 20-flip.jpg |
| 21 | Flip back | pass |  | 21-flip-back.jpg |
| 22 | Try this pose asks for the camera | pass | photos on the phone: 0 | 22-try-this-pose-asks-for-the-camera.jpg |
| 23 | Allow the camera | pass |  | 23-allow-the-camera.jpg |
| 24 | The camera shows a picture | pass | brightness 174, change 3.01, but only after 5 s | 24-the-camera-shows-a-picture.jpg |
| 25 | It takes the photo by itself | skipped | the emulated camera of this Android drops the first photo after every start | 25-it-takes-the-photo-by-itself.jpg |
| 26 | After the shot | skipped | "Keep/Retake" did not appear; on the screen: Close camera / Hand on hip / Choose another pose / Timer off / More / Camera picture with the outline of the pose. Drag, pinch or twist to move the outline, tap | 26-after-the-shot.jpg |
| 27 | Keep | pass |  | 27-keep.jpg |
| 28 | The photo is on the phone | skipped | the emulated camera of this Android drops the first photo after every start | 28-the-photo-is-on-the-phone.jpg |
| 29 | The sample picture opens large | pass |  | 29-the-sample-picture-opens-large.jpg |
| 30 | and closes again | pass |  | 30-and-closes-again.jpg |
| 31 | Back closes it too | pass |  | 31-back-closes-it-too.jpg |
| 32 | More | pass |  | 32-more.jpg |
| 33 | Take photos by hand | pass |  | 33-take-photos-by-hand.jpg |
| 34 | More closed | pass |  | 34-more-closed.jpg |
| 35 | Retake deletes the photo | skipped | the emulated camera of this Android drops the first photo after every start | 35-retake-deletes-the-photo.jpg |
| 36 | Shutter, and home at once | skipped | the emulated camera of this Android drops the first photo after every start | 36-shutter-and-home-at-once.jpg |
| 37 | Shutter | skipped | the emulated camera of this Android drops the first photo after every start | 37-shutter.jpg |
| 38 | Keep the second one | **FAIL** | "=Take a photo/=Start the timer/=Stop the timer/=Taking the photo/=Take photo/=Start timer/=Stop timer" did not appear; on the screen: Apps list / Wednesday, Dec 23 / Messages / Chrome / Search / Voice search / 6:14 / 6:14 AM / Android System notification: Serial console enabled / Wifi signal f | 38-keep-the-second-one.jpg |
| 39 | Another pose from the strip | **FAIL** | "Choose another pose" is not on the screen | 39-another-pose-from-the-strip.jpg |
| 40 | Strip closed | **FAIL** | "=Take a photo/=Start the timer/=Stop the timer/=Taking the photo/=Take photo/=Start timer/=Stop timer" did not appear; on the screen: Apps list / Wednesday, Dec 23 / Messages / Chrome / Search / Voice search / 6:14 / 6:14 AM / Android System notification: Serial console enabled / Wifi signal f | 40-strip-closed.jpg |
| 41 | Front camera | **FAIL** | "Switch camera" is not on the screen | 41-front-camera.jpg |
| 42 | Rear camera again | **FAIL** | "Switch camera" is not on the screen | 42-rear-camera-again.jpg |
| 43 | Home and back | pass | brightness 176, change 12.62 | 43-home-and-back.jpg |
| 44 | Leave the camera | pass |  | 44-leave-the-camera.jpg |
| 45 | Photos tab | pass |  | 45-photos-tab.jpg |
| 46 | Back ends selecting | skipped | the emulated camera of this Android drops the first photo after every start | 46-back-ends-selecting.jpg |
| 47 | Photo viewer | skipped | the emulated camera of this Android drops the first photo after every start | 47-photo-viewer.jpg |
| 48 | Share | skipped | the emulated camera of this Android drops the first photo after every start | 48-share.jpg |
| 49 | Share closed | skipped | the emulated camera of this Android drops the first photo after every start | 49-share-closed.jpg |
| 50 | Delete a photo | skipped | the emulated camera of this Android drops the first photo after every start | 50-delete-a-photo.jpg |
| 51 | Deleted | skipped | the emulated camera of this Android drops the first photo after every start | 51-deleted.jpg |
| 52 | Back to the tabs | pass |  | 52-back-to-the-tabs.jpg |
| 53 | Back ends a search | pass |  | 53-back-ends-a-search.jpg |
| 54 | My poses | pass |  | 54-my-poses.jpg |
| 55 | A pose page for editing | pass |  | 55-a-pose-page-for-editing.jpg |
| 56 | Search opens | pass |  | 56-search-opens.jpg |
| 57 | Search finds the pose | pass |  | 57-search-finds-the-pose.jpg |
| 58 | Pose page | pass |  | 58-pose-page.jpg |
| 59 | Editor | pass |  | 59-editor.jpg |
| 60 | Move an arm | pass |  | 60-move-an-arm.jpg |
| 61 | Back asks before the work is lost | pass |  | 61-back-asks-before-the-work-is-lost.jpg |
| 62 | Stay | pass |  | 62-stay.jpg |
| 63 | Save sheet | pass |  | 63-save-sheet.jpg |
| 64 | Saved as my pose | pass |  | 64-saved-as-my-pose.jpg |
| 65 | It is under My poses | pass |  | 65-it-is-under-my-poses.jpg |
| 66 | Create from a photo | skipped | the emulated camera of this Android drops the first photo after every start | 66-create-from-a-photo.jpg |
| 67 | Back again | pass |  | 67-back-again.jpg |
| 68 | Settings | pass |  | 68-settings.jpg |
| 69 | Strict, and back to normal | pass |  | 69-strict-and-back-to-normal.jpg |
| 70 | Further down | pass |  | 70-further-down.jpg |
| 71 | Back up my poses | pass | com.google.android.documentsui/com.android.documentsui.picker.PickActivity | 71-back-up-my-poses.jpg |
| 72 | The back-up is saved | pass |  | 72-the-back-up-is-saved.jpg |
| 73 | Credits | pass |  | 73-credits.jpg |
| 74 | A photo's credit | pass |  | 74-a-photo-s-credit.jpg |
| 75 | Its licence | pass |  | 75-its-licence.jpg |
| 76 | Back leads to the credit, then to the list | pass |  | 76-back-leads-to-the-credit-then-to-the-list.jpg |
| 77 | Out of settings | pass |  | 77-out-of-settings.jpg |
| 78 | The app survives being closed | pass | LaunchState: COLD TotalTime: 529 | 78-the-app-survives-being-closed.jpg |
| 79 | Search opens | pass |  | 79-search-opens.jpg |
| 80 | Search finds the pose | pass |  | 80-search-finds-the-pose.jpg |
| 81 | Pose page | pass |  | 81-pose-page.jpg |
| 82 | Killed in the background on a pose page | pass | process 10737 became 10944 | 82-killed-in-the-background-on-a-pose-page.jpg |
| 83 | Frames while scrolling the poses | pass | frames: frames 437, janky 99.08, p50 53, p90 69, p95 73, p99 93 | 83-frames-while-scrolling-the-poses.jpg |

Controls that are hard to hit or have no words:

- no words: control at (190, 1063) (first in 12-search-inside-a-category-still-finds-everything)
- no words: control at (530, 1063) (first in 12-search-inside-a-category-still-finds-everything)
- no words: control at (190, 951) (first in 14-search-opens)
- no words: control at (530, 975) (first in 14-search-opens)
- no words: control at (190, 999) (first in 79-search-opens)
- no words: control at (530, 999) (first in 79-search-opens)
- no words: control at (190, 1111) (first in 80-search-finds-the-pose)
- no words: control at (530, 1111) (first in 80-search-finds-the-pose)

Errors in the log:

```
06:10:36.055 E FMQ     : grantorIdx must be less than 3   (x4)
06:10:36.066 E ion     : ioctl c0044901 failed with code -1: Inappropriate ioctl for device
06:10:59.770 W PoseCamera: No photo yet, trying once more   (x6)
06:11:05.838 E PoseCamera: Still no photo, starting the camera again   (x6)
06:11:05.913 E CameraViewModel: Capture failed   (x6)
06:11:05.913 E CameraViewModel: iy2: The camera took too long   (x6)
06:11:05.913 E CameraViewModel: 	at hy2.s(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:166)   (x6)
06:11:05.913 E CameraViewModel: 	at fy2.q(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:14)   (x6)
06:11:05.913 E CameraViewModel: 	at cm.f(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:8)   (x12)
06:11:05.913 E CameraViewModel: 	at ze3.B(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:7)   (x6)
06:11:05.913 E CameraViewModel: 	at v.f(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:22)   (x6)
06:11:05.913 E CameraViewModel: 	at aj2.V(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:50)   (x6)
06:11:05.913 E CameraViewModel: 	at z20.o(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:91)   (x6)
06:11:05.913 E CameraViewModel: 	at z20.w(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:102)   (x6)
06:11:05.913 E CameraViewModel: 	at r50.n(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:71)   (x6)
06:11:05.913 E CameraViewModel: 	at uo1.a0(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:42)   (x6)
06:11:05.913 E CameraViewModel: 	at uo1.E(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:182)   (x6)
06:11:05.913 E CameraViewModel: 	at v44.run(r8-map-id-2ebade82845961292d13121b81c600a8fb6a73591c83a80d3cd1dc389746e1eb:32)   (x6)
06:11:05.913 E CameraViewModel: 	at android.os.Handler.handleCallback(Handler.java:938)   (x6)
06:11:05.913 E CameraViewModel: 	at android.os.Handler.dispatchMessage(Handler.java:99)   (x6)
06:11:05.913 E CameraViewModel: 	at android.os.Looper.loop(Looper.java:223)   (x6)
06:11:05.913 E CameraViewModel: 	at android.app.ActivityThread.main(ActivityThread.java:7656)   (x6)
06:11:05.913 E CameraViewModel: 	at java.lang.reflect.Method.invoke(Native Method)   (x6)
06:11:05.913 E CameraViewModel: 	at com.android.internal.os.RuntimeInit$MethodAndArgsCaller.run(RuntimeInit.java:592)   (x6)
06:11:05.913 E CameraViewModel: 	at com.android.internal.os.ZygoteInit.main(ZygoteInit.java:947)   (x6)
```
## main: 83 of 83 steps passed, 0 failed

API 34, 720x1600, 358 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | It has no way to go online | pass | asks for CAMERA, VIBRATE | 03-it-has-no-way-to-go-online.jpg |
| 4 | Scroll the poses | pass |  | 04-scroll-the-poses.jpg |
| 5 | Back to the top | pass |  | 05-back-to-the-top.jpg |
| 6 | A category | pass |  | 06-a-category.jpg |
| 7 | All poses again | pass |  | 07-all-poses-again.jpg |
| 8 | Filters | pass |  | 08-filters.jpg |
| 9 | Filter by people | pass |  | 09-filter-by-people.jpg |
| 10 | Filters closed | pass |  | 10-filters-closed.jpg |
| 11 | Filters cleared | pass |  | 11-filters-cleared.jpg |
| 12 | Search inside a category still finds everything | pass |  | 12-search-inside-a-category-still-finds-everything.jpg |
| 13 | Search closed | pass |  | 13-search-closed.jpg |
| 14 | Search opens | pass |  | 14-search-opens.jpg |
| 15 | Search finds the pose | pass |  | 15-search-finds-the-pose.jpg |
| 16 | Pose page | pass |  | 16-pose-page.jpg |
| 17 | Save it as a favourite | pass |  | 17-save-it-as-a-favourite.jpg |
| 18 | How to do it | pass |  | 18-how-to-do-it.jpg |
| 19 | More like this | pass |  | 19-more-like-this.jpg |
| 20 | Flip | pass |  | 20-flip.jpg |
| 21 | Flip back | pass |  | 21-flip-back.jpg |
| 22 | Try this pose asks for the camera | pass | photos on the phone: 0 | 22-try-this-pose-asks-for-the-camera.jpg |
| 23 | Allow the camera | pass |  | 23-allow-the-camera.jpg |
| 24 | The camera shows a picture | pass | brightness 175, change 5.19 | 24-the-camera-shows-a-picture.jpg |
| 25 | It takes the photo by itself | pass | photo after 10 s; said: Hand on hip; Left hand to your waist; Hold still | 25-it-takes-the-photo-by-itself.jpg |
| 26 | After the shot | pass |  | 26-after-the-shot.jpg |
| 27 | Keep | pass |  | 27-keep.jpg |
| 28 | The photo is on the phone | pass | 1280x960, exif turn 6, 172 KB | 28-the-photo-is-on-the-phone.jpg |
| 29 | The sample picture opens large | pass |  | 29-the-sample-picture-opens-large.jpg |
| 30 | and closes again | pass |  | 30-and-closes-again.jpg |
| 31 | Back closes it too | pass |  | 31-back-closes-it-too.jpg |
| 32 | More | pass |  | 32-more.jpg |
| 33 | Take photos by hand | pass |  | 33-take-photos-by-hand.jpg |
| 34 | More closed | pass |  | 34-more-closed.jpg |
| 35 | Retake deletes the photo | pass | photos on the phone: 1 | 35-retake-deletes-the-photo.jpg |
| 36 | Shutter, and home at once | pass | Starting: Intent { cmp=com.poseit.app/.MainActivity } Warning: Activity not started, its current task has been brought to the front Status: ok LaunchState: HOT Activity: com.poseit.app/.MainActivity TotalTime: 114 WaitTime: 117 Complete | 36-shutter-and-home-at-once.jpg |
| 37 | Shutter | pass | photos on the phone: 3 | 37-shutter.jpg |
| 38 | Keep the second one | pass |  | 38-keep-the-second-one.jpg |
| 39 | Another pose from the strip | pass |  | 39-another-pose-from-the-strip.jpg |
| 40 | Strip closed | pass |  | 40-strip-closed.jpg |
| 41 | Front camera | pass | brightness 95, change 30.02 | 41-front-camera.jpg |
| 42 | Rear camera again | pass | brightness 175, change 5.37 | 42-rear-camera-again.jpg |
| 43 | Home and back | pass | brightness 175, change 6.85 | 43-home-and-back.jpg |
| 44 | Leave the camera | pass |  | 44-leave-the-camera.jpg |
| 45 | Photos tab | pass |  | 45-photos-tab.jpg |
| 46 | Back ends selecting | pass |  | 46-back-ends-selecting.jpg |
| 47 | Photo viewer | pass |  | 47-photo-viewer.jpg |
| 48 | Share | pass | com.android.intentresolver/.ChooserActivity | 48-share.jpg |
| 49 | Share closed | pass |  | 49-share-closed.jpg |
| 50 | Delete a photo | pass | photos on the phone: 3 | 50-delete-a-photo.jpg |
| 51 | Deleted | pass | photos on the phone: 2 | 51-deleted.jpg |
| 52 | Back to the tabs | pass |  | 52-back-to-the-tabs.jpg |
| 53 | Back ends a search | pass |  | 53-back-ends-a-search.jpg |
| 54 | My poses | pass |  | 54-my-poses.jpg |
| 55 | A pose page for editing | pass |  | 55-a-pose-page-for-editing.jpg |
| 56 | Search opens | pass |  | 56-search-opens.jpg |
| 57 | Search finds the pose | pass |  | 57-search-finds-the-pose.jpg |
| 58 | Pose page | pass |  | 58-pose-page.jpg |
| 59 | Editor | pass |  | 59-editor.jpg |
| 60 | Move an arm | pass |  | 60-move-an-arm.jpg |
| 61 | Back asks before the work is lost | pass |  | 61-back-asks-before-the-work-is-lost.jpg |
| 62 | Stay | pass |  | 62-stay.jpg |
| 63 | Save sheet | pass |  | 63-save-sheet.jpg |
| 64 | Saved as my pose | pass |  | 64-saved-as-my-pose.jpg |
| 65 | It is under My poses | pass |  | 65-it-is-under-my-poses.jpg |
| 66 | Create from a photo | pass | found the person in the photo after 2 s | 66-create-from-a-photo.jpg |
| 67 | Back again | pass |  | 67-back-again.jpg |
| 68 | Settings | pass |  | 68-settings.jpg |
| 69 | Strict, and back to normal | pass |  | 69-strict-and-back-to-normal.jpg |
| 70 | Further down | pass |  | 70-further-down.jpg |
| 71 | Back up my poses | pass | com.google.android.documentsui/com.android.documentsui.picker.PickActivity | 71-back-up-my-poses.jpg |
| 72 | The back-up is saved | pass |  | 72-the-back-up-is-saved.jpg |
| 73 | Credits | pass |  | 73-credits.jpg |
| 74 | A photo's credit | pass |  | 74-a-photo-s-credit.jpg |
| 75 | Its licence | pass |  | 75-its-licence.jpg |
| 76 | Back leads to the credit, then to the list | pass |  | 76-back-leads-to-the-credit-then-to-the-list.jpg |
| 77 | Out of settings | pass |  | 77-out-of-settings.jpg |
| 78 | The app survives being closed | pass | LaunchState: COLD TotalTime: 556 | 78-the-app-survives-being-closed.jpg |
| 79 | Search opens | pass |  | 79-search-opens.jpg |
| 80 | Search finds the pose | pass |  | 80-search-finds-the-pose.jpg |
| 81 | Pose page | pass |  | 81-pose-page.jpg |
| 82 | Killed in the background on a pose page | pass | process 8777 became 8923 | 82-killed-in-the-background-on-a-pose-page.jpg |
| 83 | Frames while scrolling the poses | pass | frames: frames 377, janky 24.14, p50 36, p90 53, p95 57, p99 81 | 83-frames-while-scrolling-the-poses.jpg |

Controls that are hard to hit or have no words:

- no words: control at (190, 1063) (first in 12-search-inside-a-category-still-finds-everything)
- no words: control at (530, 1063) (first in 12-search-inside-a-category-still-finds-everything)
- no words: control at (190, 951) (first in 14-search-opens)
- no words: control at (530, 975) (first in 14-search-opens)
- small: unnamed 328x2dp (first in 72-the-back-up-is-saved)
- no words: control at (360, 1406) (first in 72-the-back-up-is-saved)
- no words: control at (190, 999) (first in 79-search-opens)
- no words: control at (530, 999) (first in 79-search-opens)
- no words: control at (190, 1111) (first in 80-search-finds-the-pose)
- no words: control at (530, 1111) (first in 80-search-finds-the-pose)
## shipped-main: 85 of 86 steps passed, 0 failed

API 37, 720x1600, 461 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | It has no way to go online | pass | asks for CAMERA, VIBRATE | 03-it-has-no-way-to-go-online.jpg |
| 4 | Scroll the poses | pass |  | 04-scroll-the-poses.jpg |
| 5 | Back to the top | pass |  | 05-back-to-the-top.jpg |
| 6 | A category | pass |  | 06-a-category.jpg |
| 7 | All poses again | pass |  | 07-all-poses-again.jpg |
| 8 | Filters | pass |  | 08-filters.jpg |
| 9 | Filter by people | pass |  | 09-filter-by-people.jpg |
| 10 | Filters closed | pass |  | 10-filters-closed.jpg |
| 11 | Filters cleared | pass |  | 11-filters-cleared.jpg |
| 12 | Search inside a category still finds everything | pass |  | 12-search-inside-a-category-still-finds-everything.jpg |
| 13 | Search closed | pass |  | 13-search-closed.jpg |
| 14 | Search opens | pass |  | 14-search-opens.jpg |
| 15 | Search finds the pose | pass |  | 15-search-finds-the-pose.jpg |
| 16 | Pose page | pass |  | 16-pose-page.jpg |
| 17 | Save it as a favourite | pass |  | 17-save-it-as-a-favourite.jpg |
| 18 | How to do it | pass |  | 18-how-to-do-it.jpg |
| 19 | More like this | pass |  | 19-more-like-this.jpg |
| 20 | Flip | pass |  | 20-flip.jpg |
| 21 | Flip back | pass |  | 21-flip-back.jpg |
| 22 | Try this pose asks for the camera | pass | photos on the phone: 0 | 22-try-this-pose-asks-for-the-camera.jpg |
| 23 | Allow the camera | pass |  | 23-allow-the-camera.jpg |
| 24 | The camera shows a picture | pass | brightness 169, change 35.48, but only after 8 s | 24-the-camera-shows-a-picture.jpg |
| 25 | Body tracking started | pass | I tflite  : Created TensorFlow Lite XNNPACK delegate for CPU. | 25-body-tracking-started.jpg |
| 26 | It follows the person | pass | Hold still, after 7 s | 26-it-follows-the-person.jpg |
| 27 | It takes the photo by itself | pass | photo after 8 s; said: Hand on hip; Hold still | 27-it-takes-the-photo-by-itself.jpg |
| 28 | After the shot | skipped | "Keep/Retake" did not appear; on the screen: Close camera / Timer off / More / Camera picture with the outline of the pose. Drag, pinch or twist to move the outline, tap to focus. / Picture of Hand on hip. | 28-after-the-shot.jpg |
| 29 | Keep | pass |  | 29-keep.jpg |
| 30 | The photo is on the phone | pass | 1280x960, exif turn 6, 157 KB | 30-the-photo-is-on-the-phone.jpg |
| 31 | The sample picture opens large | pass |  | 31-the-sample-picture-opens-large.jpg |
| 32 | and closes again | pass |  | 32-and-closes-again.jpg |
| 33 | Back closes it too | pass |  | 33-back-closes-it-too.jpg |
| 34 | More | pass |  | 34-more.jpg |
| 35 | Take photos by hand | pass |  | 35-take-photos-by-hand.jpg |
| 36 | More closed | pass |  | 36-more-closed.jpg |
| 37 | Retake deletes the photo | pass | photos on the phone: 2 | 37-retake-deletes-the-photo.jpg |
| 38 | Shutter, and home at once | pass | Starting: Intent { cmp=com.poseit.app/.MainActivity } Warning: Activity not started, its current task has been brought to the front Status: ok LaunchState: HOT Activity: com.poseit.app/.MainActivity TotalTime: 128 WaitTime: 130 Complete | 38-shutter-and-home-at-once.jpg |
| 39 | Shutter | pass | photos on the phone: 4 | 39-shutter.jpg |
| 40 | Keep the second one | pass |  | 40-keep-the-second-one.jpg |
| 41 | One more | pass | photos on the phone: 5 | 41-one-more.jpg |
| 42 | Another pose from the strip | pass |  | 42-another-pose-from-the-strip.jpg |
| 43 | Strip closed | pass |  | 43-strip-closed.jpg |
| 44 | Front camera | pass | brightness 88, change 32.93 | 44-front-camera.jpg |
| 45 | Rear camera again | pass | brightness 176, change 1.81 | 45-rear-camera-again.jpg |
| 46 | Home and back | pass | brightness 176, change 23.96 | 46-home-and-back.jpg |
| 47 | Leave the camera | pass |  | 47-leave-the-camera.jpg |
| 48 | Photos tab | pass |  | 48-photos-tab.jpg |
| 49 | Back ends selecting | pass |  | 49-back-ends-selecting.jpg |
| 50 | Photo viewer | pass |  | 50-photo-viewer.jpg |
| 51 | Share | pass | com.android.intentresolver/.ChooserActivityLauncher | 51-share.jpg |
| 52 | Share closed | pass |  | 52-share-closed.jpg |
| 53 | Delete a photo | pass | photos on the phone: 5 | 53-delete-a-photo.jpg |
| 54 | Deleted | pass | photos on the phone: 4 | 54-deleted.jpg |
| 55 | Back to the tabs | pass |  | 55-back-to-the-tabs.jpg |
| 56 | Back ends a search | pass |  | 56-back-ends-a-search.jpg |
| 57 | My poses | pass |  | 57-my-poses.jpg |
| 58 | A pose page for editing | pass |  | 58-a-pose-page-for-editing.jpg |
| 59 | Search opens | pass |  | 59-search-opens.jpg |
| 60 | Search finds the pose | pass |  | 60-search-finds-the-pose.jpg |
| 61 | Pose page | pass |  | 61-pose-page.jpg |
| 62 | Editor | pass |  | 62-editor.jpg |
| 63 | Move an arm | pass |  | 63-move-an-arm.jpg |
| 64 | Back asks before the work is lost | pass |  | 64-back-asks-before-the-work-is-lost.jpg |
| 65 | Stay | pass |  | 65-stay.jpg |
| 66 | Save sheet | pass |  | 66-save-sheet.jpg |
| 67 | Saved as my pose | pass |  | 67-saved-as-my-pose.jpg |
| 68 | It is under My poses | pass |  | 68-it-is-under-my-poses.jpg |
| 69 | Create from a photo | pass | found the person in the photo after 9 s | 69-create-from-a-photo.jpg |
| 70 | Back again | pass |  | 70-back-again.jpg |
| 71 | Settings | pass |  | 71-settings.jpg |
| 72 | Strict, and back to normal | pass |  | 72-strict-and-back-to-normal.jpg |
| 73 | Further down | pass |  | 73-further-down.jpg |
| 74 | Back up my poses | pass | com.google.android.documentsui/com.android.documentsui.picker.PickActivity | 74-back-up-my-poses.jpg |
| 75 | The back-up is saved | pass |  | 75-the-back-up-is-saved.jpg |
| 76 | Credits | pass |  | 76-credits.jpg |
| 77 | A photo's credit | pass |  | 77-a-photo-s-credit.jpg |
| 78 | Its licence | pass |  | 78-its-licence.jpg |
| 79 | Back leads to the credit, then to the list | pass |  | 79-back-leads-to-the-credit-then-to-the-list.jpg |
| 80 | Out of settings | pass |  | 80-out-of-settings.jpg |
| 81 | The app survives being closed | pass | LaunchState: COLD TotalTime: 651 | 81-the-app-survives-being-closed.jpg |
| 82 | Search opens | pass |  | 82-search-opens.jpg |
| 83 | Search finds the pose | pass |  | 83-search-finds-the-pose.jpg |
| 84 | Pose page | pass |  | 84-pose-page.jpg |
| 85 | Killed in the background on a pose page | pass | process 9654 became 9885 | 85-killed-in-the-background-on-a-pose-page.jpg |
| 86 | Frames while scrolling the poses | pass | frames: frames 219, janky 64.84, p50 48, p90 77, p95 97, p99 133 | 86-frames-while-scrolling-the-poses.jpg |

Controls that are hard to hit or have no words:

- no words: control at (190, 1063) (first in 12-search-inside-a-category-still-finds-everything)
- no words: control at (530, 1063) (first in 12-search-inside-a-category-still-finds-everything)
- no words: control at (190, 951) (first in 14-search-opens)
- no words: control at (530, 975) (first in 14-search-opens)
- small: unnamed 328x2dp (first in 75-the-back-up-is-saved)
- no words: control at (360, 1406) (first in 75-the-back-up-is-saved)
- no words: control at (190, 999) (first in 82-search-opens)
- no words: control at (530, 999) (first in 82-search-opens)
- no words: control at (190, 1111) (first in 83-search-finds-the-pose)
- no words: control at (530, 1111) (first in 83-search-finds-the-pose)

Errors in the log:

```
06:03:13.053 E CameraViewModel: No pose result for 6012 ms, starting the detector again   (x2)
06:03:13.087 E CameraViewModel: Still no pose result after a restart
06:05:32.283 E ConsumerBase: [ImageReader-1280x960f21m4-3155-0] abandonLocked: ConsumerBase is abandoned!   (x9)
06:05:43.241 E ConsumerBase: [SurfaceTexture-0-3155-0] abandonLocked: ConsumerBase is abandoned!   (x3)
```
## small: 21 of 21 steps passed, 0 failed

API 34, 720x1280, 93 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | Scrolled | pass |  | 03-scrolled.jpg |
| 4 | Filters | pass |  | 04-filters.jpg |
| 5 | Filters closed | pass |  | 05-filters-closed.jpg |
| 6 | Search opens | pass |  | 06-search-opens.jpg |
| 7 | Search finds the pose | pass |  | 07-search-finds-the-pose.jpg |
| 8 | Pose page | pass |  | 08-pose-page.jpg |
| 9 | The button is still there after scrolling | pass |  | 09-the-button-is-still-there-after-scrolling.jpg |
| 10 | To the camera | pass |  | 10-to-the-camera.jpg |
| 11 | The camera shows a picture | pass | brightness 177, change 2.14 | 11-the-camera-shows-a-picture.jpg |
| 12 | It takes the photo by itself | pass | photo after 9 s; said: Hand on hip; Left hand to your waist; Hold still | 12-it-takes-the-photo-by-itself.jpg |
| 13 | Keep | pass |  | 13-keep.jpg |
| 14 | More | pass |  | 14-more.jpg |
| 15 | Leave the camera | pass |  | 15-leave-the-camera.jpg |
| 16 | Saved | pass |  | 16-saved.jpg |
| 17 | My poses | pass |  | 17-my-poses.jpg |
| 18 | Photos | pass |  | 18-photos.jpg |
| 19 | Settings | pass |  | 19-settings.jpg |
| 20 | Settings, further down | pass |  | 20-settings-further-down.jpg |
| 21 | Light again | pass |  | 21-light-again.jpg |

Controls that are hard to hit or have no words:

- no words: control at (190, 566) (first in 07-search-finds-the-pose)
- no words: control at (530, 566) (first in 07-search-finds-the-pose)
## upgrade-photo: 28 of 29 steps passed, 1 failed

API 34, 720x1600, 290 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | 1.2.0: first launch | pass |  | 01-1-2-0-first-launch.jpg |
| 2 | 1.2.0: introduction | pass |  | 02-1-2-0-introduction.jpg |
| 3 | 1.2.0: asks for the camera | pass |  | 03-1-2-0-asks-for-the-camera.jpg |
| 4 | 1.2.0: home | pass |  | 04-1-2-0-home.jpg |
| 5 | 1.2.0: Hand on hip in the camera | pass |  | 05-1-2-0-hand-on-hip-in-the-camera.jpg |
| 6 | 1.2.0: the camera shows a picture | pass | brightness 186, change 6.0 | 06-1-2-0-the-camera-shows-a-picture.jpg |
| 7 | 1.2.0: body tracking | pass | Nobody detected yet | 07-1-2-0-body-tracking.jpg |
| 8 | 1.2.0: photo 1 | pass | photos on the phone: 1 | 08-1-2-0-photo-1.jpg |
| 9 | 1.2.0: a pose from that photo | pass | found the person in the photo after 12 s | 09-1-2-0-a-pose-from-that-photo.jpg |
| 10 | 1.2.0: how it can guide | pass |  | 10-1-2-0-how-it-can-guide.jpg |
| 11 | 1.2.0: name it | pass |  | 11-1-2-0-name-it.jpg |
| 12 | 1.2.0: saved | pass |  | 12-1-2-0-saved.jpg |
| 13 | What 1.2.0 has stored | pass | 1 own poses, favourites , 1 photos, {'voice': True, 'auto_capture': True, 'threshold': 0.8, 'countdown': 3, 'live_skeleton': True, 'overlay_style': 'SILHOUETTE', 'overlay_opacity': 0.55, 'accurate_model': False, 'mirror_front': False, 'grid': 'THIRDS', 'level': True, 'haptics': True, 'shutter_sound': True, 'onboarding_done': True, 'hand_raise': True, 'audience': 'AUTO'} | 13-what-1-2-0-has-stored.jpg |
| 14 | The new version installs over it and opens without the introduction | pass | version 1.2.0 (4) became 1.3.0 (5), first installed 2026-12-23 06:00:51, updated 2026-12-23 06:03:16 | 14-the-new-version-installs-over-it-and-opens-without-the-introduction.jpg |
| 15 | The stored files are as before | pass | 1 own poses, 0 favourites, 1 photos and the settings are as they were | 15-the-stored-files-are-as-before.jpg |
| 16 | My poses | pass |  | 16-my-poses.jpg |
| 17 | The person in the photo from 1.2.0 | pass | found the person in the photo after 10 s | 17-the-person-in-the-photo-from-1-2-0.jpg |
| 18 | Page of From my photo | pass |  | 18-page-of-from-my-photo.jpg |
| 19 | From my photo in the camera | pass |  | 19-from-my-photo-in-the-camera.jpg |
| 20 | The camera shows a picture | pass | brightness 172, change 13.92 | 20-the-camera-shows-a-picture.jpg |
| 21 | It says what to change | pass | Left hand to your waist, after 0 s | 21-it-says-what-to-change.jpg |
| 22 | A photo with From my photo | pass | photos on the phone: 2 | 22-a-photo-with-from-my-photo.jpg |
| 23 | Kept | pass |  | 23-kept.jpg |
| 24 | Its photo as the guide | **FAIL** | "Guide on the picture" not found while scrolling | 24-its-photo-as-the-guide.jpg |
| 25 | Photos | pass | 3 photos, 1 of them from 1.2.0 | 25-photos.jpg |
| 26 | A photo from 1.2.0 opens | pass |  | 26-a-photo-from-1-2-0-opens.jpg |
| 27 | and can be deleted without the system asking | pass | photos on the phone: 2 | 27-and-can-be-deleted-without-the-system-asking.jpg |
| 28 | Closed and opened again | pass |  | 28-closed-and-opened-again.jpg |
| 29 | Still all there | pass |  | 29-still-all-there.jpg |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x25dp (first in 04-1-2-0-home)
- small: Drag handle 48x24dp (first in 24-its-photo-as-the-guide)
## upgrade: 56 of 58 steps passed, 0 failed

API 34, 720x1600, 342 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | 1.2.0: first launch | pass |  | 01-1-2-0-first-launch.jpg |
| 2 | 1.2.0: introduction | pass |  | 02-1-2-0-introduction.jpg |
| 3 | 1.2.0: asks for the camera | pass |  | 03-1-2-0-asks-for-the-camera.jpg |
| 4 | 1.2.0: home | pass |  | 04-1-2-0-home.jpg |
| 5 | 1.2.0: heart on the card of Hand on hip | pass |  | 05-1-2-0-heart-on-the-card-of-hand-on-hip.jpg |
| 6 | 1.2.0: heart on the page of Star jump | pass |  | 06-1-2-0-heart-on-the-page-of-star-jump.jpg |
| 7 | 1.2.0: both are under Favourites | pass |  | 07-1-2-0-both-are-under-favourites.jpg |
| 8 | 1.2.0: draw a pose | pass |  | 08-1-2-0-draw-a-pose.jpg |
| 9 | 1.2.0: raise an arm | pass |  | 09-1-2-0-raise-an-arm.jpg |
| 10 | 1.2.0: move a foot | pass |  | 10-1-2-0-move-a-foot.jpg |
| 11 | 1.2.0: name it | pass |  | 11-1-2-0-name-it.jpg |
| 12 | 1.2.0: saved | pass |  | 12-1-2-0-saved.jpg |
| 13 | 1.2.0: change a built-in pose | pass |  | 13-1-2-0-change-a-built-in-pose.jpg |
| 14 | 1.2.0: with a second person | pass |  | 14-1-2-0-with-a-second-person.jpg |
| 15 | 1.2.0: name that | pass |  | 15-1-2-0-name-that.jpg |
| 16 | 1.2.0: saved too | pass |  | 16-1-2-0-saved-too.jpg |
| 17 | 1.2.0: both under My poses | pass |  | 17-1-2-0-both-under-my-poses.jpg |
| 18 | 1.2.0: settings | pass |  | 18-1-2-0-settings.jpg |
| 19 | 1.2.0: stricter, longer countdown, no voice | pass |  | 19-1-2-0-stricter-longer-countdown-no-voice.jpg |
| 20 | 1.2.0: stick figure as the guide | pass |  | 20-1-2-0-stick-figure-as-the-guide.jpg |
| 21 | 1.2.0: golden grid | pass |  | 21-1-2-0-golden-grid.jpg |
| 22 | 1.2.0: Hello there in the camera | pass |  | 22-1-2-0-hello-there-in-the-camera.jpg |
| 23 | 1.2.0: the camera shows a picture | pass | brightness 176, change 6.7 | 23-1-2-0-the-camera-shows-a-picture.jpg |
| 24 | 1.2.0: body tracking | skipped | Pose detection unavailable | 24-1-2-0-body-tracking.jpg |
| 25 | 1.2.0: photo 1 | pass | photos on the phone: 1 | 25-1-2-0-photo-1.jpg |
| 26 | 1.2.0: photo 2 | pass | photos on the phone: 2 | 26-1-2-0-photo-2.jpg |
| 27 | 1.2.0: it can't make a pose from a photo | skipped | Couldn't trace a pose | 27-1-2-0-it-can-t-make-a-pose-from-a-photo.jpg |
| 28 | 1.2.0: export the poses | pass | com.google.android.documentsui/com.android.documentsui.picker.PickActivity | 28-1-2-0-export-the-poses.jpg |
| 29 | 1.2.0: exported | pass |  | 29-1-2-0-exported.jpg |
| 30 | What 1.2.0 has stored | pass | 2 own poses, favourites fun_star_jump, stand_hand_on_hip, 2 photos, {'voice': False, 'auto_capture': True, 'threshold': 0.95, 'countdown': 5, 'live_skeleton': True, 'overlay_style': 'STICK', 'overlay_opacity': 0.55, 'accurate_model': False, 'mirror_front': False, 'grid': 'GOLDEN', 'level': True, 'haptics': True, 'shutter_sound': True, 'onboarding_done': True, 'hand_raise': True, 'audience': 'AUTO'} | 30-what-1-2-0-has-stored.jpg |
| 31 | The new version installs over it and opens without the introduction | pass | version 1.2.0 (4) became 1.3.0 (5), first installed 2026-12-23 06:00:39, updated 2026-12-23 06:03:56 | 31-the-new-version-installs-over-it-and-opens-without-the-introduction.jpg |
| 32 | The stored files are as before | pass | 2 own poses, 2 favourites, 2 photos and the settings are as they were | 32-the-stored-files-are-as-before.jpg |
| 33 | Favourites | pass |  | 33-favourites.jpg |
| 34 | Hand on hip is among them | pass |  | 34-hand-on-hip-is-among-them.jpg |
| 35 | Star jump is among them | pass |  | 35-star-jump-is-among-them.jpg |
| 36 | My poses | pass |  | 36-my-poses.jpg |
| 37 | My hip is there too | pass |  | 37-my-hip-is-there-too.jpg |
| 38 | Page of Hello there | pass |  | 38-page-of-hello-there.jpg |
| 39 | Hello there in the camera | pass |  | 39-hello-there-in-the-camera.jpg |
| 40 | The camera shows a picture | pass | brightness 169, change 3.19 | 40-the-camera-shows-a-picture.jpg |
| 41 | It says what to change | pass | Bend your left elbow more, after 1 s | 41-it-says-what-to-change.jpg |
| 42 | A photo with Hello there | pass | photos on the phone: 3 | 42-a-photo-with-hello-there.jpg |
| 43 | Kept | pass |  | 43-kept.jpg |
| 44 | Photos | pass | 3 photos, 2 of them from 1.2.0 | 44-photos.jpg |
| 45 | A photo from 1.2.0 opens | pass |  | 45-a-photo-from-1-2-0-opens.jpg |
| 46 | and can be deleted without the system asking | pass | photos on the phone: 2 | 46-and-can-be-deleted-without-the-system-asking.jpg |
| 47 | Settings | pass |  | 47-settings.jpg |
| 48 | Countdown as chosen in 1.2.0, strictness starts at normal | pass | right: 5 seconds, Normal, Take the photo for me | 48-countdown-as-chosen-in-1-2-0-strictness-starts-at-normal.jpg |
| 49 | No voice as chosen in 1.2.0, the guide starts as an outline | pass | right: not Spoken help, Outline | 49-no-voice-as-chosen-in-1-2-0-the-guide-starts-as-an-outline.jpg |
| 50 | Golden grid as chosen in 1.2.0 | pass | right: Golden ratio/Golden | 50-golden-grid-as-chosen-in-1-2-0.jpg |
| 51 | Delete My hip | pass |  | 51-delete-my-hip.jpg |
| 52 | Bring back 1.2.0's exported file | pass | com.google.android.documentsui/com.android.documentsui.picker.PickActivity | 52-bring-back-1-2-0-s-exported-file.jpg |
| 53 | The deleted pose is back | pass |  | 53-the-deleted-pose-is-back.jpg |
| 54 | under My poses | pass |  | 54-under-my-poses.jpg |
| 55 | Hello there opens in the editor | pass |  | 55-hello-there-opens-in-the-editor.jpg |
| 56 | The raised hand goes a little higher, and it saves | pass |  | 56-the-raised-hand-goes-a-little-higher-and-it-saves.jpg |
| 57 | Closed and opened again | pass |  | 57-closed-and-opened-again.jpg |
| 58 | Still all there | pass |  | 58-still-all-there.jpg |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x25dp (first in 04-1-2-0-home)
- small: All poses 41x74dp (first in 22-1-2-0-hello-there-in-the-camera)
- small: Show the intro again 328x41dp (first in 53-the-deleted-pose-is-back)
- small: unnamed 328x1dp (first in 53-the-deleted-pose-is-back)
- no words: control at (360, 1553) (first in 53-the-deleted-pose-is-back)
