## denied: 13 of 13 steps passed, 0 failed

API 34, 720x1600, 66 s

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
| 11 | The camera shows a picture | pass | brightness 177, change 2.99 | 11-the-camera-shows-a-picture.jpg |
| 12 | It takes the photo by itself | pass | photo after 7 s; said: Hold still; Hand on hip | 12-it-takes-the-photo-by-itself.jpg |
| 13 | Taken away while in the background | pass |  | 13-taken-away-while-in-the-background.jpg |

Controls that are hard to hit or have no words:

- no words: control at (562, 1336) (first in 02-poses)

Errors in the log:

```
02:48:18.010 E com.poseit.app: Not starting debugger since process cannot load the jdwp agent.   (x2)
02:48:38.041 E FrameTracker: force finish cuj, time out: J<IME_INSETS_ANIMATION::0@1@com.poseit.app>   (x2)
```
## main-api26: 67 of 72 steps passed, 1 failed

API 26, 720x1600, 442 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | Scroll the poses | pass |  | 03-scroll-the-poses.jpg |
| 4 | Back to the top | pass |  | 04-back-to-the-top.jpg |
| 5 | A category | pass |  | 05-a-category.jpg |
| 6 | All poses again | pass |  | 06-all-poses-again.jpg |
| 7 | Filters | pass |  | 07-filters.jpg |
| 8 | Filter by people | pass |  | 08-filter-by-people.jpg |
| 9 | Filters closed | pass |  | 09-filters-closed.jpg |
| 10 | Filters cleared | pass |  | 10-filters-cleared.jpg |
| 11 | Search inside a category still finds everything | pass |  | 11-search-inside-a-category-still-finds-everything.jpg |
| 12 | Search closed | pass |  | 12-search-closed.jpg |
| 13 | Search opens | pass |  | 13-search-opens.jpg |
| 14 | Search finds the pose | pass |  | 14-search-finds-the-pose.jpg |
| 15 | Pose page | pass |  | 15-pose-page.jpg |
| 16 | Save it as a favourite | pass |  | 16-save-it-as-a-favourite.jpg |
| 17 | How to do it | pass |  | 17-how-to-do-it.jpg |
| 18 | More like this | pass |  | 18-more-like-this.jpg |
| 19 | Flip | pass |  | 19-flip.jpg |
| 20 | Flip back | pass |  | 20-flip-back.jpg |
| 21 | Try this pose asks for the camera | pass | photos on the phone: 0 | 21-try-this-pose-asks-for-the-camera.jpg |
| 22 | Allow the camera | pass |  | 22-allow-the-camera.jpg |
| 23 | The camera shows a picture | pass | brightness 175, change 5.53 | 23-the-camera-shows-a-picture.jpg |
| 24 | It takes the photo by itself | skipped | the x86_64 body tracking doesn't run on this Android | 24-it-takes-the-photo-by-itself.jpg |
| 25 | After the shot | skipped | "Keep/Retake" did not appear; on the screen: Home / Back / Overview / Close camera / Timer off / More / Camera picture with the outline of the pose. Drag, pinch or twist to move the outline, tap to focus.  | 25-after-the-shot.jpg |
| 26 | Keep | pass |  | 26-keep.jpg |
| 27 | The photo is on the phone | skipped | the x86_64 body tracking doesn't run on this Android | 27-the-photo-is-on-the-phone.jpg |
| 28 | The sample picture opens large | pass |  | 28-the-sample-picture-opens-large.jpg |
| 29 | and closes again | pass |  | 29-and-closes-again.jpg |
| 30 | More | pass |  | 30-more.jpg |
| 31 | Take photos by hand | **FAIL** | "Take the photo for me" is not on the screen | 31-take-photos-by-hand.jpg |
| 32 | More closed | pass |  | 32-more-closed.jpg |
| 33 | Shutter | pass | photos on the phone: 1 | 33-shutter.jpg |
| 34 | Keep the second one | pass |  | 34-keep-the-second-one.jpg |
| 35 | Another pose from the strip | pass |  | 35-another-pose-from-the-strip.jpg |
| 36 | Strip closed | pass |  | 36-strip-closed.jpg |
| 37 | Front camera | pass | brightness 99, change 8.4 | 37-front-camera.jpg |
| 38 | Rear camera again | pass | brightness 175, change 6.01 | 38-rear-camera-again.jpg |
| 39 | Home and back | pass | brightness 175, change 4.86 | 39-home-and-back.jpg |
| 40 | Leave the camera | pass |  | 40-leave-the-camera.jpg |
| 41 | Photos tab | pass |  | 41-photos-tab.jpg |
| 42 | Photo viewer | pass |  | 42-photo-viewer.jpg |
| 43 | Share | pass | android/com.android.internal.app.ChooserActivity | 43-share.jpg |
| 44 | Share closed | pass |  | 44-share-closed.jpg |
| 45 | Delete a photo | pass | photos on the phone: 1 | 45-delete-a-photo.jpg |
| 46 | Deleted | pass | photos on the phone: 0 | 46-deleted.jpg |
| 47 | Back to the tabs | pass |  | 47-back-to-the-tabs.jpg |
| 48 | My poses | pass |  | 48-my-poses.jpg |
| 49 | A pose page for editing | pass |  | 49-a-pose-page-for-editing.jpg |
| 50 | Search opens | pass |  | 50-search-opens.jpg |
| 51 | Search finds the pose | pass |  | 51-search-finds-the-pose.jpg |
| 52 | Pose page | pass |  | 52-pose-page.jpg |
| 53 | Editor | pass |  | 53-editor.jpg |
| 54 | Move an arm | pass |  | 54-move-an-arm.jpg |
| 55 | Save sheet | pass |  | 55-save-sheet.jpg |
| 56 | Saved as my pose | pass |  | 56-saved-as-my-pose.jpg |
| 57 | It is under My poses | pass |  | 57-it-is-under-my-poses.jpg |
| 58 | Create from a photo | skipped | the x86_64 body tracking doesn't run on this Android | 58-create-from-a-photo.jpg |
| 59 | Back again | pass |  | 59-back-again.jpg |
| 60 | Settings | pass |  | 60-settings.jpg |
| 61 | Strict, and back to normal | pass |  | 61-strict-and-back-to-normal.jpg |
| 62 | Further down | pass |  | 62-further-down.jpg |
| 63 | Back up my poses | pass | com.android.documentsui/.picker.PickActivity | 63-back-up-my-poses.jpg |
| 64 | The back-up is saved | pass |  | 64-the-back-up-is-saved.jpg |
| 65 | Credits | pass |  | 65-credits.jpg |
| 66 | Out of settings | pass |  | 66-out-of-settings.jpg |
| 67 | The app survives being closed | pass | TotalTime: 604 | 67-the-app-survives-being-closed.jpg |
| 68 | Search opens | pass |  | 68-search-opens.jpg |
| 69 | Search finds the pose | pass |  | 69-search-finds-the-pose.jpg |
| 70 | Pose page | pass |  | 70-pose-page.jpg |
| 71 | Killed in the background on a pose page | pass | process 10198 became 10198 | 71-killed-in-the-background-on-a-pose-page.jpg |
| 72 | Frames while scrolling the poses | pass | frames: frames 448, janky 98.88, p50 34, p90 48, p95 53, p99 61 | 72-frames-while-scrolling-the-poses.jpg |

