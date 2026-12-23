"""Who is in each picture and what every arm and leg does: the hand-written half of the prompts.

"left" and "right" of a body are always the person's own; the edges of the picture are always called "left edge" and
"right edge". Written from the pose templates and checked against the rendered picture of each pose. build.py adds the
parts that can be measured (which side of the picture an arm is on, framing, camera height) and the common wording.
"""

T = {}
# plain places; every one stays calm so that the person is what you see
WARM = "a plain, seamless studio backdrop in warm beige, floor and wall in one tone"
CLAY = "a plain, seamless studio backdrop in soft clay pink, floor and wall in one tone"
SAGE = "a plain, seamless studio backdrop in pale grey-green, floor and wall in one tone"
SAND = "a plain, seamless studio backdrop in pale sandy yellow, floor and wall in one tone"
MIST = "a plain, seamless studio backdrop in light blue-grey, floor and wall in one tone"
PATH = "a quiet, level pavement of pale stone in front of a plain, light plaster wall, softly out of focus"
OFFICE = "a bright, tidy office, reduced to soft, blurred light shapes far behind"
HOME = "a plain, light wall in a room with soft daylight, slightly out of focus"

HIPS = "cut off by the bottom edge at the hips, just below the waistband; the legs are not in the picture"
KNEES = "cut off by the bottom edge just below the knees; the feet are not in the picture"


def person(who, wear, body, la, ra, ll, rl, head, **k):
    return dict(who=who, wear=wear, body=body, left_arm=la, right_arm=ra, left_leg=ll, right_leg=rl, head=head, **k)


def pose(pid, place, *people, objects=None, cut=None, note=None):
    T[pid] = dict(place=place, people=people, objects=objects, cut=cut, note=note)


# ------------------------------------------------------------------ standing
pose("stand_hand_on_hip", WARM, person("w07", "rust-orange T-shirt, dark blue straight jeans, white trainers",
    "standing, the whole body turned about 30 degrees toward the right edge, weight on the back leg, one hip gently pushed out",
    "hand on the waist, fingers to the front, elbow pointing out and back toward the right edge so that light shows between arm and body",
    "hangs down relaxed beside the thigh, elbow soft",
    "the back leg; straight, carries the weight, foot flat",
    "the front leg; knee relaxed and turned slightly inward, foot flat, a little closer to the left edge",
    "tilted very slightly, chin a touch down, looking into the lens with a small smile"))
pose("stand_hands_in_pockets", WARM, person("m03", "cream button-up shirt worn loose, dark green chinos, brown leather shoes",
    "standing at ease, the whole body turned about 20 degrees toward the left edge, weight on the back leg",
    "hand in the front trouser pocket up to the knuckles, thumb outside, elbow bent and pointing out toward the right edge",
    "hand in the front trouser pocket, elbow bent and pointing out toward the left edge",
    "the front leg; knee soft, foot flat, slightly further toward the right edge",
    "the back leg; straight, carries the weight, foot flat",
    "facing the camera, chin slightly down, relaxed smile"))
pose("stand_crossed_ankles", WARM, person("w16", "mustard long-sleeved knit top, beige straight trousers, white trainers",
    "standing tall, body turned only slightly toward the right edge, legs crossed at the ankles so the base is narrow, chest lifted",
    "reaches behind the back, hand in the back trouser pocket, elbow bent and pointing out toward the right edge",
    "hangs loosely beside the thigh, elbow soft",
    "stands straight behind the other leg, foot flat; at the ankles it is the one behind",
    "crosses IN FRONT of the left leg; its foot lands on the right-edge side of the left foot, toes toward the camera",
    "tilted slightly toward the right edge, looking into the lens, friendly"))
pose("stand_collar_touch", WARM, person("m19", "white open-collared shirt, dark green chinos, brown leather shoes",
    "standing, the whole body turned about 25 degrees toward the left edge, weight on the back leg",
    "elbow bent and pointing down and out toward the right edge, fingertips lightly pinching the shirt collar just below the neck",
    "hand in the front trouser pocket, elbow slightly bent",
    "the front leg; knee relaxed, foot flat",
    "the back leg; straight, carries the weight, foot flat",
    "facing the camera, chin slightly down, eyes looking just past the lens"))
pose("stand_look_away", WARM, person("w03", "white long-sleeved blouse, dark brown straight trousers, black loafers",
    "standing, body turned about 25 degrees toward the right edge, weight on the back leg, shoulders relaxed",
    "hangs straight down, relaxed, slightly away from the body",
    "elbow bent sharply and low, the hand at the front of the shoulder holding the strap of a shoulder bag",
    "the back leg; straight, carries the weight, foot flat",
    "the front leg; knee slightly bent and turned inward, foot flat",
    "turned fully to the side: a clean profile looking toward the right edge, calm face"),
    objects="a plain tan leather shoulder bag on the person's right shoulder; the bag hangs at the right hip, on the left-edge side")
pose("stand_arms_crossed", WARM, person("m12", "teal crew-neck T-shirt, light beige chinos, white trainers",
    "standing, the whole body turned about 30 degrees toward the left edge, arms loosely crossed at the lower chest, weight on the back leg",
    "folded across the chest ON TOP; its hand rests visibly on the right upper arm",
    "folded across underneath; its hand is tucked away behind the left arm",
    "the front leg; knee relaxed, foot flat, slightly further toward the right edge",
    "the back leg; straight, carries the weight, foot flat",
    "tilted slightly toward the right edge, soft warm smile at the camera"))
pose("stand_hand_in_hair", WARM, person("w19", "coral T-shirt, dark blue jeans, white trainers",
    "standing, body turned about 20 degrees toward the right edge, the hip on the right-edge side pushed out",
    "raised; elbow bent, high and out toward the right edge at eye level, fingers slid into the hair at the side of the head",
    "hangs relaxed, hand resting on the front of the thigh",
    "the back leg; straight, carries the weight, foot flat",
    "the front leg; knee relaxed and slightly inward, foot flat",
    "tilted toward the left edge, away from the raised arm, looking into the lens"))
pose("stand_over_shoulder", WARM, person("w14", "mustard long-sleeved top, light beige trousers with back pockets, white trainers",
    "standing with the BACK to the camera; we see the back of the top and the back pockets; the body is turned so that the chest points away from us and a little toward the right edge",
    "hangs down relaxed beside the hip",
    "hangs down relaxed, slightly away from the body",
    "straight, carries the weight, heel toward the camera",
    "knee slightly bent, foot flat",
    "turned back over the person's own right shoulder, face visible in three-quarter view on the right-edge side, chin near the shoulder, eyes to the lens"))
pose("stand_power_pose", WARM, person("w11", "teal fitted T-shirt, light beige trousers, white trainers",
    "standing square to the camera, feet planted clearly wider than the hips, chest lifted, shoulders back, perfectly balanced",
    "hand on the hip, elbow pointing straight out toward the right edge",
    "hand on the hip, elbow pointing straight out toward the left edge",
    "straight, set wide toward the right edge, foot flat, toes slightly out",
    "straight, set wide toward the left edge, foot flat, toes slightly out",
    "level, looking straight into the lens, confident"))
pose("stand_sunglasses", WARM, person("m14", "white long-sleeved shirt, dark green chinos, brown leather shoes",
    "standing, the whole body turned about 20 degrees toward the left edge, weight on the back leg",
    "raised; elbow bent and out toward the right edge at chest height, fingertips touching the temple arm of the sunglasses",
    "hand in the front trouser pocket, elbow slightly bent",
    "the front leg; knee relaxed, foot flat, slightly further toward the right edge",
    "the back leg; straight, carries the weight, foot flat",
    "facing the camera, tipped slightly down, cool half smile"),
    objects="plain dark sunglasses worn on the face")

# ------------------------------------------------------------------ sitting
pose("sit_crossed_legs", SAGE, person("w05", "rust-orange short-sleeved top, dark blue straight trousers, white slip-on shoes",
    "sitting on the front half of a chair, the whole body turned about 45 degrees toward the right edge, back straight, leaning very slightly forward",
    "elbow bent, hand lying lightly on top of the other hand on the upper knee",
    "reaches forward, hand resting on its own knee, which is the upper one",
    "the supporting leg; knee bent at a right angle, foot flat on the floor on the right-edge side",
    "crossed OVER the left leg at the knee, on top; its lower leg hangs down behind the left shin, back toward the chair, toes pointed, foot off the floor",
    "facing the camera, tilted slightly toward the left edge, warm smile"),
    objects="a simple wooden chair with thin dark metal legs; its backrest is on the left-edge side")
