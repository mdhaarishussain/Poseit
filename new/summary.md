## new slow: 12 of 12 steps passed, 0 failed

API 34, 720x1600, 148 s

In the camera (frame times in ms):

| Time | Memory MB | Java | Native | Graphics | CPU % | Frames | Slow % | 50th | 90th | 95th | 99th |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 20 s | 159 | 10 | 115 | 0 | 125 | 230 | 99.57 | 105 | 200 | 200 | 300 |
| 40 s | 156 | 10 | 112 | 0 | 119 | 224 | 100.00 | 97 | 150 | 150 | 200 |
| 60 s | 150 | 8 | 109 | 0 | 119 | 232 | 100.00 | 101 | 150 | 150 | 200 |

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | Search opens | pass |  | 03-search-opens.jpg |
| 4 | Search finds the pose | pass |  | 04-search-finds-the-pose.jpg |
| 5 | Pose page | pass |  | 05-pose-page.jpg |
| 6 | To the camera | pass |  | 06-to-the-camera.jpg |
| 7 | The camera shows a picture | pass | brightness 176, change 2.67 | 07-the-camera-shows-a-picture.jpg |
| 8 | Memory stays level | pass | 159 MB at first, 150 MB at the end | 08-memory-stays-level.jpg |
| 9 | Still live after three minutes | pass | brightness 177, change 5.46 | 09-still-live-after-three-minutes.jpg |
| 10 | Photos were taken | pass | photos on the phone: 18 | 10-photos-were-taken.jpg |
| 11 | Out and in ten times | pass | 151 MB before, 151 MB after | 11-out-and-in-ten-times.jpg |
| 12 | Still live | pass | brightness 177, change 2.41 | 12-still-live.jpg |

Controls that are hard to hit or have no words:

- no words: control at (562, 1336) (first in 02-poses)
- no words: control at (190, 1063) (first in 03-search-opens)
- no words: control at (530, 1087) (first in 03-search-opens)

Errors in the log:

```
02:56:21.185 E com.poseit.app: Not starting debugger since process cannot load the jdwp agent.
02:56:39.131 E FrameTracker: force finish cuj, time out: J<IME_INSETS_ANIMATION::0@1@com.poseit.app>   (x2)
```
