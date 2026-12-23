## 1.2.0 arm: 18 of 20 steps passed, 2 failed

API 34, 720x1600, 247 s

In the camera (frame times in ms):

| Time | Memory MB | Java | Native | Graphics | CPU % | Frames | Slow % | 50th | 90th | 95th | 99th |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 19 s | 104 | 9 | 31 | 0 | 97 | 377 | 98.14 | 57 | 73 | 77 | 93 |
| 39 s | 105 | 9 | 32 | 0 | 98 | 380 | 98.68 | 57 | 69 | 77 | 89 |
| 58 s | 105 | 9 | 31 | 0 | 102 | 375 | 98.13 | 57 | 69 | 77 | 93 |
| 78 s | 105 | 9 | 32 | 0 | 97 | 384 | 97.40 | 57 | 69 | 73 | 93 |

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
| 12 | The camera shows a picture | pass | brightness 188, change 5.57 | 12-the-camera-shows-a-picture.png |
| 13 | Body tracking runs | **FAIL** | Pose detection unavailable | 13-body-tracking-runs.png |
| 14 | It takes the photo by itself | **FAIL** | no photo within 60 s; said: Pose matching unavailable | 14-it-takes-the-photo-by-itself.png |
| 15 | Shutter | pass | photos on the phone: 1 | 15-shutter.png |
| 16 | Shutter again | pass | photos on the phone: 2 | 16-shutter-again.png |
| 17 | The photo | pass | 1280x960, exif turn 6, 430 KB | 17-the-photo.png |
| 18 | Quick settings | pass |  | 18-quick-settings.png |
| 19 | Back on the pose page | pass |  | 19-back-on-the-pose-page.png |
| 20 | Settings | pass |  | 20-settings.png |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x1dp (first in 06-home)

Errors in the log:

```
01:03:48.474 E com.poseit.app: Not starting debugger since process cannot load the jdwp agent.
01:04:26.192 W PoseDetector: GPU delegate unavailable, using CPU
01:04:26.192 W PoseDetector: java.lang.ExceptionInInitializerError
01:04:26.192 W PoseDetector: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:16)
01:04:26.192 W PoseDetector: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:139)
01:04:26.192 W PoseDetector: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)
01:04:26.192 W PoseDetector: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:141)
01:04:26.192 W PoseDetector: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
01:04:26.192 W PoseDetector: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
01:04:26.192 W PoseDetector: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)
01:04:26.192 W PoseDetector: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
01:04:26.192 W PoseDetector: Caused by: java.lang.IllegalStateException: no caller found on the stack for: s7.c
01:04:26.192 W PoseDetector: 	at s7.c.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:73)
01:04:26.192 W PoseDetector: 	at com.google.mediapipe.framework.Graph.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
01:04:26.192 W PoseDetector: 	... 8 more
01:04:26.192 E CameraViewModel: Pose detector could not be created
01:04:26.192 E CameraViewModel: java.lang.IllegalStateException: Pose detection isn't supported on this device
01:04:26.192 E CameraViewModel: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:180)   (x3)
01:04:26.192 E CameraViewModel: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
01:04:26.192 E CameraViewModel: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
01:04:26.192 E CameraViewModel: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)
01:04:26.192 E CameraViewModel: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
01:04:26.192 E CameraViewModel: Caused by: java.lang.NoClassDefFoundError: com.google.mediapipe.framework.Graph
01:04:26.192 E CameraViewModel: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:16)   (x2)
01:04:26.192 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:139)   (x2)
01:04:26.192 E CameraViewModel: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)   (x2)
01:04:26.192 E CameraViewModel: 	... 4 more   (x3)
01:04:26.192 E CameraViewModel: Caused by: java.lang.ExceptionInInitializerError
01:04:26.192 E CameraViewModel: Caused by: java.lang.IllegalStateException: no caller found on the stack for: s7.c
01:04:26.192 E CameraViewModel: 	at s7.c.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:73)
01:04:26.192 E CameraViewModel: 	at com.google.mediapipe.framework.Graph.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
```