pose("sit_elbows_on_knees", SAGE, person("m06", "white open-collared shirt, dark green chinos, brown leather shoes",
    "sitting on the edge of a low block, seen from the side and facing the right edge, upper body leaning well forward, back long",
    "the far arm; elbow on the knee, forearm forward, hand loosely clasped with the other hand in front of the knees",
    "the near arm; elbow just above the knee, forearm reaching forward and down, hand loosely clasped with the other",
    "the far leg; knee at a right angle, foot flat",
    "the near leg; knee at a right angle, foot flat",
    "lifted and turned to the camera, open and attentive"),
    objects="a plain, pale square block as the seat, on the left-edge side")
pose("sit_one_knee_up", SAGE, person("m08", "teal T-shirt, light beige chinos, white trainers",
    "sitting on wide steps, the body turned about 60 degrees toward the right edge, relaxed",
    "the far arm; reaches back, hand flat on the step behind the hip, on the left-edge side",
    "the near arm; forearm draped over the raised near knee, hand hanging loosely in front of it",
    "the far leg; knee bent, foot flat on the lower step, further toward the right edge",
    "the near leg; its foot stands one step HIGHER than the other, so this knee is clearly raised",
    "turned to the camera, easy smile"),
    objects="three wide, plain steps of pale stone without a railing")
pose("sit_side_saddle", SAGE, person("w08", "mustard long-sleeved blouse, light beige straight trousers, white flat shoes",
    "sitting tall on a bench, shoulders turned to the camera, both knees pressed together and swung toward the right edge, both feet tucked back together",
    "elbow bent, hand lying on top of the other hand in the lap",
    "elbow bent, hand resting on the thigh in the lap, under the other hand",
    "knee tight against the other knee, pointing toward the right edge, foot beside the other foot",
    "knee tight against the other knee, pointing toward the right edge, foot tucked back under the bench",
    "facing the camera, chin slightly down, gentle smile"),
    objects="a simple wooden bench without a backrest, running across the picture")
pose("sit_steps_sideways", SAGE, person("w10", "rust-orange T-shirt, dark blue jeans, white trainers",
    "sitting sideways on one wide, low step, seen from the side; the back leans against a wall at the left edge and the legs run toward the right edge",
    "the far arm; hand on the step beside the hip, mostly hidden behind the body",
    "the near arm; forearm resting on the raised near knee, hand hanging loosely past it",
    "the far leg; stretched out LONG along the step toward the right edge, heel down, toes up",
    "the near leg; knee bent and raised, foot flat on the step",
    "turned to the camera, relaxed"),
    objects="a plain plaster wall at the left edge and one wide, pale stone step behind the person")
pose("sit_hug_knees", SAGE, person("w02", "mustard long-sleeved top, light beige trousers, white trainers",
    "sitting on the floor in a compact ball, body turned about 70 degrees toward the right edge, both knees pulled up to the chest",
    "the far arm; wrapped around the shins, hand holding the other wrist",
    "the near arm; wrapped around the front of the shins below the knees, forearm level",
    "the far leg; knee up high, foot flat on the floor close to the body",
    "the near leg; knee up high, foot flat on the floor close to the body",
    "chin above the knees, face turned toward the camera, eyes dreaming just past the lens toward the right edge"))
pose("sit_armchair_lounge", "a plain, light room corner with soft daylight", person("m10", "white open-collared shirt, dark green chinos, brown leather loafers",
    "lounging SIDEWAYS across an armchair: the back leans on the armrest at the left edge, the hips sink into the seat, both legs hang over the other armrest toward the right edge",
    "the far arm; hand resting flat on the stomach",
    "the near arm; raised, hand behind the head, elbow pointing up and back toward the left edge",
    "the far leg; knee bent over the armrest, foot hanging free",
    "the near leg; knee bent over the armrest, foot hanging free",
    "resting back in the hand, face turned to the camera, content smile"),
    objects="one deep, plain teal fabric armchair seen from the front")
pose("sit_chair_backwards", SAGE, person("m17", "teal crew-neck T-shirt, light beige chinos, white trainers",
    "sitting ASTRIDE a chair that is turned around: its backrest stands between the person and the camera; body square to the camera, leaning in slightly",
    "forearm folded flat along the top of the backrest, hand lying over the other forearm",
    "forearm folded flat along the top of the backrest, under or beside the other hand",
    "opened wide toward the right edge, knee bent, foot flat on the floor outside the chair leg",
    "opened wide toward the left edge, knee bent, foot flat on the floor outside the chair leg",
    "facing the camera, chin slightly down, friendly"),
    objects="a simple wooden chair with thin dark metal legs, seen from behind, in the middle of the picture")
pose("sit_ankle_on_knee", "a quiet park with blurred pale greens far behind and level ground", person("m04", "white open-collared shirt, dark green chinos, brown leather shoes",
    "sitting back on a park bench, body turned slightly toward the right edge, shoulders relaxed",
    "hangs down from the shoulder, hand resting on its own raised shin near the knee",
    "stretched out along the top of the backrest toward the left edge, elbow at shoulder height, forearm and hand hanging loosely over the front",
    "its ankle rests on the right knee; the knee points out toward the right edge, the shin is almost level",
    "knee bent at a right angle, foot flat on the ground below it",
    "facing the camera, easy smile"),
    objects="a wooden park bench with a slatted backrest, running across the whole width")
pose("sit_high_perch", SAGE, person("w06", "coral T-shirt, dark blue jeans, white trainers",
    "perched on the front edge of a high bar stool, body turned about 30 degrees toward the right edge, back straight",
    "reaches forward, hand resting on its own bent knee",
    "hangs straight down beside the hip, hand at the edge of the seat on the left-edge side",
    "knee bent, foot up on the rung of the stool, clear of the floor, toward the right edge",
    "stretched long down to the floor, ball of the foot touching the ground",
    "facing the camera, relaxed smile"),
    objects="a high wooden bar stool with thin dark metal legs and a foot rung")

# ------------------------------------------------------------------ leaning
pose("lean_shoulder_wall", "a plain, warm plaster wall seen edge-on at the left edge, plain background behind", person("m20", "teal T-shirt, light beige chinos, white trainers",
    "leaning with the right shoulder against a wall at the left edge; the feet stand away from the wall, so the body makes one long diagonal from bottom right to top left",
    "crossed over the chest ON TOP, hand resting on the right upper arm",
    "crossed underneath, hand tucked behind the left arm; this shoulder and elbow touch the wall",
    "the outer leg; knee slightly bent, heel light, close to the other foot",
    "straight, foot flat, carries the weight",
    "tilted slightly toward the right edge, looking at the camera, cool and friendly"))
pose("lean_foot_on_wall", "a plain, warm plaster wall directly behind the person, running diagonally", person("m16", "white shirt worn loose, dark green chinos, brown leather shoes",
    "leaning back with shoulders and back flat against the wall, body turned about 20 degrees toward the right edge",
    "hand in the front trouser pocket, thumb outside, elbow out toward the right edge",
    "hangs straight down beside the thigh, relaxed",
    "straight, foot flat on the floor, carries the weight",
    "knee bent forward, the sole of the foot pressed flat against the wall behind at about knee height",
    "turned slightly toward the left edge, looking just past the camera"))
pose("lean_hand_on_wall", "a plain, warm plaster wall seen edge-on at the right edge, plain background behind", person("w20", "coral short-sleeved top, dark blue straight jeans, white trainers",
    "standing at arm's length from a wall at the right edge and leaning gently toward it, body turned about 20 degrees toward the left edge",
    "stretched out to the wall with a bent elbow at shoulder height, palm flat on the wall at head height",
    "hand in the front trouser pocket, elbow bent toward the left edge",
    "straight, foot flat, next to the other foot",
    "straight, foot flat, slightly further toward the left edge",
    "facing the camera, soft smile"))
