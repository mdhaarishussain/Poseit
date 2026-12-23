## ARM, MediaPipe 0.10.29: 14 of 14 steps passed, 0 failed

API 34, 720x1600, 105 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | Search opens | pass |  | 03-search-opens.jpg |
| 4 | Search finds the pose | pass |  | 04-search-finds-the-pose.jpg |
| 5 | Pose page | pass |  | 05-pose-page.jpg |
| 6 | To the camera | pass |  | 06-to-the-camera.jpg |
| 7 | The camera shows a picture | pass | brightness 168, change 40.29, but only after 7 s | 07-the-camera-shows-a-picture.jpg |
| 8 | Body tracking started | pass | I native  : I0000 00:00:1797993605.640571    6752 gl_context_egl.cc:86] Successfully initialized EGL. Major : 1 Minor: 4 | 08-body-tracking-started.jpg |
| 9 | It follows the person | pass | Hold still, after 9 s | 09-it-follows-the-person.jpg |
| 10 | Shutter | pass | photos on the phone: 2 | 10-shutter.jpg |
| 11 | The photo | pass | 1280x960, exif turn 6, 155 KB | 11-the-photo.jpg |
| 12 | Front camera | pass | brightness 92, change 36.56 | 12-front-camera.jpg |
| 13 | Leave the camera | pass |  | 13-leave-the-camera.jpg |
| 14 | It finds the person in a photo | pass | found the person in the photo after 8 s | 14-it-finds-the-person-in-a-photo.jpg |

Controls that are hard to hit or have no words:

- no words: control at (562, 1336) (first in 02-poses)
- no words: control at (190, 1063) (first in 03-search-opens)
- no words: control at (530, 1087) (first in 03-search-opens)

Errors in the log:

```
02:39:42.533 E com.poseit.app: Not starting debugger since process cannot load the jdwp agent.
02:40:00.606 E FrameTracker: force finish cuj, time out: J<IME_INSETS_ANIMATION::0@1@com.poseit.app>   (x2)
02:40:16.866 E CameraViewModel: No pose result for 6044 ms, starting the detector again
02:40:16.919 E CameraViewModel: Still no pose result after a restart   (x7)
```