Controls that are hard to hit or have no words:

- no words: control at (562, 1288) (first in 02-poses)
- no words: control at (190, 1063) (first in 13-search-opens)
- no words: control at (530, 1087) (first in 13-search-opens)
- small: Drag handle 48x24dp (first in 30-more)
- small: unnamed 328x10dp (first in 64-the-back-up-is-saved)
- no words: control at (360, 1350) (first in 64-the-back-up-is-saved)
- no words: control at (190, 1111) (first in 68-search-opens)
- no words: control at (530, 1111) (first in 68-search-opens)

Errors in the log:

```
02:50:05.129 E CameraViewModel: Pose detector (accurate=false, people=1) could not be created, attempt 1   (x6)
02:50:05.129 E CameraViewModel: java.lang.IllegalStateException: Pose detection isn't supported on this device   (x6)
02:50:05.129 E CameraViewModel: 	at az2.<init>(r8-map-id-002f1b91d82d3ebc2d42d0081743b17c45fc1794acbf8c46d4f652d4fcd593bc:126)   (x15)
02:50:05.129 E CameraViewModel: 	at r20.j(r8-map-id-002f1b91d82d3ebc2d42d0081743b17c45fc1794acbf8c46d4f652d4fcd593bc:114)   (x9)
02:50:05.129 E CameraViewModel: 	at j20.q(r8-map-id-002f1b91d82d3ebc2d42d0081743b17c45fc1794acbf8c46d4f652d4fcd593bc:136)   (x9)
02:50:05.129 E CameraViewModel: 	at gm.f(r8-map-id-002f1b91d82d3ebc2d42d0081743b17c45fc1794acbf8c46d4f652d4fcd593bc:8)   (x6)
02:50:05.129 E CameraViewModel: 	at jp0.run(r8-map-id-002f1b91d82d3ebc2d42d0081743b17c45fc1794acbf8c46d4f652d4fcd593bc:104)   (x6)
02:50:05.129 E CameraViewModel: 	at sg0.run(r8-map-id-002f1b91d82d3ebc2d42d0081743b17c45fc1794acbf8c46d4f652d4fcd593bc:114)   (x6)
02:50:05.129 E CameraViewModel: Caused by: java.lang.UnsatisfiedLinkError: dlopen failed: cannot locate symbol "aligned_alloc" referenced by "/data/app/com.poseit.app-Ee5ng6J5r4BZ_RDAHAUBDw==/base.apk!/lib/x86_64/libmediapipe_tasks_vision_jni.so"...   (x6)
02:50:05.129 E CameraViewModel: 	at java.lang.Runtime.loadLibrary0(Runtime.java:1016)   (x6)
02:50:05.129 E CameraViewModel: 	at java.lang.System.loadLibrary(System.java:1657)   (x6)
02:50:05.129 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.<clinit>(r8-map-id-002f1b91d82d3ebc2d42d0081743b17c45fc1794acbf8c46d4f652d4fcd593bc:24)   (x6)
02:50:05.129 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-002f1b91d82d3ebc2d42d0081743b17c45fc1794acbf8c46d4f652d4fcd593bc:1)   (x9)
02:50:05.129 E CameraViewModel: 	at az2.b(r8-map-id-002f1b91d82d3ebc2d42d0081743b17c45fc1794acbf8c46d4f652d4fcd593bc:92)   (x9)
02:50:05.129 E CameraViewModel: 	... 5 more   (x11)
02:50:05.661 E EGL_emulation: eglQueryContext 32c0  EGL_BAD_ATTRIBUTE   (x8)
02:50:05.661 E EGL_emulation: tid 6055: eglQueryContext(1873): error 0x3004 (EGL_BAD_ATTRIBUTE)   (x8)
02:50:05.730 E CameraViewModel: Caused by: java.lang.NoClassDefFoundError: com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker   (x5)
02:52:50.009 E BufferItemConsumer: [ImageReader-640x480f23m4-4810-1] Failed to release buffer: Unknown error -1 (1)   (x3)
02:53:03.432 E BufferQueueProducer: [SurfaceTexture-1-4810-9] dequeueBuffer: BufferQueue has been abandoned
```
