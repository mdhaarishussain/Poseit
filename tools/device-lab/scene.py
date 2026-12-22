"""scene.py <picture> <out.png> [rotate]: a picture as an emulator camera scene (letterboxed on 1280x960 if rotated)."""
import sys

from PIL import Image

src, out, rot = sys.argv[1], sys.argv[2], int(sys.argv[3]) if len(sys.argv) > 3 else 0
img = Image.open(src).convert("RGB")
if rot:
    img = img.rotate(rot, expand=True)
img.save(out)
print("scene", img.size)