pose("lean_railing_forward", "an open viewpoint; behind the railing only soft, pale sky and a hazy, blurred horizon", person("w17", "mustard long-sleeved knit top, light beige trousers, white trainers",
    "leaning forward from the hips onto a railing, seen nearly from the side, body turned about 70 degrees toward the right edge",
    "the far arm; forearm resting on the rail, hand relaxed",
    "the near arm; forearm resting on the rail, reaching toward the right edge, hand relaxed",
    "the far leg; straight, foot flat, carries the weight",
    "the near leg; stepped back and crossed BEHIND the other, resting on its toes toward the left edge",
    "turned to the camera over the shoulder, bright smile"),
    objects="a dark metal railing at elbow height that runs from the lower left foreground up toward the right edge")
pose("lean_crossed_legs", "a plain, warm taupe plaster wall behind and to the left of the person, running diagonally", person("m02", "white open-collared shirt, dark green chinos, brown leather shoes",
    "leaning the upper back against the wall with the feet walked well forward toward the right edge, so the body is one straight, slanted line from top left to bottom right; body turned about 40 degrees toward the right edge",
    "hand in the front trouser pocket, mostly hidden behind the body",
    "hand in the front trouser pocket with the thumb outside, elbow bent back toward the wall",
    "straight, foot flat on the floor, the supporting leg",
    "crossed IN FRONT of the left leg at the ankle, resting on the toes, toes pointing down",
    "facing the camera, tilted slightly, laid-back look"))
pose("lean_door_frame", "a light, empty room seen softly through a wide white doorway", person("w12", "mustard long-sleeved top, light beige trousers, white trainers",
    "standing in an open doorway, leaning a little toward the frame at the left edge, hip pushed out toward the right edge",
    "hand on the hip, elbow pointing out toward the right edge",
    "stretched up high and out toward the left edge, palm flat on the door frame well above head height",
    "straight, foot flat, slightly further toward the right edge",
    "knee relaxed, weight on the ball of the foot",
    "facing the camera, chin level, confident smile"),
    objects="a plain white door frame: one post near the left edge, one near the right edge")
pose("lean_pole_swing", "a quiet, empty square with pale paving, everything behind softly blurred", person("w01", "coral T-shirt, dark blue jeans, white trainers",
    "swinging out from a pole at the left edge: the right hand holds on, the body leans away toward the right edge like an open star",
    "stretched out wide toward the right edge, a little above shoulder height, fingers open",
    "straight and stretched up toward the left edge, hand gripping the pole above head height",
    "kicked out wide toward the right edge, straight, foot off the ground, toes pointed",
    "straight, foot on the ground near the bottom of the pole, carries the weight",
    "tilted slightly toward the left edge, laughing at the camera"),
    objects="one plain, dark, round lamp post at the left edge, running out of the top of the picture")
pose("lean_table_edge", CLAY, person("m15", "teal crew-neck T-shirt, light beige chinos, white trainers",
    "half sitting against the edge of a table with straight, stretched legs that slant down toward the right edge; body turned about 40 degrees toward the right edge, upper body upright",
    "straight down behind the hip, hand holding the table edge, hidden behind the body",
    "straight down beside the hip, hand holding the table edge on the left-edge side",
    "stretched out straight toward the right edge, heel on the floor, toes up",
    "stretched out straight toward the right edge, heel on the floor, toes up, slightly nearer to the camera",
    "facing the camera, warm smile"),
    objects="a plain wooden table with thin dark metal legs behind the person")
pose("lean_railing_back", "an open roof terrace; behind the railing only soft, pale sky and a hazy, blurred horizon", person("m07", "white open-collared shirt, dark green chinos, brown leather shoes",
    "standing square to the camera with the back against a railing, chest open and lifted",
    "elbow propped back on the rail, forearm resting along it toward the right edge, hand hanging loosely in front of the rail",
    "elbow propped back on the rail, forearm resting along it toward the left edge, hand hanging loosely in front of the rail",
    "straight, foot flat, carries the weight",
    "knee relaxed, foot flat, feet about hip-width apart",
    "looking straight into the lens, open smile"),
    objects="a dark metal railing at waist height across the whole width, behind the person")

# ------------------------------------------------------------------ walking
pose("walk_toward_camera", PATH, person("w13", "coral short-sleeved top, dark blue straight trousers, white trainers",
    "walking toward the camera in mid-stride, body turned about 20 degrees toward the right edge",
    "swings loosely down and slightly back beside the hip, elbow soft",
    "swings forward, elbow slightly bent, hand in front of the thigh",
    "the front leg; straight, foot landing nearest to the camera, on the right-edge side",
    "the back leg; knee bent, heel lifted, pushing off the toes, on the left-edge side",
    "chin slightly down, eyes looking just past the lens, relaxed"))
pose("walk_across", PATH, person("m13", "white long-sleeved shirt, dark green chinos, brown leather shoes",
    "walking across the picture toward the right edge, seen from the side, in one long, relaxed stride",
    "the far arm; swings FORWARD toward the right edge, elbow soft",
    "the near arm; swings BACK toward the left edge, almost straight",
    "the far leg; stretched BACK toward the left edge, heel up, pushing off the toes",
    "the near leg; stretched FORWARD toward the right edge, heel landing, toes up",
    "turned to the camera, friendly"))
pose("walk_look_back", PATH, person("w04", "mustard long-sleeved top, light beige trousers with back pockets, white trainers",
    "walking AWAY from the camera; we see the back; glancing back in mid-step",
    "swings gently beside the hip",
    "elbow slightly bent, hand beside the hip, slightly away from the body",
    "straight, foot flat on the ground, carries the weight, nearest to the camera",
    "just leaving the ground: heel lifted so that the sole of the shoe is visible, a little toward the right edge",
    "turned over the person's own right shoulder into a profile toward the right edge, small smile"))
pose("walk_kerb_step", "a quiet street with a low, pale stone kerb running across the picture, everything behind softly blurred", person("m11", "teal T-shirt, light beige chinos, white trainers",
    "stepping DOWN from a kerb toward the camera, body turned about 25 degrees toward the right edge",
    "swings forward and out toward the right edge, elbow soft, hand at hip height",
    "hangs slightly back and out toward the left edge, almost straight",
    "still up ON the kerb behind, knee bent, foot higher in the picture than the other",
    "the front leg; reaches straight down to the road, ball of the foot landing first, closest to the camera",
    "looking ahead, just past the camera"),
    objects="one low, straight kerb; the person's left foot is on it and the right foot is on the road")
pose("walk_skip", PATH, person("w06", "coral T-shirt, dark blue jeans, white trainers",
    "skipping happily, body turned about 20 degrees toward the right edge, stretched tall at the top of the skip",
    "swings down and out toward the right edge, elbow soft, hand at hip height",
    "swings UP high toward the left edge, almost straight, hand well above the head",
    "knee lifted to hip height toward the right edge, lower leg hanging straight down, foot off the ground",
    "straight, standing on the toes, carries the weight",
    "lifted slightly, laughing"))
pose("walk_hat_hold", PATH, person("w18", "mustard long-sleeved blouse, light beige trousers, white flat shoes",
    "walking in a wide, easy stride, body turned about 30 degrees toward the left edge",
    "raised; hand flat on top of the hat, elbow bent high and out toward the right edge",
    "swings loosely straight down beside the thigh",
    "the back leg; stretched back toward the right edge, heel up, on the toes",
    "the front leg; stretched forward toward the left edge, heel landing, toes up",
    "tipped down and turned a little toward the left edge, small smile"),
    objects="a light straw hat with a plain brown band, worn on the head")
pose("walk_pockets", PATH, person("m05", "teal knitted polo shirt, light beige chinos, white trainers",
    "strolling slowly toward the camera, body turned about 25 degrees toward the right edge",
    "hand in the front trouser pocket, elbow bent out toward the right edge",
    "hand in the front trouser pocket with the thumb outside, elbow bent out toward the left edge",
    "the front leg; almost straight, foot flat, on the right-edge side",
    "the back leg; knee soft, heel lifting, stretched back toward the left edge",
    "tipped down, looking at the ground a few steps ahead toward the right edge, smiling to himself"))
pose("walk_twirl", PATH, person("w09", "mustard long-sleeved tunic to the hip, light beige trousers, white trainers",
    "spinning on the spot with both arms flung open, body turned about 30 degrees toward the right edge",
    "stretched out wide toward the right edge, rising a little above shoulder height, fingers open",
    "stretched out wide toward the left edge, at shoulder height, fingers open",
    "knee bent, foot kicked up BEHIND toward the left edge at knee height",
    "straight, foot on the ground, carries the whole weight",
    "tipped back a little, laughing"))
