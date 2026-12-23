"""Makes the picture of the "from a photo" screen from a finished pose: the person outlined, the background dimmed.
python example.py ../../app/src/main/assets/pose_samples ../../app/src/main/res/drawable-nodpi/create_example.webp"""
import argparse
from pathlib import Path
import numpy as np
from PIL import Image
from scipy.ndimage import distance_transform_edt, gaussian_filter

if __name__ == "__main__":
    a = argparse.ArgumentParser(); a.add_argument("samples"); a.add_argument("out"); a.add_argument("--id", default="walk_hat_hold"); a = a.parse_args(); d = Path(a.samples)
    im = lambda f, mode: np.asarray(Image.open(f).convert(mode)).astype(float); small = lambda x: np.stack([np.asarray(Image.fromarray(x[..., k].astype(np.float32)).resize((540, 720), Image.LANCZOS)) for k in range(x.shape[2])], 2)
    full, alpha = im(d / f"{a.id}.webp", "RGB"), im(d / "cut" / f"{a.id}.webp", "RGBA")[..., 3:] / 255
    line = gaussian_filter(np.clip(7.3 - distance_transform_edt(alpha[..., 0] < .5), 0, 1), 1.4)[..., None]; dim = .5 * (.65 * full + .35 * (full @ [.299, .587, .114])[..., None])
    Image.fromarray(small((dim * (1 - line) + 255 * line) * (1 - alpha) + full * alpha).clip(0, 255).round().astype(np.uint8)).save(a.out, quality=90, method=6)
