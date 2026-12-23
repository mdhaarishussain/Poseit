## 1.2.0 slow: 20 of 20 steps passed, 0 failed

API 34, 720x1600, 272 s

In the camera (frame times in ms):

| Time | Memory MB | Java | Native | Graphics | CPU % | Frames | Slow % | 50th | 90th | 95th | 99th |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 20 s | 152 | 14 | 103 | 0 | 96 | 113 | 100.00 | 300 | 350 | 400 | 400 |
| 41 s | 147 | 8 | 104 | 0 | 110 | 127 | 100.00 | 150 | 300 | 350 | 350 |
| 61 s | 147 | 8 | 105 | 0 | 123 | 126 | 100.00 | 250 | 300 | 350 | 350 |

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
| 12 | The camera shows a picture | pass | brightness 182, change 24.01 | 12-the-camera-shows-a-picture.png |
| 13 | Body tracking runs | pass | Pose match 85 percent | 13-body-tracking-runs.png |
| 14 | It takes the photo by itself | pass | photo after 9 s; said: Perfect. Hold it | 14-it-takes-the-photo-by-itself.png |
| 15 | Shutter | pass | photos on the phone: 6 | 15-shutter.png |
| 16 | Shutter again | pass | photos on the phone: 9 | 16-shutter-again.png |
| 17 | The photo | pass | 1280x960, exif turn 6, 383 KB | 17-the-photo.png |
| 18 | Quick settings | pass |  | 18-quick-settings.png |
| 19 | Back on the pose page | pass |  | 19-back-on-the-pose-page.png |
| 20 | Settings | pass |  | 20-settings.png |

Controls that are hard to hit or have no words:

- small: Photo of a person in the Hand on hip pose. Photo credit: Mixkit 48x25dp (first in 06-home)

Errors in the log:

```
02:51:42.340 E com.poseit.app: Not starting debugger since process cannot load the jdwp agent.
02:52:30.405 E FrameTracker: force finish cuj, time out: J<IME_INSETS_ANIMATION::0@1@com.poseit.app>   (x2)
02:52:40.217 E native  : E0000 00:00:1797994360.217306    6125 calculator_graph.cc:959] INTERNAL: CalculatorGraph::Run() failed: 
02:52:40.217 E native  : Calculator::Open() for node "mediapipe_tasks_vision_pose_landmarker_poselandmarkergraph__mediapipe_tasks_vision_pose_detector_posedetectorgraph__mediapipe_tasks_core_inferencesubgraph__inferencecalculator__mediapipe_tasks_vision_pose_l
02:52:40.217 E native  : === Source Location Trace: === 
02:52:40.217 E native  : third_party/tensorflow/lite/delegates/gpu/gl/api2.cc:710   (x2)
02:52:40.217 E native  : third_party/mediapipe/util/tflite/tflite_gpu_runner.cc:245   (x2)
02:52:40.217 E native  : third_party/mediapipe/calculators/tensor/inference_calculator_gl_advanced.cc:294   (x3)
02:52:40.217 E native  : third_party/mediapipe/framework/calculator_node.cc:603
02:52:40.218 W PoseDetector: GPU delegate unavailable, using CPU
02:52:40.218 W PoseDetector: com.google.mediapipe.framework.MediaPipeException: internal: CalculatorGraph::Run() failed: 
02:52:40.218 W PoseDetector: Calculator::Open() for node "mediapipe_tasks_vision_pose_landmarker_poselandmarkergraph__mediapipe_tasks_vision_pose_detector_posedetectorgraph__mediapipe_tasks_core_inferencesubgraph__inferencecalculator__mediapipe_tasks_vision_po
02:52:40.218 W PoseDetector: 	at com.google.mediapipe.framework.Graph.nativeWaitUntilGraphIdle(Native Method)
02:52:40.218 W PoseDetector: 	at com.google.mediapipe.framework.Graph.waitUntilGraphIdle(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:20)
02:52:40.218 W PoseDetector: 	at com.google.mediapipe.tasks.core.TaskRunner.create(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:61)
02:52:40.218 W PoseDetector: 	at com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker.createFromOptions(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:139)
02:52:40.218 W PoseDetector: 	at b8.j.b(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:90)
02:52:40.218 W PoseDetector: 	at b8.j.<init>(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:141)
02:52:40.218 W PoseDetector: 	at c2.b5.p(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:638)
02:52:40.218 W PoseDetector: 	at f9.a.h(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:9)
02:52:40.218 W PoseDetector: 	at aa.i0.run(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:115)
02:52:40.218 W PoseDetector: 	at ha.a.run(r8-map-id-32ce11f31cd1dacf5bd3c77f423c6a110db0f5353da51335e6bb274fd3ea7c66:118)
```