pose("walk_coffee_run", PATH, person("w15", "coral short-sleeved top, dark blue straight trousers, white trainers",
    "walking in an easy stride, body turned about 30 degrees toward the left edge",
    "swings forward across the body, elbow soft, hand in front of the hips",
    "elbow bent sharply, holding a paper coffee cup upright in front of the chest just below the chin",
    "the back leg; stretched back toward the right edge, heel up, on the toes",
    "the front leg; stretched forward toward the left edge, heel landing, toes up",
    "turned about 45 degrees toward the left edge, glancing down and to the side"),
    objects="one plain white paper coffee cup with a cardboard sleeve and no print")
pose("walk_jacket_shoulder", PATH, person("m19", "white open-collared shirt, dark green chinos, brown leather shoes",
    "walking slowly toward the camera, body turned about 20 degrees toward the right edge",
    "hand in the front trouser pocket, elbow bent out toward the right edge",
    "elbow bent sharply, hand at the front of the shoulder, fingers hooked into a jacket that hangs down behind the shoulder on the left-edge side",
    "the front leg; straight, foot flat, on the right-edge side",
    "the back leg; knee soft, heel lifting, stretched back toward the left edge",
    "turned about 50 degrees toward the right edge, slight smile"),
    objects="a plain navy jacket hanging over the right shoulder")

# ------------------------------------------------------------------ on the floor
pose("floor_street_squat", WARM, person("m14", "teal T-shirt, light beige loose chinos, white trainers",
    "in a very low, wide squat facing the camera, hips at knee height, back long",
    "forearm resting on the inside of the knee, hand hanging down loosely between the legs",
    "forearm resting on the inside of the knee, hand hanging down loosely between the legs",
    "knee bent deeply and opened wide toward the right edge, foot flat, set wide",
    "knee bent deeply and opened wide toward the left edge, foot flat, set wide",
    "level, looking straight into the lens"))
pose("floor_low_crouch", WARM, person("w11", "coral T-shirt, dark blue stretch jeans, white trainers",
    "crouching low on the balls of both feet, body turned about 70 degrees toward the right edge, hips almost on the heels",
    "the far arm; forearm resting on the far knee, hand hanging in front of the knees",
    "the near arm; forearm resting on the near knee, hand hanging down in front of the knees",
    "the far leg; bent completely, knee pointing toward the right edge beside the other knee, heel lifted",
    "the near leg; bent completely, knee pointing toward the right edge, heel lifted, only the ball of the foot on the floor",
    "turned to the camera, chin lifted, tilted slightly toward the left edge"))
pose("floor_one_knee", WARM, person("m09", "white long-sleeved shirt, dark green chinos, brown leather shoes",
    "kneeling on ONE knee, body turned about 55 degrees toward the right edge, back straight, chest open",
    "the far arm; elbow bent, hand hanging just past the raised knee",
    "the near arm; forearm lying across the raised knee, hand relaxed past it",
    "the far leg; this knee is ON THE FLOOR under the hip, its lower leg stretched back toward the left edge, toes tucked under",
    "the near leg; knee raised at a right angle toward the right edge, foot flat on the floor",
    "turned to the camera, steady and calm"))
pose("floor_cross_legged", WARM, person("w09", "mustard long-sleeved tunic, light beige trousers, white trainers",
    "sitting cross-legged on the floor facing the camera, very upright",
    "straight and relaxed, hand resting on the left knee",
    "straight and relaxed, hand resting on the right knee",
    "folded, knee low toward the right edge, foot tucked under the other shin, shin crossing behind",
    "folded, knee low toward the left edge, shin crossing in front, foot toward the right edge",
    "tilted very slightly toward the right edge, calm smile"))
pose("floor_side_lie", WARM, person("m01", "teal T-shirt, light beige chinos, white trainers",
    "lying on the LEFT side on the floor, facing the camera, stretched across the picture: head near the right edge, feet near the left edge, upper body propped up on one elbow",
    "the lower arm; elbow on the floor at the right edge, forearm upright, hand supporting the side of the head",
    "the upper arm; bent, hand resting on the hip",
    "the lower leg; stretched out straight along the floor toward the left edge",
    "the upper leg; knee bent and pointing UP, foot on the floor in front of the lower shin",
    "leaning in the hand, facing the camera, relaxed smile", sides=("underneath, against the floor", "on top")))
pose("floor_feet_up", WARM, person("w16", "mustard long-sleeved top, light beige trousers, white trainers",
    "lying on the STOMACH, seen from the side: head near the right edge, feet near the left edge, upper body propped up on both elbows",
    "the far arm; elbow on the floor under the shoulder, forearm upright, hand under the chin",
    "the near arm; elbow on the floor under the shoulder, forearm upright, hand under the chin",
    "the far leg; thigh on the floor, knee bent, lower leg pointing up, foot in the air, a little higher than the other",
    "the near leg; thigh on the floor, knee bent, lower leg pointing up, foot in the air",
    "chin resting in both hands, face turned to the camera, happy smile"))
pose("floor_lean_back", WARM, person("m03", "white open-collared shirt, dark green chinos, brown leather shoes",
    "sitting on the floor with the legs toward the right edge, upper body leaning BACK toward the left edge on straight arms, body turned about 60 degrees toward the right edge",
    "the far arm; straight, hand flat on the floor behind the hips",
    "the near arm; straight, hand flat on the floor behind the hips, near the left edge",
    "the far leg; stretched out long on the floor toward the right edge, toes up",
    "the near leg; knee bent and raised, foot flat on the floor",
    "tipped back a little, face to the camera, sunny and carefree"))
pose("floor_overhead_lie", "short, even green grass, seen from directly above", person("w01", "coral T-shirt, dark blue jeans, white trainers",
    "lying flat on the BACK on a blanket, photographed from straight above: head near the top edge, feet near the bottom edge",
    "laid up beside the head, elbow bent and out toward the right edge, hand resting on top of the head",
    "lying loosely out to the side and down toward the left edge, palm up, hand at hip height",
    "knee bent and fallen gently out toward the right edge, foot back in toward the middle",
    "straight, pointing to the bottom edge",
    "looking straight up into the lens, tilted slightly; the long hair is spread out on the blanket around the head like a fan"),
    objects="a plain pale green blanket with a thin cream stripe near each end, filling almost the whole picture")
pose("floor_sit_on_heels", WARM, person("w05", "mustard long-sleeved top, light beige trousers, white socks and white slip-on shoes",
    "kneeling and sitting back on both heels, body turned about 45 degrees toward the right edge, back straight",
    "the far arm; reaches forward, hand resting on the far thigh near the knee",
    "the near arm; elbow slightly bent, hand resting on the near thigh",
    "folded completely, knee on the floor toward the right edge, foot under the hips",
    "folded completely, knee on the floor toward the right edge, foot stretched back toward the left edge under the hips",
    "facing the camera, tilted slightly toward the left edge, soft eyes"))

# ------------------------------------------------------------------ portraits
pose("port_chin_rest", CLAY, person("m10", "light blue button-up shirt, dark grey trousers",
    "standing, shoulders turned about 25 degrees toward the right edge",
    "elbow bent sharply and held in front of the waist, forearm upright, loosely closed hand under the chin so that the knuckles touch it lightly",
    "folded level across the waist, its hand under the left elbow, supporting it",
    None, None, "facing the camera, tilted very slightly toward the left edge, soft closed-mouth smile"), cut=HIPS)
pose("port_face_frame", CLAY, person("w02", "coral round-neck T-shirt, dark blue jeans",
    "facing the camera, turned only slightly toward the left edge, shoulders low and relaxed",
    "elbow bent sharply, low and out at rib height, forearm up, palm and fingers resting lightly along the jaw and cheek",
    "elbow bent sharply, low and out at rib height, forearm up, palm and fingers resting lightly along the jaw and cheek",
    None, None, "tilted slightly toward the right edge, framed evenly by both hands, bright eyes to the lens"), cut=HIPS)
