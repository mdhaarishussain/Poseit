## shutter: 8 of 8 steps passed, 0 failed

API 35, 720x1600, 90 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Home | pass |  | 02-home.jpg |
| 3 | Camera | pass |  | 03-camera.jpg |
| 4 | The camera shows a picture | pass | brightness 185, change 16.83 | 04-the-camera-shows-a-picture.jpg |
| 5 | Shutter | pass | photos on the phone: 1 | 05-shutter.jpg |
| 6 | Shutter again | pass | photos on the phone: 2 | 06-shutter-again.jpg |
| 7 | The photo | pass | 1280x960, exif turn 6, 400 KB | 07-the-photo.jpg |
| 8 | Front camera | pass | brightness 113, change 5.74 | 08-front-camera.jpg |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x25dp (first in 02-home)

Errors in the log:

```
01:06:52.304 E com.poseit.app: Not starting debugger since process cannot load the jdwp agent.
01:07:08.442 W PoseDetector: GPU delegate unavailable, using CPU
01:07:08.442 W PoseDetector: java.lang.ExceptionInInitializerError
01:07:08.442 W PoseDetector: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:16)
01:07:08.442 W PoseDetector: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:139)
01:07:08.442 W PoseDetector: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)
01:07:08.442 W PoseDetector: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:141)
01:07:08.442 W PoseDetector: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
01:07:08.442 W PoseDetector: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
01:07:08.442 W PoseDetector: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)
01:07:08.442 W PoseDetector: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
01:07:08.442 W PoseDetector: Caused by: java.lang.IllegalStateException: no caller found on the stack for: s7.c
01:07:08.442 W PoseDetector: 	at s7.c.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:73)
01:07:08.442 W PoseDetector: 	at com.google.mediapipe.framework.Graph.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
01:07:08.442 W PoseDetector: 	... 8 more
01:07:08.448 E CameraViewModel: Pose detector could not be created
01:07:08.448 E CameraViewModel: java.lang.IllegalStateException: Pose detection isn't supported on this device
01:07:08.448 E CameraViewModel: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:180)   (x3)
01:07:08.448 E CameraViewModel: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
01:07:08.448 E CameraViewModel: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
01:07:08.448 E CameraViewModel: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)
01:07:08.448 E CameraViewModel: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
01:07:08.448 E CameraViewModel: Caused by: java.lang.NoClassDefFoundError: com.google.mediapipe.framework.Graph
01:07:08.448 E CameraViewModel: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:16)   (x2)
01:07:08.448 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:139)   (x2)
01:07:08.448 E CameraViewModel: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)   (x2)
01:07:08.448 E CameraViewModel: 	... 4 more   (x3)
01:07:08.448 E CameraViewModel: Caused by: java.lang.ExceptionInInitializerError
01:07:08.448 E CameraViewModel: Caused by: java.lang.IllegalStateException: no caller found on the stack for: s7.c
01:07:08.448 E CameraViewModel: 	at s7.c.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:73)
01:07:08.448 E CameraViewModel: 	at com.google.mediapipe.framework.Graph.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
```
