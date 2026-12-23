## shutter: 4 of 7 steps passed, 3 failed

API 30, 720x1600, 59 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Home | pass |  | 02-home.jpg |
| 3 | Camera | pass |  | 03-camera.jpg |
| 4 | The camera shows a picture | **FAIL** | no live picture (brightness 196, change 0.0) | 04-the-camera-shows-a-picture.jpg |
| 5 | Shutter | **FAIL** | photos on the phone: 0 before, 0 after | 05-shutter.jpg |
| 6 | The photo | **FAIL** | no photo to look at | 06-the-photo.jpg |
| 7 | Front camera | pass | brightness 102, change 6.02 | 07-front-camera.jpg |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x1dp (first in 02-home)

Errors in the log:

```
00:57:41.134 E FMQ     : grantorIdx must be less than 3   (x4)
00:57:41.135 E ion     : ioctl c0044901 failed with code -1: Inappropriate ioctl for device
00:57:44.247 W PoseDetector: GPU delegate unavailable, using CPU
00:57:44.247 W PoseDetector: java.lang.ExceptionInInitializerError
00:57:44.247 W PoseDetector: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:16)
00:57:44.247 W PoseDetector: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:139)
00:57:44.247 W PoseDetector: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)
00:57:44.247 W PoseDetector: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:141)
00:57:44.247 W PoseDetector: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
00:57:44.247 W PoseDetector: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
00:57:44.247 W PoseDetector: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)
00:57:44.247 W PoseDetector: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
00:57:44.247 W PoseDetector: Caused by: java.lang.IllegalStateException: no caller found on the stack for: s7.c
00:57:44.247 W PoseDetector: 	at s7.c.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:73)
00:57:44.247 W PoseDetector: 	at com.google.mediapipe.framework.Graph.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
00:57:44.247 W PoseDetector: 	... 8 more
00:57:44.248 E CameraViewModel: Pose detector could not be created
00:57:44.248 E CameraViewModel: java.lang.IllegalStateException: Pose detection isn't supported on this device
00:57:44.248 E CameraViewModel: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:180)   (x3)
00:57:44.248 E CameraViewModel: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
00:57:44.248 E CameraViewModel: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)   (x2)
00:57:44.248 E CameraViewModel: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)   (x2)
00:57:44.248 E CameraViewModel: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
00:57:44.248 E CameraViewModel: Caused by: java.lang.NoClassDefFoundError: com.google.mediapipe.framework.Graph
00:57:44.248 E CameraViewModel: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:16)   (x2)
00:57:44.248 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:139)   (x2)
00:57:44.248 E CameraViewModel: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)   (x2)
00:57:44.248 E CameraViewModel: 	... 4 more   (x3)
00:57:44.248 E CameraViewModel: Caused by: java.lang.ExceptionInInitializerError
00:57:44.248 E CameraViewModel: Caused by: java.lang.IllegalStateException: no caller found on the stack for: s7.c
00:57:44.248 E CameraViewModel: 	at s7.c.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:73)
00:57:44.248 E CameraViewModel: 	at com.google.mediapipe.framework.Graph.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
00:58:17.365 E PoseCamera: Photo capture failed
00:58:17.365 E PoseCamera: y.o0: Camera is closed.
00:58:17.365 E PoseCamera: 	at z.p.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
00:58:17.365 E PoseCamera: 	at y.n0.w(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:13)
00:58:17.365 E PoseCamera: 	at y.m1.z(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
00:58:17.365 E PoseCamera: 	at e0.g.A(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:316)
00:58:17.365 E PoseCamera: 	at e0.g.y(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:21)
00:58:17.365 E PoseCamera: 	at a0.f.C(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:65)
00:58:17.365 E PoseCamera: 	at n0.d.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:46)
00:58:17.365 E PoseCamera: 	at g8.q.i(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:85)
00:58:17.365 E PoseCamera: 	at g8.q.g(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:70)
00:58:17.365 E PoseCamera: 	at g8.q.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:70)
00:58:17.365 E PoseCamera: 	at g8.q.c(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:102)
00:58:17.365 E PoseCamera: 	at b6.g0.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:984)
00:58:17.365 E PoseCamera: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
00:58:17.365 E PoseCamera: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)
00:58:17.365 E PoseCamera: 	at s3.r0.z(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:24)
00:58:17.365 E PoseCamera: 	at s3.q0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:3)
00:58:17.365 E PoseCamera: 	at android.os.Handler.handleCallback(Handler.java:938)
00:58:17.365 E PoseCamera: 	at android.os.Handler.dispatchMessage(Handler.java:99)
00:58:17.365 E PoseCamera: 	at android.os.Looper.loop(Looper.java:223)
00:58:17.365 E```
