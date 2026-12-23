## shutter: 4 of 8 steps passed, 4 failed

API 31, 720x1600, 72 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Home | pass |  | 02-home.jpg |
| 3 | Camera | pass |  | 03-camera.jpg |
| 4 | The camera shows a picture | **FAIL** | no live picture (brightness 188, change 0.0) | 04-the-camera-shows-a-picture.jpg |
| 5 | Shutter | **FAIL** | photos on the phone: 0 before, 0 after | 05-shutter.jpg |
| 6 | Shutter again | **FAIL** | photos on the phone: 0 before, 0 after | 06-shutter-again.jpg |
| 7 | The photo | **FAIL** | no photo to look at | 07-the-photo.jpg |
| 8 | Front camera | pass | brightness 110, change 3.74 | 08-front-camera.jpg |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x1dp (first in 02-home)

Errors in the log:

```
01:03:31.048 W PoseDetector: GPU delegate unavailable, using CPU
01:03:31.048 W PoseDetector: java.lang.ExceptionInInitializerError
01:03:31.048 W PoseDetector: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:16)
01:03:31.048 W PoseDetector: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:139)
01:03:31.048 W PoseDetector: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)
01:03:31.048 W PoseDetector: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:141)
01:03:31.048 W PoseDetector: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
01:03:31.048 W PoseDetector: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
01:03:31.048 W PoseDetector: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)
01:03:31.048 W PoseDetector: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
01:03:31.048 W PoseDetector: Caused by: java.lang.IllegalStateException: no caller found on the stack for: s7.c
01:03:31.048 W PoseDetector: 	at s7.c.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:73)
01:03:31.048 W PoseDetector: 	at com.google.mediapipe.framework.Graph.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
01:03:31.048 W PoseDetector: 	... 8 more
01:03:31.050 E CameraViewModel: Pose detector could not be created
01:03:31.050 E CameraViewModel: java.lang.IllegalStateException: Pose detection isn't supported on this device
01:03:31.050 E CameraViewModel: 	at i8.i.<init>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:180)   (x3)
01:03:31.050 E CameraViewModel: 	at c2.b5.p(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:150)
01:03:31.050 E CameraViewModel: 	at m9.a.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)   (x2)
01:03:31.050 E CameraViewModel: 	at ha.g0.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:115)   (x2)
01:03:31.050 E CameraViewModel: 	at oa.a.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:118)
01:03:31.050 E CameraViewModel: Caused by: java.lang.NoClassDefFoundError: com.google.mediapipe.framework.Graph
01:03:31.050 E CameraViewModel: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:16)   (x2)
01:03:31.050 E CameraViewModel: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:139)   (x2)
01:03:31.050 E CameraViewModel: 	at i8.i.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:90)   (x2)
01:03:31.050 E CameraViewModel: 	... 4 more   (x3)
01:03:31.050 E CameraViewModel: Caused by: java.lang.ExceptionInInitializerError
01:03:31.050 E CameraViewModel: Caused by: java.lang.IllegalStateException: no caller found on the stack for: s7.c
01:03:31.050 E CameraViewModel: 	at s7.c.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:73)
01:03:31.050 E CameraViewModel: 	at com.google.mediapipe.framework.Graph.<clinit>(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
01:03:49.599 E CameraCaptureSession: Session 0: Exception while stopping repeating: 
01:03:49.599 E CameraCaptureSession: android.hardware.camera2.CameraAccessException: CAMERA_ERROR (3): The camera device has encountered a serious error
01:03:49.599 E CameraCaptureSession: 	at android.hardware.camera2.impl.CameraDeviceImpl.checkIfCameraClosedOrInError(CameraDeviceImpl.java:2350)
01:03:49.599 E CameraCaptureSession: 	at android.hardware.camera2.impl.CameraDeviceImpl.stopRepeating(CameraDeviceImpl.java:1277)
01:03:49.599 E CameraCaptureSession: 	at android.hardware.camera2.impl.CameraCaptureSessionImpl.close(CameraCaptureSessionImpl.java:579)
01:03:49.599 E CameraCaptureSession: 	at android.hardware.camera2.impl.CameraCaptureSessionImpl$2.onDisconnected(CameraCaptureSessionImpl.java:790)
01:03:49.599 E CameraCaptureSession: 	at android.hardware.camera2.impl.CameraDeviceImpl$7.run(CameraDeviceImpl.java:259)
01:03:49.599 E CameraCaptureSession: 	at c0.c.a(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:76)
01:03:49.599 E CameraCaptureSession: 	at c0.c.run(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:282)
01:03:49.599 E CameraCaptureSession: 	at java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1167)
01:03:49.599 E CameraCaptureSession: 	at java.util.concurrent.ThreadPoolExecutor$Worker.run(ThreadPoolExecutor.java:641)
01:03:49.599 E CameraCaptureSession: 	at java.lang.Thread.run(Thread.java:920)
01:04:20.995 E PoseCamera: Photo capture failed
01:04:20.995 E PoseCamera: y.o0: Camera is closed.
01:04:20.995 E PoseCamera: 	at z.p.b(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:9)
01:04:20.995 E PoseCamera: 	at y.n0.w(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:13)
01:04:20.995 E PoseCamera: 	at y.m1.z(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:1)
01:04:20.995 E PoseCamera: 	at e0.g.A(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:316)
01:04:20.995 E PoseCamera: 	at e0.g.y(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:21)
01:04:20.995 E PoseCamera: 	at a0.f.C(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a87b639bc4c23a57bb4f7d1e8:65)
01:04:20.995 E PoseCamera: 	at n0.d.f(r8-map-id-682061761bdb7ea8d575d7cd7dcc268e482c892a```
