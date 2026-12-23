## denied: 13 of 13 steps passed, 0 failed

API 34, 720x1600, 66 s

| | Step | Result | Note | Picture |
|---|---|---|---|---|
| 1 | First launch | pass |  | 01-first-launch.jpg |
| 2 | Poses | pass |  | 02-poses.jpg |
| 3 | Search opens | pass |  | 03-search-opens.jpg |
| 4 | Search finds the pose | pass |  | 04-search-finds-the-pose.jpg |
| 5 | Pose page | pass |  | 05-pose-page.jpg |
| 6 | Try this pose | pass |  | 06-try-this-pose.jpg |
| 7 | Refuse the camera | pass |  | 07-refuse-the-camera.jpg |
| 8 | Refuse it again | pass |  | 08-refuse-it-again.jpg |
| 9 | For good: the way to the phone's settings | pass | com.android.settings/.homepage.DeepLinkHomepageActivity | 09-for-good-the-way-to-the-phone-s-settings.jpg |
| 10 | Allowed there, back in the app | pass |  | 10-allowed-there-back-in-the-app.jpg |
| 11 | The camera shows a picture | pass | brightness 177, change 2.99 | 11-the-camera-shows-a-picture.jpg |
| 12 | It takes the photo by itself | pass | photo after 7 s; said: Hold still; Hand on hip | 12-it-takes-the-photo-by-itself.jpg |
| 13 | Taken away while in the background | pass |  | 13-taken-away-while-in-the-background.jpg |

Controls that are hard to hit or have no words:

- no words: control at (562, 1336) (first in 02-poses)

Errors in the log:

```
02:48:18.010 E com.poseit.app: Not starting debugger since process cannot load the jdwp agent.   (x2)
02:48:38.041 E FrameTracker: force finish cuj, time out: J<IME_INSETS_ANIMATION::0@1@com.poseit.app>   (x2)
```
