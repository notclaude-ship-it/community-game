"""Pixel-art icons drawn by code -> Android vector drawables (one path per colour)."""
import os, sys
RES = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res", "drawable")

LAUNCHER = [  # 24x24 : dark tile, gamepad, orange alert dot, small speech bubble
"........................",
".KKKKKKKKKKKKKKKKKKKKKK.",
".KBBBBBBBBBBBBBBBBBOOOK.",
".KBBBBBBBBBBBBBBBBOYYOK.",
".KBBBBBBBBBBBBBBBBOYYOK.",
".KBBBBBBBBBBBBBBBBBOOBK.",
".KBBBBBBBBBBBBBBBBBBBBK.",
".KBBWWWWWWWBBBBBBBBBBBK.",
".KBBWccccccWBBBBBBBBBBK.",
".KBBWWWWWWWBBBBBBBBBBBK.",
".KBBBBWBBBBBBBBBBBBBBBK.",
".KBBBBBBBBBBBBBBBBBBBBK.",
".KBBBGGGGGGGGGGGGGGBBBK.",
".KBBGGLLGGGGGGGGGRGGBBK.",
".KBGGLLLLGGGGGGGRGRGGBK.",
".KBGGGLLGGGDDGGGGRGGGBK.",
".KBGGGGGGGGGGGGGGGGGGBK.",
".KBGGGGGGGBBBBGGGGGGGBK.",
".KBBGGGGGBBBBBBGGGGGBBK.",
".KBBBGGGBBBBBBBBGGGBBBK.",
".KBBBBBBBBBBBBBBBBBBBBK.",
".KBBBBBBBBBBBBBBBBBBBBK.",
".KKKKKKKKKKKKKKKKKKKKKK.",
"........................",
]
LPAL = {"K": "#FF10131F", "B": "#FF1E2540", "G": "#FF7A86B8", "L": "#FFE8ECFF", "D": "#FF3A4470",
        "R": "#FFE8ECFF", "O": "#FFFF7A2F", "Y": "#FFFFD166", "W": "#FF4FD1C5", "c": "#FFDFFBF7"}

BELL = [  # 16x16 monochrome notification icon
"................",
".......XX.......",
"......XXXX......",
".....XXXXXX.....",
".....XXXXXX.....",
"....XXXXXXXX....",
"....XXXXXXXX....",
"....XXXXXXXX....",
"...XXXXXXXXXX...",
"...XXXXXXXXXX...",
"..XXXXXXXXXXXX..",
"..XXXXXXXXXXXX..",
"................",
"......XXXX......",
".......XX.......",
"................",
]


def vector(grid, pal, name, dp):
    h, w = len(grid), len(grid[0])
    paths = {}
    for y, row in enumerate(grid):
        assert len(row) == w, (name, y, len(row))
        for x, ch in enumerate(row):
            if ch in pal:
                paths.setdefault(ch, []).append(f"M{x},{y}h1v1h-1z")
    out = [f'<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="{dp}dp" '
           f'android:height="{dp}dp" android:viewportWidth="{w}" android:viewportHeight="{h}">']
    for ch, ps in paths.items():
        out.append(f'  <path android:fillColor="{pal[ch]}" android:pathData="{"".join(ps)}"/>')
    out.append("</vector>\n")
    open(os.path.join(RES, name + ".xml"), "w").write("\n".join(out))


vector(LAUNCHER, LPAL, "ic_launcher", 108)
vector(BELL, {"X": "#FFFFFFFF"}, "ic_notif", 24)
print("icons ok")