pose("port_hand_in_hair", CLAY, person("m06", "white open-collared shirt, dark green trousers",
    "standing, body turned about 25 degrees toward the left edge",
    "raised high; elbow bent and pointing out toward the right edge at forehead height, fingers sliding into the hair on top of the head",
    "hangs straight down beside the body, hand just leaving the picture at the bottom",
    None, None, "facing the camera, chin lifted a touch, relaxed mouth"), cut=HIPS)
pose("port_over_shoulder", CLAY, person("w08", "mustard long-sleeved top, light beige trousers with back pockets",
    "standing with the BACK to the camera, chest pointing away from us and a little toward the right edge; we see the back of the top",
    "hangs down softly beside the body",
    "hangs down softly beside the body, this shoulder slightly lifted toward the chin",
    None, None, "turned back over the person's own right shoulder, face in three-quarter profile on the right-edge side, eyes back toward the lens, inviting look"), cut=HIPS)
pose("port_arms_crossed_smile", CLAY, person("m13", "teal crew-neck T-shirt, light beige trousers",
    "standing, body turned about 20 degrees toward the left edge, arms loosely folded at the lower chest",
    "folded across underneath, its hand tucked under the right arm",
    "folded across ON TOP, its hand visible on the left upper arm",
    None, None, "facing the camera, tilted slightly toward the right edge, warm smile that reaches the eyes"), cut=HIPS)
pose("port_chin_on_hand", "a calm café corner, reduced to soft, warm blur", person("w19", "coral round-neck T-shirt",
    "sitting behind a table that runs across the bottom of the picture, leaning slightly toward the camera",
    "elbow ON the table, forearm upright, loosely closed hand under the chin so that it rests on the knuckles",
    "forearm lying flat on the table, pointing toward the right edge, hand flat, crossing in front of the left elbow",
    None, None, "resting on the hand, tilted slightly toward the right edge, warm look into the lens"),
    objects="a plain wooden table top across the full width in the lower third, and one plain coral mug at the right edge", cut="the table hides everything below the ribs; the legs are not in the picture")
pose("port_dreamy_gaze", "a plain wall beside a window with soft daylight, out of focus", person("w14", "mustard long-sleeved knit top, light beige trousers",
    "standing, body turned about 30 degrees toward the right edge, elbows close to the sides",
    "elbow bent sharply at rib height, hand around the mug at chest height",
    "elbow bent sharply at rib height, hand around the mug at chest height",
    None, None, "turned fully into a PROFILE toward the right edge, slightly upward, tiny smile, gazing into the distance"),
    objects="one plain coral mug held in both hands in front of the chest", cut=HIPS)
pose("port_collar_adjust", CLAY, person("m18", "white button-up shirt with a clear collar, dark green trousers",
    "standing, body turned about 20 degrees toward the right edge",
    "elbow bent and pointing down and out toward the right edge, fingertips pinching the edge of the shirt collar",
    "elbow slightly bent, hand in the front trouser pocket with the thumb outside, near the left edge",
    None, None, "facing the camera, chin slightly down, sure and calm"), cut=HIPS)
pose("port_shoulder_touch", CLAY, person("w20", "coral round-neck T-shirt, dark blue trousers",
    "standing, body turned about 30 degrees toward the right edge",
    "hangs straight down beside the body",
    "crosses in front of the chest, hand resting gently on the LEFT shoulder, elbow low in front of the ribs",
    None, None, "tilted toward the right edge, toward that hand, chin slightly down, gentle smile"), cut=HIPS)

# ------------------------------------------------------------------ selfies
REACH = "stretched out toward the camera and out of the picture at the left edge, as if it holds the phone that takes this picture; the phone and the hand are not visible"
pose("selfie_classic", HOME, person("m08", "white open-collared shirt, dark green trousers",
    "standing, shoulders turned about 20 degrees toward the right edge", "hangs down relaxed beside the body", REACH, None, None,
    "facing the camera, tilted slightly toward the left edge, chin a little forward and down, happy look into the lens"), cut=HIPS)
pose("selfie_peace", HOME, person("w10", "coral round-neck T-shirt, dark blue jeans",
    "standing, shoulders turned about 15 degrees toward the right edge",
    "elbow bent sharply and low, hand raised beside the cheek making a V with index and middle finger, palm toward the camera", REACH, None, None,
    "tilted toward the right edge, toward the V sign, big open smile"), cut=HIPS)
pose("selfie_high_angle", HOME, person("w17", "mustard long-sleeved knit top, light beige trousers",
    "seen slightly from above, body turned about 15 degrees toward the right edge",
    "hand resting lightly on the waist, elbow out toward the right edge",
    "raised high toward the top left corner, elbow bent, hand holding a phone above head height; the phone is only half inside the picture",
    None, None, "lifted, looking up into the lens, soft smile"),
    objects="a plain dark phone in the top left corner, partly cut off, no logo", cut=HIPS)
pose("selfie_hand_on_cheek", HOME, person("w04", "white blouse with a collar, dark brown trousers",
    "standing, shoulders turned about 15 degrees toward the right edge",
    "elbow bent sharply and low, open palm lying along the cheek and jaw, fingers together", REACH, None, None,
    "leaning gently into the hand, tilted toward the right edge, sweet, relaxed smile"), cut=HIPS)
pose("selfie_mirror", HOME, person("w03", "coral T-shirt, dark blue straight jeans, white trainers",
    "standing as seen in a large mirror (no mirror frame visible), body turned about 20 degrees toward the left edge, weight on the back leg",
    "elbow bent sharply, hand holding a phone upright in front of the upper chest, below the chin, its back toward us",
    "hand on the hip, elbow pointing out toward the left edge",
    "the front leg; knee bent slightly inward, foot flat",
    "the back leg; straight, carries the weight, foot flat",
    "face fully visible above the phone, eyes on the phone's screen, small smile"),
    objects="one plain dark phone without a logo")
pose("selfie_mirror_two_hands", HOME, person("w12", "mustard long-sleeved top, light beige trousers, white trainers",
    "standing as seen in a large mirror (no mirror frame visible), body turned about 15 degrees toward the right edge, weight on the back leg",
    "elbow bent sharply and close to the side, hand holding the phone in front of the upper chest",
    "elbow bent sharply and close to the side, hand holding the same phone in front of the upper chest",
    "the back leg; straight, carries the weight, foot flat",
    "the front leg; knee turned slightly inward, foot flat",
    "face fully visible above the phone, tipped slightly down, friendly"),
    objects="one plain dark phone without a logo, held upright with both hands")
pose("selfie_look_up", "clear, pale sky", person("w07", "coral round-neck T-shirt, dark blue jeans",
    "standing outdoors, body turned about 20 degrees toward the right edge",
    "elbow bent and low toward the right edge, fingertips resting lightly on the collarbone", REACH, None, None,
    "tipped back and turned about 30 degrees toward the right edge, looking up at the sky, lips slightly parted, carefree"), cut=HIPS)
pose("selfie_lean_in", HOME, person("m11", "teal crew-neck T-shirt, light beige trousers",
    "the upper body leans toward the left edge, toward the arm that holds the phone; shoulders turned about 15 degrees toward the right edge",
    "hand on the hip, elbow pointing out toward the right edge", REACH, None, None,
    "tilted toward the left edge like the body, lively smile"), cut="cut off by the bottom edge at the top of the thighs; the legs are not in the picture")

# ------------------------------------------------------------------ professional
pose("pro_headshot", OFFICE, person("m04", "light blue button-up shirt under an open navy blazer",
    "a head-and-shoulders portrait, shoulders turned about 30 degrees toward the right edge", "hangs down relaxed, hand out of the picture", "hangs down relaxed, hand out of the picture", None, None,
    "turned back to the camera, chin slightly forward and down, approachable smile with the eyes"), cut="cut off by the bottom edge just below the elbows; no hands in the picture")
pose("pro_arms_crossed", OFFICE, person("w15", "cream blouse, dark green tailored trousers, brown leather loafers",
    "standing with the feet hip-width apart, body turned about 25 degrees toward the left edge, arms folded across the lower chest",
    "folded across ON TOP, hand resting on the right upper arm",
    "folded across underneath, hand tucked behind the left arm",
    "straight, foot flat, set toward the right edge", "straight, foot flat, set toward the left edge",
    "facing the camera, small, confident smile"))
