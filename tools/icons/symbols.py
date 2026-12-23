#!/usr/bin/env python3
"""Adds Material Symbols (Rounded, weight 400, Apache-2.0) to the app as vector drawables.

  npm pack @material-symbols/svg-400 && tar xzf material-symbols-svg-400-*.tgz
  python3 tools/icons/symbols.py package/rounded photo_camera photo_camera-fill ...

Writes app/src/main/res/drawable/sym_<name>.xml (a "-fill" suffix becomes "_fill"). Use them through PoseitIcons.
"""
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parents[2] / "app/src/main/res/drawable"
# Direction-dependent glyphs flip in right-to-left languages.
MIRRORED = {"arrow_back", "arrow_forward", "chevron_right", "open_in_new", "undo", "redo"}

src = Path(sys.argv[1])
for name in sys.argv[2:]:
    svg = (src / f"{name}.svg").read_text()
    path = re.search(r'\bd="([^"]+)"', svg).group(1)
    assert 'viewBox="0 -960 960 960"' in svg, name
    flip = '\n    android:autoMirrored="true"' if name in MIRRORED else ""
    (OUT / f"sym_{name.replace('-', '_')}.xml").write_text(
        f'''<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"{flip}
    android:viewportWidth="960"
    android:viewportHeight="960">
    <group android:translateY="960">
        <path
            android:fillColor="#FFFFFFFF"
            android:pathData="{path}" />
    </group>
</vector>
''')
