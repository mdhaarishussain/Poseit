## 1.2.0 same: 15 of 19 steps passed, 4 failed

API 33, 720x1600, 240 s

In the camera (frame times in ms):

| Time | Memory MB | Java | Native | Graphics | CPU % | Frames | Slow % | 50th | 90th | 95th | 99th |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 19 s | 52 | 11 | 23 | 0 | 86 | 344 | 99.42 | 61 | 77 | 81 | 97 |
| 39 s | 48 | 8 | 23 | 0 | 83 | 336 | 99.40 | 61 | 77 | 81 | 93 |
| 58 s | 49 | 8 | 23 | 0 | 80 | 342 | 99.71 | 61 | 73 | 77 | 89 |
| 78 s | 49 | 8 | 23 | 0 | 81 | 343 | 97.67 | 61 | 73 | 77 | 97 |

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.png |
| 2 | Introduction 2 | pass |  | 02-introduction-2.png |
| 3 | Introduction 3 | pass |  | 03-introduction-3.png |
| 4 | Introduction 4 | pass |  | 04-introduction-4.png |
| 5 | Asks for the camera | pass |  | 05-asks-for-the-camera.png |
| 6 | Home | pass |  | 06-home.png |
| 7 | Home, further down | pass |  | 07-home-further-down.png |
| 8 | Search | pass |  | 08-search.png |
| 9 | Pose page | pass |  | 09-pose-page.png |
| 10 | Pose page, further down | pass |  | 10-pose-page-further-down.png |
| 11 | Try this pose | pass |  | 11-try-this-pose.png |
| 12 | The camera shows a picture | pass | brightness 177, change 25.61 | 12-the-camera-shows-a-picture.png |
| 13 | Body tracking runs | **FAIL** | Pose detection unavailable | 13-body-tracking-runs.png |
| 14 | It takes the photo by itself | **FAIL** | no photo within 60 s; said: Pose matching unavailable | 14-it-takes-the-photo-by-itself.png |
| 15 | Shutter | **FAIL** | photos on the phone: 0 before, 0 after | 15-shutter.png |
| 16 | The photo | **FAIL** | no photo to look at | 16-the-photo.png |
| 17 | Quick settings | pass |  | 17-quick-settings.png |
| 18 | Back on the pose page | pass |  | 18-back-on-the-pose-page.png |
| 19 | Settings | pass |  | 19-settings.png |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x1dp (first in 06-home)
- small: Try this pose 140x40dp (first in 07-home-further-down)

Errors in the log:

```
00:50:58.489 W PoseDetector: GPU delegate unavailable, using CPU
00:50:58.489 W PoseDetector: java.lang.UnsatisfiedLinkError: dlopen failed: library "libmediapipe_tasks_vision_jni.so" not found
00:50:58.489 W PoseDetector: 	at java.lang.Runtime.loadLibrary0(Runtime.java:1077)   (x2)
00:50:58.489 W PoseDetector: 	at java.lang.System.loadLibrary(System.java:1661)
00:50:58.489 W PoseDetector: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:24)
00:50:58.489 W PoseDetector: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
00:50:58.489 W PoseDetector: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)
00:50:58.489 W PoseDetector: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:141)
00:50:58.489 W PoseDetector: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
00:50:58.489 W PoseDetector: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
00:50:58.489 W PoseDetector: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)
00:50:58.489 W PoseDetector: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
00:50:58.489 E CameraViewModel: Pose detector could not be created
00:50:58.489 E CameraViewModel: java.lang.IllegalStateException: Pose detection isn't supported on this device
00:50:58.489 E CameraViewModel: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:180)   (x3)
00:50:58.489 E CameraViewModel: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
00:50:58.489 E CameraViewModel: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)   (x2)
00:50:58.489 E CameraViewModel: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)   (x2)
00:50:58.489 E CameraViewModel: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
00:50:58.489 E CameraViewModel: Caused by: java.lang.NoClassDefFoundError: com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
00:50:58.489 E CameraViewModel: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)   (x2)
00:50:58.489 E CameraViewModel: 	... 4 more   (x2)
00:50:58.489 E CameraViewModel: Caused by: java.lang.UnsatisfiedLinkError: dlopen failed: library "libmediapipe_tasks_vision_jni.so" not found
00:50:58.489 E CameraViewModel: 	at java.lang.Runtime.loadLibrary0(Runtime.java:1077)   (x2)
00:50:58.489 E CameraViewModel: 	at java.lang.System.loadLibrary(System.java:1661)
00:50:58.489 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:24)
00:50:58.489 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
00:54:14.605 E PoseCamera: Photo capture failed
00:54:14.605 E PoseCamera: y.o0: Camera is closed.
00:54:14.605 E PoseCamera: 	at z.p.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
00:54:14.605 E PoseCamera: 	at y.n0.t(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:13)
00:54:14.605 E PoseCamera: 	at r.x.h(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:55)
00:54:14.605 E PoseCamera: 	at e0.g.r(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:17)
00:54:14.605 E PoseCamera: 	at n0.b.onStop(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:10)
00:54:14.605 E PoseCamera: 	at n0.b.m(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:14)
00:54:14.605 E PoseCamera: 	at a0.f.B(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:53)
00:54:14.605 E PoseCamera: 	at a0.f.A(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:11)
00:54:14.605 E PoseCamera: 	at n0.c.onStop(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:3)
00:54:14.605 E PoseCamera: 	at java.lang.reflect.Method.invoke(Native Method)   (x2)
00:54:14.605 E PoseCamera: 	at androidx.lifecycle.b.a(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:41)
00:54:14.605 E PoseCamera: 	at androidx.lifecycle.h.c(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:20)
00:54:14.605 E PoseCamera: 	at androidx.lifecycle.v.a(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:23)
00:54:14.605 E PoseCamera: 	at androidx.lifecycle.w.h(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:204)
00:54:14.605 E PoseCamera: 	at androidx.lifecycle.w.e(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:137)
00:54:14.605 E PoseCamera: 	at androidx.lifecycle.w.g(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:11)
00:54:14.605 E PoseCamera: 	at d6.c.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:55)
00:54:14.605 E PoseCamera: 	at a6.l.h(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:8)
00:54:14.605 E PoseCamera: 	at d6.k.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)
00:54:14.605 E PoseCamera: 	at d6.k.q(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:7)
00:54:14.605 E PoseCamera: 	at a6.q.d(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:111)
00:54:14.605 E PoseCamera: 	at a6.q.e(r8-map-id-682061761```