pose("pro_blazer_pocket", OFFICE, person("m12", "charcoal single-breasted blazer over a light blue shirt, dark grey trousers, dark brown leather shoes",
    "standing, body turned about 25 degrees toward the right edge, weight on the back leg",
    "elbow bent, hand resting on the closed button of the blazer at the stomach",
    "hand in the trouser pocket with the thumb outside, elbow slightly out toward the left edge",
    "the back leg; straight, carries the weight, foot flat",
    "the front leg; knee relaxed and slightly inward, foot close to the other",
    "level, looking straight into the lens, composed"))
pose("pro_desk_edge", OFFICE, person("w03", "mustard blouse, light beige tailored trousers, white trainers",
    "sitting on the front edge of a desk, body turned about 35 degrees toward the right edge, leaning back very slightly",
    "elbow bent, hand resting on its own thigh",
    "straight, hand flat on the desk beside the hip, toward the left edge",
    "hangs relaxed over the edge toward the right edge, knee bent, foot clear of the floor",
    "slants down, foot planted flat on the floor",
    "facing the camera, relaxed and in charge"),
    objects="a plain wooden desk with thin dark metal legs and nothing on it")
pose("pro_open_palm", "a plain, softly lit stage backdrop in light blue-grey", person("m07", "white open-collared shirt, dark green tailored trousers",
    "standing right of the middle of the picture, body turned about 20 degrees toward the right edge, speaking",
    "hangs relaxed beside the body",
    "elbow bent close to the body, forearm reaching out toward the left edge at waist height, palm UP and open",
    "straight, carries the weight", "knee relaxed",
    "facing the camera, mouth slightly open in mid-sentence, engaged"), cut=KNEES)
pose("pro_table_lean", OFFICE, person("w13", "cream blouse with a collar, dark brown trousers",
    "standing behind a table and leaning toward the camera, square to it",
    "slightly bent, palm flat on the table, set wider than the shoulder toward the right edge",
    "slightly bent, palm flat on the table, set wider than the shoulder toward the left edge",
    None, None, "level, looking straight into the lens, calm smile"),
    objects="a plain wooden table top across the full width at the bottom of the picture, nothing on it", cut="the table hides the legs; they are not in the picture")
pose("pro_cuff_adjust", OFFICE, person("m20", "crisp white shirt, dark green tailored trousers, brown leather shoes",
    "standing, body turned about 20 degrees toward the right edge, weight on the back leg",
    "forearm level across the waist, hand relaxed toward the left edge",
    "elbow bent, forearm level, fingers pinching the cuff of the LEFT sleeve in front of the stomach",
    "the back leg; straight, carries the weight, foot flat",
    "the front leg; knee relaxed, foot close to the other",
    "tipped slightly down, glancing up at the camera"))
pose("pro_folder_hold", OFFICE, person("w09", "cream blouse, dark brown tailored trousers, dark loafers",
    "standing tall, body turned about 20 degrees toward the left edge, weight on the back leg",
    "bent across the front, holding a folder flat against the chest, hand visible on the folder",
    "hangs straight down beside the thigh",
    "the front leg; knee relaxed, foot flat", "the back leg; straight, carries the weight, foot flat",
    "tilted very slightly toward the right edge, friendly smile"),
    objects="one plain teal folder without any print")

# ------------------------------------------------------------------ fun
AIR = "The feet do not touch the ground; a soft shadow lies on the floor well below."
pose("fun_star_jump", SAND, person("w17", "coral T-shirt, dark blue stretch jeans, white trainers",
    "in MID-AIR in a star jump, square to the camera, arms and legs flung out into a big X",
    "stretched up and out toward the top right corner, fingers spread", "stretched up and out toward the top left corner, fingers spread",
    "stretched down and out toward the bottom right corner, toes pointed", "stretched down and out toward the bottom left corner, toes pointed",
    "chin up, huge smile"), note=AIR)
pose("fun_tuck_jump", SAND, person("m01", "teal T-shirt, light beige stretch chinos, white trainers",
    "in MID-AIR with both knees pulled up, body turned about 60 degrees toward the right edge",
    "the far arm; thrown straight up, tilting toward the right edge, fingers open",
    "the near arm; thrown straight up, palm open, fingers spread",
    "the far leg; knee pulled up in front to waist height, foot under the hips", "the near leg; knee pulled up in front to waist height, foot under the hips",
    "turned toward the right edge, looking up and ahead, excited"), note=AIR)
pose("fun_twirl", SAND, person("w02", "mustard long-sleeved top, light beige loose trousers, white trainers",
    "spinning on one leg, body turned about 30 degrees toward the right edge",
    "raised and curved over the head, elbow out toward the right edge, hand above the head",
    "stretched out toward the left edge, a little below shoulder height",
    "knee bent, heel flicked up BEHIND toward the left edge at knee height",
    "straight, foot on the ground, carries the whole weight",
    "tipped back and toward the left edge, laughing"))
pose("fun_superhero", SAND, person("m17", "white shirt, dark green chinos, brown leather shoes",
    "standing like a superhero, square to the camera, feet planted much wider than the shoulders, chest pushed forward",
    "closed FIST on the hip, elbow pointing out toward the right edge", "closed FIST on the hip, elbow pointing out toward the left edge",
    "straight, set very wide toward the right edge, foot flat", "straight, set very wide toward the left edge, foot flat",
    "chin lifted, gazing proudly into the distance just past the camera"))
pose("fun_disco_point", SAND, person("m16", "teal T-shirt, light beige chinos, white trainers",
    "a disco dance move, body turned about 20 degrees toward the right edge, hips popped to the side, feet close together",
    "stretched up and out toward the top right corner, index finger pointing", "hand on the hip, elbow pointing out toward the left edge",
    "straight, foot flat, carries the weight", "knee bent inward against the other knee, on the ball of the foot",
    "turned about 40 degrees toward the right edge, looking up at the pointing finger, playful grin"))
pose("fun_laugh_bend", SAND, person("w18", "mustard long-sleeved top, light beige trousers, white trainers",
    "doubled over with laughter, seen from the side facing the right edge: bent forward from the hips, back about level with a slope, knees soft",
    "the far arm; elbow bent, hand in front of the laughing mouth", "the near arm; straight down, hand propped on the near knee",
    "the far leg; knee bent, foot flat", "the near leg; knee bent, foot flat",
    "in profile toward the right edge, tipped down, eyes squeezed by a real laugh"))
pose("fun_high_kick", SAND, person("w06", "coral T-shirt, dark blue stretch trousers, white trainers",
    "kicking high, seen from the side facing the right edge, upper body leaning back slightly for balance",
    "the far arm; stretched forward and up toward the right edge, fingers open", "the near arm; stretched back and down toward the left edge, fingers open",
    "the far leg; straight, foot flat on the ground, carries the whole weight",
    "the near leg; kicked straight out to hip height toward the right edge, level with the floor, toes pointed",
    "in profile toward the right edge, chin up, smiling"))
pose("fun_peace_lean", SAND, person("w08", "mustard long-sleeved top, light beige trousers, white trainers",
    "standing, the upper body leaning toward the left edge and the hips pushed toward the right edge",
    "elbow bent sharply, hand right beside the cheek making a V, palm toward the camera",
    "elbow bent and out, hand at shoulder height toward the left edge making a V, palm toward the camera",
    "straight, foot flat", "straight, foot flat, a small step apart",
    "tilted toward the left edge with the lean, cheeky grin"))
pose("fun_victory", SAND, person("m09", "white long-sleeved shirt, dark green chinos, brown leather shoes",
    "cheering, body turned about 15 degrees toward the left edge, standing on one leg",
    "raised like a goalpost: upper arm out toward the right edge, forearm straight up, closed fist above head height",
    "raised like a goalpost: upper arm out toward the left edge, forearm straight up, closed fist above head height",
    "knee lifted in front almost to hip height, toward the right edge, lower leg hanging, foot off the ground",
    "straight, foot flat, carries the whole weight",
    "tipped back a little, cheering"))

# ------------------------------------------------------------------ couples: the order is that of the template
pose("couple_side_hug", CLAY,
    person("m02", "white open-collared shirt, dark green chinos, brown leather shoes", "the taller partner, standing on the left-edge side, hip to hip with the other, turned slightly toward the partner",
        "around the partner's shoulders, hand on the partner's outer shoulder", "hand in the front trouser pocket", "straight, foot flat", "straight, foot flat", "leaning a little toward the partner, smiling at the camera", tag="Person 1"),
    person("w12", "coral short-sleeved top, dark blue jeans, white trainers", "the shorter partner, standing on the right-edge side, turned slightly toward the partner",
        "hand on the hip, elbow pointing out toward the right edge", "around the partner's waist from behind, hidden behind the partner's back", "straight, foot flat", "straight, foot flat", "leaning a little toward the partner, smiling at the camera", tag="Person 2"))
