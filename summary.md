## 1.2.0 kept: 19 of 20 steps passed, 1 failed

API 34, 720x1600, 257 s

In the camera (frame times in ms):

| Time | Memory MB | Java | Native | Graphics | CPU % | Frames | Slow % | 50th | 90th | 95th | 99th |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 20 s | 246 | 11 | 122 | 0 | 155 | 296 | 100.00 | 69 | 85 | 97 | 133 |
| 39 s | 247 | 12 | 122 | 0 | 170 | 299 | 100.00 | 69 | 85 | 89 | 117 |
| 59 s | 243 | 7 | 122 | 0 | 168 | 296 | 100.00 | 69 | 85 | 93 | 113 |
| 78 s | 240 | 6 | 121 | 0 | 164 | 283 | 100.00 | 77 | 125 | 150 | 150 |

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
| 12 | The camera shows a picture | pass | brightness 187, change 21.49 | 12-the-camera-shows-a-picture.png |
| 13 | Body tracking runs | pass | Nobody detected yet | 13-body-tracking-runs.png |
| 14 | It takes the photo by itself | **FAIL** | no photo within 60 s; said: Pose detection stalled. Trying again. | 14-it-takes-the-photo-by-itself.png |
| 15 | Shutter | pass | photos on the phone: 1 | 15-shutter.png |
| 16 | Shutter again | pass | photos on the phone: 2 | 16-shutter-again.png |
| 17 | The photo | pass | 1280x960, exif turn 6, 399 KB | 17-the-photo.png |
| 18 | Quick settings | pass |  | 18-quick-settings.png |
| 19 | Back on the pose page | pass |  | 19-back-on-the-pose-page.png |
| 20 | Settings | pass |  | 20-settings.png |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x1dp (first in 06-home)
- small: Photo of a person in the Collar touch pose. Photo credit: Mixkit 8x48dp (first in 07-home-further-down)

Errors in the log:

```
01:04:04.844 E com.poseit.app: Not starting debugger since process cannot load the jdwp agent.
01:04:46.880 E native  : E0000 00:00:1797987886.879518    3739 calculator_graph.cc:954] INTERNAL: CalculatorGraph::Run() failed: 
01:04:46.880 E native  : Calculator::Open() for node "mediapipe_tasks_vision_pose_landmarker_poselandmarkergraph__mediapipe_tasks_vision_pose_detector_posedetectorgraph__mediapipe_tasks_core_inferencesubgraph__inferencecalculator__mediapipe_tasks_vision_pose_l
01:04:46.881 W PoseDetector: GPU delegate unavailable, using CPU
01:04:46.881 W PoseDetector: com.google.mediapipe.framework.MediaPipeException: internal: CalculatorGraph::Run() failed: 
01:04:46.881 W PoseDetector: Calculator::Open() for node "mediapipe_tasks_vision_pose_landmarker_poselandmarkergraph__mediapipe_tasks_vision_pose_detector_posedetectorgraph__mediapipe_tasks_core_inferencesubgraph__inferencecalculator__mediapipe_tasks_vision_po
01:04:46.881 W PoseDetector: 	at com.google.mediapipe.framework.Graph.nativeWaitUntilGraphIdle(Native Method)
01:04:46.881 W PoseDetector: 	at com.google.mediapipe.framework.Graph.waitUntilGraphIdle(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:20)
01:04:46.881 W PoseDetector: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:61)
01:04:46.881 W PoseDetector: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:139)
01:04:46.881 W PoseDetector: 	at b8.j.b(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:90)
01:04:46.881 W PoseDetector: 	at b8.j.<init>(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:141)
01:04:46.881 W PoseDetector: 	at c2.b5.p(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:638)
01:04:46.881 W PoseDetector: 	at f9.a.h(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:9)
01:04:46.881 W PoseDetector: 	at aa.i0.run(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:115)
01:04:46.881 W PoseDetector: 	at ha.a.run(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:118)
01:04:47.575 E FrameTracker: force finish cuj, time out: J<IME_INSETS_ANIMATION::1@1@com.poseit.app>
01:04:51.998 W PoseDetector: Live pose detection stopped producing results; restarting it   (x4)
01:04:58.466 E PoseDetector: Pose detection restarted   (x4)
01:04:58.466 E PoseDetector: java.lang.IllegalStateException: no results for a few seconds   (x4)
01:04:58.466 E PoseDetector: 	at b8.j.g(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:80)   (x4)
01:04:58.466 E PoseDetector: 	at b8.j.c(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:149)   (x4)
01:04:58.466 E PoseDetector: 	at b6.m.j(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:2234)   (x4)
01:04:58.466 E PoseDetector: 	at a4.a.d(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:83)   (x4)
01:04:58.466 E PoseDetector: 	at c.b.d(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:5)   (x4)
01:04:58.466 E PoseDetector: 	at y.f0.run(r8-map-id-3f677473f9f50fd9934c5f1306e5ed65b3663b8448540c4dd0481807b407f5e3:65)   (x4)
01:04:58.466 E PoseDetector: 	at java.util.concurrent.ThreadPoolExecutor.runWorker(ThreadPoolExecutor.java:1145)   (x4)
01:04:58.466 E PoseDetector: 	at java.util.concurrent.ThreadPoolExecutor$Worker.run(ThreadPoolExecutor.java:644)   (x4)
01:04:58.466 E PoseDetector: 	at java.lang.Thread.run(Thread.java:1012)   (x4)
01:04:58.508 W CameraViewModel: Detector error: Pose detection restarted: no results for a few seconds   (x4)
```
