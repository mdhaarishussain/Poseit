## 1.2.0 baseline: 16 of 20 steps passed, 4 failed

API 34, 720x1600, 524 s

In the camera (frame times in ms):

| Time | Memory MB | Java | Native | Graphics | CPU % | Frames | Slow % | 50th | 90th | 95th | 99th |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 23 s | 138 | 7 | 98 | 0 | 11 | 49 | 95.92 | 500 | 900 | 1200 | 1400 |
| 49 s | 136 | 7 | 95 | 0 | 18 | 61 | 91.80 | 450 | 850 | 900 | 1150 |
| 74 s | 139 | 10 | 96 | 0 | 16 | 61 | 95.08 | 450 | 950 | 1000 | 1250 |

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.png |
| 2 | Introduction 2 | pass |  | 02-introduction-2.png |
| 3 | Introduction 3 | pass |  | 03-introduction-3.png |
| 4 | Introduction 4 | pass |  | 04-introduction-4.png |
| 5 | Asks for the camera | pass |  | 05-asks-for-the-camera.png |
| 6 | Home | pass |  | 06-home.png |
| 7 | Home, further down | pass |  | 07-home-further-down.png |
| 8 | Search | **FAIL** | "Search poses" is not on the screen | 08-search.png |
| 9 | Pose page | **FAIL** | "=Hand on hip" is not on the screen | 09-pose-page.png |
| 10 | Pose page, further down | pass |  | 10-pose-page-further-down.png |
| 11 | Try this pose | pass |  | 11-try-this-pose.png |
| 12 | The camera shows a picture | pass | brightness 197, change 1.71 | 12-the-camera-shows-a-picture.png |
| 13 | Body tracking runs | pass | Pose match 35 percent | 13-body-tracking-runs.png |
| 14 | It takes the photo by itself | **FAIL** | no photo within 60 s; said: Ask them to bend their left elbow more; They're backlit. Shoot with the light behind you | 14-it-takes-the-photo-by-itself.png |
| 15 | Shutter | pass | photos on the phone: 1 | 15-shutter.png |
| 16 | Shutter again | **FAIL** | photos on the phone: 1 before, 1 after | 16-shutter-again.png |
| 17 | The photo | pass | 1280x960, exif turn 6, 246 KB | 17-the-photo.png |
| 18 | Quick settings | pass |  | 18-quick-settings.png |
| 19 | Back on the pose page | pass |  | 19-back-on-the-pose-page.png |
| 20 | Settings | pass |  | 20-settings.png |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x1dp (first in 06-home)
- no words: control at (184, 1598) (first in 07-home-further-down)
- no words: control at (536, 1598) (first in 07-home-further-down)
- small: All 41x74dp (first in 11-try-this-pose)
- small: unnamed 23x74dp (first in 11-try-this-pose)
- no words: control at (145, 1293) (first in 11-try-this-pose)

Errors in the log:

```
01:17:06.806 E com.poseit.app: Not starting debugger since process cannot load the jdwp agent.
01:18:42.866 E native  : E0000 00:00:1797988722.866084    3751 calculator_graph.cc:959] INTERNAL: CalculatorGraph::Run() failed: 
01:18:42.866 E native  : Calculator::Open() for node "mediapipe_tasks_vision_pose_landmarker_poselandmarkergraph__mediapipe_tasks_vision_pose_detector_posedetectorgraph__mediapipe_tasks_core_inferencesubgraph__inferencecalculator__mediapipe_tasks_vision_pose_l
01:18:42.866 E native  : === Source Location Trace: === 
01:18:42.866 E native  : third_party/tensorflow/lite/delegates/gpu/gl/api2.cc:710   (x2)
01:18:42.866 E native  : third_party/mediapipe/util/tflite/tflite_gpu_runner.cc:245   (x2)
01:18:42.866 E native  : third_party/mediapipe/calculators/tensor/inference_calculator_gl_advanced.cc:294   (x3)
01:18:42.866 E native  : third_party/mediapipe/framework/calculator_node.cc:603
01:18:42.874 W PoseDetector: GPU delegate unavailable, using CPU
01:18:42.874 W PoseDetector: com.google.mediapipe.framework.MediaPipeException: internal: CalculatorGraph::Run() failed: 
01:18:42.874 W PoseDetector: Calculator::Open() for node "mediapipe_tasks_vision_pose_landmarker_poselandmarkergraph__mediapipe_tasks_vision_pose_detector_posedetectorgraph__mediapipe_tasks_core_inferencesubgraph__inferencecalculator__mediapipe_tasks_vision_po
01:18:42.874 W PoseDetector: 	at com.google.mediapipe.framework.Graph.nativeWaitUntilGraphIdle(Native Method)
01:18:42.874 W PoseDetector: 	at com.google.mediapipe.framework.Graph.waitUntilGraphIdle(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:20)
01:18:42.874 W PoseDetector: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:61)
01:18:42.874 W PoseDetector: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:139)
01:18:42.874 W PoseDetector: 	at b8.j.b(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:90)
01:18:42.874 W PoseDetector: 	at b8.j.<init>(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:141)
01:18:42.874 W PoseDetector: 	at c2.b5.p(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:638)
01:18:42.874 W PoseDetector: 	at f9.a.h(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:9)
01:18:42.874 W PoseDetector: 	at aa.i0.run(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:115)
01:18:42.874 W PoseDetector: 	at ha.a.run(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:118)
```