pose("couple_forehead_touch", CLAY,
    person("m19", "teal T-shirt, light beige trousers", "the taller partner, on the left-edge side, turned to face the partner, almost in profile, stepping in close",
        "the far arm; around the partner's lower back", "the near arm; hand at the partner's waist, under the partner's arm", "straight", "straight", "bent down, forehead touching the partner's forehead, eyes closed", tag="Person 1"),
    person("w15", "mustard long-sleeved top, light beige trousers", "the shorter partner, on the right-edge side, turned to face the partner, almost in profile, close",
        "the near arm; elbow bent, hand on the partner's chest and upper arm", "the far arm; elbow bent, hand on the partner's chest", "straight", "straight", "lifted slightly, forehead touching the partner's forehead, eyes closed, tiny smile", tag="Person 2"), cut=KNEES)
pose("couple_back_hug", CLAY,
    person("m15", "white shirt, dark green chinos, brown leather shoes", "the taller partner, standing BEHIND the other and slightly toward the left edge, hugging from behind",
        "wrapped around the partner's waist from behind", "wrapped around the partner's waist from behind, hands meeting in front of the partner's stomach", "straight, foot flat", "straight, foot flat", "bent down, cheek beside the partner's head on the left-edge side, at least half of the face visible, smiling", tag="Person 1"),
    person("w07", "mustard long-sleeved top, light beige trousers, white trainers", "the front partner, facing the camera, slightly toward the right edge, leaning back into the hug",
        "elbow bent, hand resting on the partner's forearm at the waist", "elbow bent, hand resting on the partner's forearm at the waist", "straight, foot flat", "straight, foot flat", "tilted slightly toward the left edge, smiling at the camera", tag="Person 2"))
pose("couple_walk_hands", PATH,
    person("m05", "teal polo shirt, light beige chinos, white trainers", "the taller partner, walking toward the right edge, seen from the side, BEHIND the other, on the left-edge side",
        "the far arm; reaches forward and down, holding the partner's right hand between them", "the near arm; swings back toward the left edge", "stretched back toward the left edge, heel up", "stretched forward toward the right edge, foot landing", "in profile, looking at the partner", tag="Person 1"),
    person("w05", "mustard long-sleeved top, light beige trousers, white trainers", "the shorter partner, walking toward the right edge, seen from the side, IN FRONT, on the right-edge side",
        "the far arm; swings forward toward the right edge", "the near arm; reaches back and down, holding the partner's left hand", "stretched back toward the left edge, heel up", "stretched forward toward the right edge, foot landing", "turned back toward the camera and the partner, happy", tag="Person 2"))
pose("couple_piggyback", CLAY,
    person("w01", "coral T-shirt, dark blue jeans, white trainers", "the rider, carried piggyback on the partner's back; upper body above and behind the partner's shoulders",
        "over the partner's shoulder on the right-edge side, forearm across the partner's upper chest", "over the partner's shoulder on the left-edge side, hand on the partner's upper chest", "around the partner's waist on the right-edge side, knee bent, foot hanging free", "around the partner's waist on the left-edge side, knee bent, foot hanging free", "beside and slightly above the partner's head, on the right-edge side, laughing at the camera", tag="Person 1"),
    person("m07", "white open-collared shirt, dark green chinos, brown leather shoes", "the carrier, standing facing the camera in the middle of the picture, leaning forward a touch",
        "elbow bent, hand holding the partner's leg under the knee at hip height", "elbow bent, hand holding the partner's leg under the knee at hip height", "straight, foot flat", "straight, foot flat", "facing the camera, laughing", tag="Person 2"))
pose("couple_dip", CLAY,
    person("m14", "white shirt, dark green chinos, brown leather shoes", "the leader, on the left-edge side, facing the right edge in a deep LUNGE, upper body leaning forward over the partner",
        "the far arm; under the partner, hand at the lower back", "the near arm; around the partner's upper back, supporting firmly", "the far leg; stretched back long toward the left edge, on the ball of the foot", "the near leg; bent at a right angle in front, foot flat, in the middle of the picture", "bent toward the partner, looking into the partner's eyes", tag="Person 1"),
    person("w20", "mustard long-sleeved top, light beige trousers, white trainers", "the follower, leaning far BACK toward the right edge in the leader's arms, facing the leader",
        "the near arm; hanging down loosely toward the floor at the right edge", "the far arm; around the leader's neck and shoulder", "the near leg; stretched out toward the left edge under the leader, toes on the floor", "the far leg; knee bent, foot on the floor, mostly hidden behind the leader's front leg", "tipped back, looking up into the leader's eyes, smiling", tag="Person 2"),
    note="The leader carries the partner's weight; the pair is one low diagonal across a wide picture.")
pose("couple_hold_hands_facing", CLAY,
    person("w11", "teal T-shirt, light beige trousers, white trainers", "the taller partner, on the left-edge side, turned to face the partner at arm's length",
        "the far arm; reaches forward and down, holding the partner's right hand at waist height", "the near arm; reaches forward, elbow soft, holding the partner's left hand at waist height", "straight, foot flat", "straight, foot flat", "in profile toward the partner, laughing", tag="Person 1"),
    person("w14", "coral T-shirt, dark blue jeans, white trainers", "the shorter partner, on the right-edge side, turned to face the partner at arm's length",
        "the near arm; reaches forward, elbow soft, holding the partner's right hand", "the far arm; reaches forward and down, holding the partner's left hand", "straight, foot flat", "straight, foot flat", "in profile toward the partner, laughing", tag="Person 2"),
    note="There is a clear gap between the two bodies, bridged by the joined hands.")
pose("couple_sit_lean", CLAY,
    person("m18", "white shirt, dark green chinos, brown leather shoes", "the taller partner, sitting on a bench on the left-edge side, close beside the other",
        "around the partner's back, hand on the partner's outer shoulder", "hand resting on the thigh", "knee bent, foot flat on the floor", "knee bent, foot flat on the floor", "leaning toward the partner, smiling", tag="Person 1"),
    person("w04", "mustard long-sleeved top, light beige trousers, white trainers", "the shorter partner, sitting on the right-edge side, leaning over toward the partner",
        "elbow bent, hand in the lap", "elbow bent, hand in the lap", "knee bent, foot flat on the floor", "knee bent, foot flat on the floor", "resting ON the partner's shoulder, clearly tilted toward the left edge, content", tag="Person 2"),
    objects="a simple wooden bench without a backrest, running across the picture")
pose("couple_walk_toward", PATH,
    person("m20", "teal T-shirt, light beige chinos, white trainers", "the taller partner, walking toward the camera on the left-edge side",
        "hangs down between the two, holding the partner's right hand", "swings loosely beside the body", "the back leg; heel lifting", "the front leg; foot landing nearest to the camera", "turned toward the partner, chatting", tag="Person 1"),
    person("m06", "mustard long-sleeved T-shirt, light beige chinos, white trainers", "the slightly shorter partner, walking toward the camera on the right-edge side",
        "swings loosely, slightly away from the body", "hangs down between the two, holding the partner's left hand", "the front leg; foot landing nearest to the camera", "the back leg; heel lifting", "turned toward the partner, laughing", tag="Person 2"))
pose("couple_cheek_kiss", CLAY,
    person("m10", "white open-collared shirt, dark green trousers", "the kissing partner, taller, on the left-edge side, turned toward the other and leaning in",
        "the far arm; around the partner's back at the waist", "the near arm; hand on the front of the partner's waist", "straight", "straight", "bent to the partner, lips lightly on the partner's right cheek, eyes closed", tag="Person 1"),
    person("w16", "coral T-shirt, dark blue jeans", "the other partner, on the right-edge side, facing the camera",
        "elbow bent, hand resting on the partner's hand at the waist", "around the partner's waist and back", "straight", "straight", "tilted slightly toward the kiss, big happy smile at the camera, both eyes visible", tag="Person 2"), cut=KNEES)

