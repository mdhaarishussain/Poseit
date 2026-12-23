# Design

Poseit shows you a person doing a pose and helps you copy it. Everything on screen serves one of three moments:

1. **Choose** a pose by looking at pictures of people.
2. **Copy** it in front of the camera, with that picture still in view and one correction at a time.
3. **Keep** the photo.

If something on a screen helps none of the three, it goes behind a menu or away.

## Base: Material 3 Expressive

Plain Material 3 components with Poseit's colours and type (`ui/theme`). Don't draw your own button, chip, sheet, slider,
list or bar, and don't restyle a Material one beyond its own parameters. No gradients, glass, borders around everything,
shadows for decoration, badges, stats or icons that do nothing.

| | |
|---|---|
| Colour | `MaterialTheme.colorScheme` only. One strong colour, coral (`primary`), for the one main action of a screen and what is selected. Pictures bring the rest. `PoseitTheme.extra.success` (green) means "you match" and nothing else. |
| Type | `MaterialTheme.typography`, Google Sans Flex. Screen titles headline or title large, card names title medium, reading text body large. Nothing smaller than body small. |
| Shape | `MaterialTheme.shapes`: pictures in grids `large`, the big picture of a page and the camera preview `extraLarge`. |
| Motion | `MaterialTheme.motionScheme` specs for anything that moves in place; no endless animations except a running countdown. |
| Space | 16dp screen edges, 12dp between cards, 32dp between sections (`Dimens`); everything else multiples of 4. |
| Touch | At least 48dp for anything you tap; the main action 56dp or taller, at the bottom, within reach of a thumb. |
| Light and dark | Both, following the phone. The camera and the photo viewer are always dark (`PoseitDarkTheme`). |

Shared parts are in `ui/components`: `PoseImage` (the picture of a pose), `PoseCard`, `SectionTitle`, `EmptyState`,
`Loading`, `BackButton`, `FavoriteButton`, `Sym` with `PoseitIcons`, `MainNavBar`. Look there first.

## Pictures of people

Every built-in pose has a picture of a person doing it (`PoseSamples`, `assets/pose_samples`). It is rendered from the
pose itself, so it shows exactly what the camera checks. It leads everywhere: library, pose page, camera. The drawn
figure is only the fallback for a pose the user drew. 34 poses also have a real photo with its credit
(`docs/POSE_PHOTOS.md`); it is the second picture of the pose page.

Pictures are large, 3:4, uncropped where there is room, and nothing is written on them.

## Words

Short, plain and friendly; sentence case; no exclamation marks; British spelling. Say what to do ("Raise your left
hand"), not what is wrong. "Left" and "right" are always the person's own. Never mention landmarks, skeletons, models or
scores to the user; "match" is fine. A button says what happens: "Try this pose", "Keep", "Retake".

## Screens

**First launch** One screen: three pictures of people posing, "Copy a pose. Get the shot.", one line on how it works,
"Choose a pose". Camera access is asked for when the camera first opens, not here.

**Poses** (home) Large title, search and settings in the top bar. A big carousel of a few poses for today (easy ones for a
new user), a small row of the ones used recently from the third on (not on a short phone), a row of category chips that
stays at the top, then the two-column grid of pictures; wide ones take both columns. Filters for people, place and mood
sit behind one filter button; a search ignores them and the category. Floating camera button, an icon as soon as the list
moves. It never lies on the chips or a heart, which is why the hearts are at the start of the pictures.

**Saved** Your favourites and your own poses (two tabs or sections), and the ways to add your own: from a photo, or
drawn.

**Photos** The photos taken with Poseit, a dense grid by day; tap for the viewer (zoom, share, delete).

**Pose page** The picture, as large as fits, edge to edge at the top (a wide one as a card, any on a short phone whole on a
panel, so that nobody loses head or feet); swipe for the real photo. Name, one sentence, "How to do it" as numbered steps, "Where
to put the phone" (height, distance, orientation) with icons, a few poses like it. "Try this pose" stays at the bottom.
Flip and save on the picture; edit, copy and delete in the menu.

**Camera** Dark. The 3:4 preview fills the width with rounded corners. Top left of it, the sample picture, small; tap to
enlarge it with the steps. Over the person, the pose's outline, which follows them and fits their size. One correction
at a time in large type on a solid pill, readable from three metres, spoken too; it stands below the preview, in the
place of the pose strip, so it never covers the body. The wrong arm or leg is highlighted, with an arrow to where it goes.
The ring round the shutter fills as you match, turns green, counts down and takes the photo. Below: poses to swipe
through, the last photo, switch camera. Flash, timer and "More" at the top; everything else is in the "More" sheet.
Drag or pinch the outline and it stays there, until "Fit to me". After the shot: the photo, "Keep", "Retake", share; if
nobody touches it, it is kept, since the person may be standing three metres away.

**Create from photo, editor, settings** Ordinary Material screens: one job each, the main action at the bottom.

## Copying from others

Material 3 wins. BoardUI (React, MIT) and other kits are for ideas only; nothing is copied from them, so they need no
licence notice. If you ever do translate a component closely, add its licence to `assets/licenses`.

## Checking your work

`app/src/test/java/com/poseit/app/shots` draws screens on the JVM at the size of a Samsung Galaxy M32 (360 x 800 dp).
Look at the pictures, light and dark, with the largest font size too, and ask: would someone who has never seen the app
know what to do within two seconds? `tools/device-lab` runs the real app on an emulator whose camera sees a person.