# ------------------------------------------------------------------ groups: people from left to right
pose("group_arms_around", SAGE,
    person("w10", "coral T-shirt, dark blue jeans, white trainers", "on the left-edge side, turned slightly toward the middle",
        "behind the middle person's back, hidden", "hand in the front trouser pocket", "straight, foot flat", "straight, foot flat", "leaning in slightly, smiling at the camera", tag="Left person"),
    person("m12", "teal crew-neck T-shirt, light beige chinos, white trainers", "in the middle, the tallest, square to the camera, feet a little apart",
        "draped over the right-edge friend's shoulders, hand hanging at that friend's outer shoulder", "draped over the left-edge friend's shoulders, hand hanging at that friend's outer shoulder", "straight, foot flat", "straight, foot flat", "level, big smile", tag="Middle person"),
    person("w17", "mustard long-sleeved top, light beige trousers, white trainers", "on the right-edge side, turned slightly toward the middle",
        "hand on the hip, elbow pointing out toward the right edge", "behind the middle person's back, hidden", "straight, foot flat", "straight, foot flat", "leaning in slightly, smiling at the camera", tag="Right person"))
pose("group_v_formation", SAGE,
    person("w08", "mustard long-sleeved top, light beige trousers, white trainers", "BEHIND on the left-edge side, a step back, turned toward the middle",
        "hand in the front trouser pocket", "hand in the front trouser pocket", "straight, foot flat", "straight, foot flat", "looking at the camera, confident", tag="Left person"),
    person("m03", "white open-collared shirt, dark green chinos, brown leather shoes", "in FRONT in the middle, one step closer to the camera and therefore larger, square to it, feet apart",
        "folded across underneath, hand tucked under the right arm", "folded across the chest ON TOP, hand resting on the left upper arm", "straight, foot flat", "straight, foot flat", "level, confident smile", tag="Middle person"),
    person("w13", "coral T-shirt, dark blue jeans, white trainers", "BEHIND on the right-edge side, a step back, turned toward the middle",
        "hand on the hip, elbow pointing out toward the right edge", "hangs straight down", "straight, foot flat", "straight, foot flat", "looking at the camera, confident", tag="Right person"))
pose("group_jump", SAGE,
    person("w19", "coral T-shirt, dark blue stretch jeans, white trainers", "on the left-edge side, in MID-AIR in a star jump, square to the camera",
        "stretched up and out toward the right edge", "stretched up and out toward the top left corner", "stretched down and out toward the right edge", "stretched down and out toward the left edge", "chin up, laughing", tag="Left person"),
    person("m08", "teal T-shirt, light beige stretch chinos, white trainers", "in the middle, in MID-AIR with both knees tucked up, turned about 40 degrees toward the right edge",
        "thrown straight up", "thrown straight up", "knee pulled up in front to waist height, foot under the hips", "knee pulled up in front to waist height, foot under the hips", "turned toward the right edge, laughing", tag="Middle person"),
    person("w16", "mustard long-sleeved top, light beige stretch trousers, white trainers", "on the right-edge side, in MID-AIR, turned about 40 degrees toward the left edge, thighs straight down and both heels kicked up behind",
        "thrown straight up", "thrown up and out toward the left edge", "thigh straight down, knee bent, foot kicked back toward the right edge", "thigh straight down, knee bent, foot kicked back toward the right edge", "chin up, laughing", tag="Right person"), note=AIR)
pose("group_walk_line", PATH,
    person("m11", "white shirt, dark green chinos, brown leather shoes", "walking toward the camera, both hands in the pockets",
        "hand in the front trouser pocket", "hand in the front trouser pocket", "the back leg; heel lifting", "the front leg; foot landing", "turned toward the second person, chatting", tag="First from the left"),
    person("w02", "coral T-shirt, dark blue jeans, white trainers", "walking toward the camera with a coffee cup",
        "swings loosely beside the body", "elbow bent sharply, holding a paper coffee cup in front of the chest", "the front leg; foot landing", "the back leg; heel lifting", "turned toward the first person, laughing", tag="Second from the left"),
    person("m04", "teal crew-neck T-shirt, light beige chinos, white trainers", "the tallest, walking toward the camera, arms free",
        "swings loosely beside the body", "swings loosely beside the body", "the back leg; heel lifting", "the front leg; foot landing", "looking at the camera, smiling", tag="Third from the left"),
    person("w14", "mustard long-sleeved top, light beige trousers, white trainers", "walking toward the camera, a jacket over one shoulder",
        "hand in the front trouser pocket", "elbow bent sharply, hand at the front of the shoulder holding a jacket that hangs behind it on the left-edge side", "the front leg; foot landing", "the back leg; heel lifting", "looking at the camera, smiling", tag="Far right person"),
    objects="one plain paper coffee cup without print (second person) and one plain navy jacket (far right person)")
pose("group_sitting_row", SAGE,
    person("w11", "coral T-shirt, dark blue jeans, white trainers", "sitting on the bench on the left-edge side, square to the camera",
        "hand resting on the inside of the thigh", "hand resting on the inside of the thigh", "knee bent and opened wide toward the right edge, foot flat", "knee bent and opened wide toward the left edge, foot flat", "smiling at the camera", tag="Left person"),
    person("m01", "white open-collared shirt, dark green chinos, brown leather shoes", "sitting on the bench in the middle, leaning a touch toward the left edge",
        "straight down, hand on its own raised shin", "straight down and out, hand flat on the bench toward the left edge", "its ankle rests on the right knee, knee pointing out toward the right edge", "knee bent, foot flat on the floor", "smiling at the camera", tag="Middle person"),
    person("w18", "mustard long-sleeved top, light beige trousers, white trainers", "sitting on the bench on the right-edge side, turned slightly toward the middle, knees together",
        "elbow bent, hand on the thigh", "elbow bent, hand on the thigh", "knee bent, tight against the other knee, foot flat", "knee bent, tight against the other knee, foot flat", "smiling at the camera", tag="Right person"),
    objects="one long, simple wooden bench without a backrest")
pose("group_levels", SAGE,
    person("w20", "coral T-shirt, dark blue jeans, white trainers", "SITTING on a block on the left-edge side, middle height, turned about 30 degrees toward the right edge",
        "hand resting on the thigh", "hand resting on the thigh", "knee bent, foot flat on the floor", "knee bent, foot flat on the floor", "looking at the camera, smiling", tag="Left person"),
    person("m16", "teal T-shirt, light beige chinos, white trainers", "CROUCHING in front in the middle, the lowest and closest to the camera, in a wide squat",
        "forearm resting on the inside of the knee, hand hanging between the legs", "forearm resting on the inside of the knee, hand hanging between the legs", "knee bent deeply and opened toward the right edge, foot flat", "knee bent deeply and opened toward the left edge, foot flat", "looking at the camera", tag="Middle person"),
    person("m13", "mustard long-sleeved knit top, light beige trousers, white trainers", "STANDING on the right-edge side, the highest, turned about 20 degrees toward the left edge",
        "hand in the front trouser pocket, elbow out", "hand in the front trouser pocket, elbow out", "straight, foot flat", "straight, foot flat", "looking at the camera, smiling", tag="Right person"),
    objects="one plain, pale square block as the seat on the left-edge side", note="Three clearly different head heights: standing, sitting, crouching.")
pose("group_back_to_back", SAGE,
    person("m02", "white shirt, dark green chinos, brown leather shoes", "on the left-edge side, turned SIDEWAYS to face the left edge, back leaning against the middle person's shoulder",
        "the near arm; folded across the chest", "the far arm; folded across the chest", "straight, foot flat", "straight, foot flat", "turned toward the camera, cool look", tag="Left person"),
    person("w07", "coral T-shirt, dark blue jeans, white trainers", "in the middle, in front, the tallest, square to the camera, feet apart",
        "folded across underneath, hand tucked under the right arm", "folded across the chest ON TOP, hand resting on the left upper arm", "straight, foot flat", "straight, foot flat", "level, cool look into the lens", tag="Middle person"),
    person("m05", "teal polo shirt, light beige chinos, white trainers", "on the right-edge side, turned SIDEWAYS to face the right edge, back leaning against the middle person's shoulder",
        "the far arm; folded across the chest", "the near arm; folded across the chest", "straight, foot flat", "straight, foot flat", "turned toward the camera, cool look", tag="Right person"))
