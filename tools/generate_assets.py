#!/usr/bin/env python3
"""Generates the mod's textures, models, blockstates, item definitions and Blockbench files.

Run from the repository root:  python3 tools/generate_assets.py
Hand-edited files (for example a cart you repainted in Blockbench and exported) can simply
replace the generated ones; just don't re-run this script afterwards, or delete the matching
entry from CARTS below first.
"""
import base64
import io
import json
import math
import os
import uuid

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
RES = os.path.join(ROOT, "src/main/resources")
A = os.path.join(RES, "assets/darkride")
NS = "darkride"


def check_model(path, data):
    """Minecraft refuses a whole model (purple and black) if any element is outside -16..32."""
    for e in data.get("elements", []) if isinstance(data, dict) else []:
        for v in e["from"] + e["to"]:
            if v < -16 or v > 32:
                raise SystemExit(f"{path}: element {e['from']}..{e['to']} is outside -16..32")


def write_json(path, data):
    check_model(path, data)
    full = os.path.join(A, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    with open(full, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def save_png(img, path):
    full = os.path.join(A, path)
    os.makedirs(os.path.dirname(full), exist_ok=True)
    img.save(full)


# --------------------------------------------------------------------------- textures

def icon_base(fill, border):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle([0, 0, 15, 15], fill=fill, outline=border)
    d.rectangle([1, 1, 14, 14], outline=tuple(min(255, c + 40) for c in border[:3]) + (255,))
    return img, d


def track_icons():
    icons = {}
    W = (240, 240, 240, 255)

    img, d = icon_base((50, 50, 58, 255), (120, 120, 130, 255))
    d.line([5, 2, 5, 13], fill=(180, 180, 190, 255))
    d.line([10, 2, 10, 13], fill=(180, 180, 190, 255))
    for y in (4, 8, 12):
        d.line([3, y, 12, y], fill=(120, 90, 60, 255))
    icons["track"] = img

    img, d = icon_base((25, 55, 120, 255), (70, 130, 230, 255))
    d.polygon([(7.5, 2), (13, 8), (10, 8), (10, 13), (5, 13), (5, 8), (2, 8)], fill=W)
    icons["direction_track"] = img

    img, d = icon_base((110, 90, 10, 255), (240, 200, 40, 255))
    for x0 in (3, 8):
        d.polygon([(x0, 3), (x0 + 4, 7.5), (x0, 12), (x0 + 1, 12), (x0 + 5, 7.5), (x0 + 1, 3)], fill=W)
    icons["speed_track"] = img

    img, d = icon_base((70, 30, 110, 255), (180, 100, 240, 255))
    d.arc([3, 3, 12, 12], 40, 330, fill=W, width=2)
    d.polygon([(11, 1), (14, 5), (9, 6)], fill=W)
    icons["rotation_track"] = img

    img, d = icon_base((110, 20, 20, 255), (240, 60, 60, 255))
    d.regular_polygon((7.5, 7.5, 6), 8, rotation=22.5, fill=(220, 40, 40, 255), outline=W)
    d.rectangle([4, 7, 11, 8], fill=W)
    icons["stop_track"] = img

    img, d = icon_base((20, 90, 40, 255), (70, 220, 110, 255))
    d.rectangle([3, 10, 12, 12], fill=W)
    d.rectangle([4, 4, 5, 10], fill=W)
    d.rectangle([10, 4, 11, 10], fill=W)
    d.rectangle([4, 3, 11, 4], fill=W)
    icons["station_track"] = img

    img, d = icon_base((120, 60, 10, 255), (250, 150, 40, 255))
    d.polygon([(9, 2), (4, 9), (7, 9), (6, 14), (12, 6), (9, 6)], fill=(255, 230, 90, 255))
    icons["trigger_track"] = img

    img, d = icon_base((60, 60, 60, 255), (200, 120, 40, 255))
    for y in (2, 6, 10):
        d.rectangle([6, y, 9, y + 3], outline=(200, 200, 200, 255))
    d.polygon([(7.5, 0.5), (12, 4), (3, 4)], fill=(250, 170, 60, 255))
    icons["lift_track"] = img

    img, d = icon_base((10, 80, 90, 255), (60, 210, 230, 255))
    d.polygon([(7.5, 13), (2, 7), (5, 7), (5, 2), (10, 2), (10, 7), (13, 7)], fill=W)
    icons["gravity_track"] = img

    img, d = icon_base((90, 10, 10, 255), (255, 80, 60, 255))
    d.ellipse([3, 3, 12, 12], fill=(230, 40, 30, 255), outline=W)
    d.ellipse([6, 5, 9, 8], fill=(255, 150, 140, 255))
    icons["ride_activator"] = img

    img, d = icon_base((60, 40, 10, 255), (240, 190, 40, 255))
    for x in (3, 7, 11):
        d.rectangle([x, 2, x + 1, 13], fill=W)
    d.rectangle([2, 4, 13, 5], fill=(240, 190, 40, 255))
    d.rectangle([2, 10, 13, 11], fill=(240, 190, 40, 255))
    icons["ride_gate"] = img

    img, d = icon_base((20, 60, 100, 255), (90, 200, 255, 255))
    d.ellipse([3, 2, 12, 11], outline=W, width=2)
    d.line([1, 14, 14, 14], fill=W, width=2)
    icons["loop_track"] = img

    img, d = icon_base((80, 20, 60, 255), (240, 90, 200, 255))
    d.rectangle([3, 3, 9, 12], outline=W)
    d.polygon([(9, 7), (14, 7.5), (9, 8)], fill=W)
    d.line([6, 7, 13, 7], fill=W)
    d.polygon([(11, 5), (14, 7.5), (11, 10)], fill=W)
    icons["exit_station"] = img

    img, d = icon_base((15, 70, 40, 255), (120, 240, 140, 255))
    d.ellipse([2, 2, 13, 13], outline=W, width=2)
    d.polygon([(11, 0), (15, 3), (11, 5)], fill=W)
    d.rectangle([6, 5, 9, 6], fill=W)
    d.rectangle([7, 5, 8, 11], fill=W)
    d.rectangle([6, 10, 9, 11], fill=W)
    icons["lap_counter"] = img
    return icons


def noise_fill(img, box, base, amount, seed):
    import random
    rnd = random.Random(seed)
    px = img.load()
    for x in range(box[0], box[2] + 1):
        for y in range(box[1], box[3] + 1):
            k = rnd.randint(-amount, amount)
            px[x, y] = tuple(max(0, min(255, c + k)) for c in base[:3]) + (255,)


def plain(color, noise=6, seed=1):
    img = Image.new("RGBA", (16, 16))
    noise_fill(img, (0, 0, 15, 15), color, noise, seed)
    return img


def speaker_textures():
    side = plain((70, 45, 30), 8, 2)
    d = ImageDraw.Draw(side)
    d.rectangle([0, 0, 15, 15], outline=(45, 28, 18, 255))
    front = side.copy()
    d = ImageDraw.Draw(front)
    d.ellipse([2, 2, 13, 13], fill=(25, 25, 25, 255), outline=(150, 150, 150, 255))
    d.ellipse([5, 5, 10, 10], fill=(60, 60, 60, 255))
    d.ellipse([7, 7, 8, 8], fill=(130, 130, 130, 255))
    return side, front


def belt_texture(frames=16):
    """Animated belt that scrolls toward the top of the texture (north in the model)."""
    img = Image.new("RGBA", (16, 16 * frames))
    for f in range(frames):
        for y in range(16):
            for x in range(16):
                yy = (y + f) % 16
                edge = x < 2 or x > 13
                if edge:
                    c = (150, 150, 155)
                elif yy % 4 == 0:
                    c = (35, 35, 38)
                else:
                    c = (60, 60, 64)
                img.putpixel((x, y + 16 * f), c + (255,))
    return img


def curve_belt_texture(right, frames=16):
    """Belt that sweeps round a corner, matching the straight belt: grey edges along both sides of the belt and a
    dark stripe every 4 pixels, moving 1 pixel per frame. Right turns circle the south-east corner, left the south-west."""
    img = Image.new("RGBA", (16, 16 * frames))
    cx = 16 if right else 0
    for f in range(frames):
        for y in range(16):
            for x in range(16):
                dx, dy = x + 0.5 - cx, y + 0.5 - 16
                r = math.hypot(dx, dy)
                ang = math.atan2(dy, dx)
                # distance travelled along the belt (at mid radius 8), increasing in the direction of flow
                along = (ang - math.pi) * 8 if right else -ang * 8
                pos = (along - f) % 4
                if r < 2 or r >= 14:
                    c = (150, 150, 155)
                elif pos < 1:
                    c = (35, 35, 38)
                else:
                    c = (60, 60, 64)
                img.putpixel((x, y + 16 * f), c + (255,))
    return img


def escalator_textures(down=False, frames=8):
    """Animated grooved steps; the step edges scroll along the stairs (toward the high side for up)."""
    top = Image.new("RGBA", (16, 16 * frames))
    for f in range(frames):
        shift = (f if down else -f) * 2
        for y in range(16):
            for x in range(16):
                xx = (x + shift) % 16
                c = (170, 170, 175) if y % 2 == 0 else (110, 110, 115)
                if xx in (0, 8):
                    c = (230, 200, 40)
                top.putpixel((x, y + 16 * f), c + (255,))
    side = plain((120, 122, 128), 5, 3)
    d = ImageDraw.Draw(side)
    d.rectangle([0, 0, 15, 15], outline=(80, 80, 85, 255))
    return top, side


def decor_textures():
    tex = {}
    steel = Image.new("RGBA", (16, 16))
    noise_fill(steel, (0, 0, 15, 7), (150, 155, 165), 6, 4)      # rail (top half)
    noise_fill(steel, (0, 8, 15, 15), (70, 72, 78), 5, 5)        # ties (bottom half)
    tex["steel"] = steel
    wood = Image.new("RGBA", (16, 16))
    noise_fill(wood, (0, 0, 15, 7), (120, 120, 125), 6, 6)
    noise_fill(wood, (0, 8, 15, 15), (125, 85, 50), 10, 7)
    tex["wooden"] = wood
    dark = Image.new("RGBA", (16, 16))
    noise_fill(dark, (0, 0, 15, 7), (40, 40, 44), 4, 8)
    noise_fill(dark, (0, 8, 15, 15), (15, 15, 17), 3, 9)
    tex["darkride"] = dark
    return tex


def wrench_texture():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    for i in range(10):
        d.rectangle([3 + i, 12 - i, 4 + i, 13 - i], fill=(190, 190, 200, 255))
    d.rectangle([2, 11, 4, 14], fill=(200, 50, 50, 255))
    d.rectangle([1, 12, 5, 13], fill=(200, 50, 50, 255))
    d.polygon([(10, 1), (15, 1), (15, 6), (13, 6), (13, 3), (10, 3)], fill=(220, 220, 230, 255))
    d.rectangle([11, 4, 12, 5], fill=(0, 0, 0, 0))
    return img


# --------------------------------------------------------------------------- carts (palette texture)

# 16 colours, laid out 4x4 in a 16x16 texture; each face uses one 4x4 cell.
PALETTES = {
    "shell_pod": ["#2a1838", "#4b2a6b", "#6e3fa0", "#9a6ad0", "#8a1c2c", "#b8293f", "#d4af37", "#f0d878",
                  "#1a1a1a", "#3a3a3a", "#5a5a5a", "#8a8a8a", "#20304a", "#30507a", "#e0e0e0", "#ffffff"],
    "mine_train": ["#4a2f1a", "#6b4426", "#8b5a2b", "#a87444", "#3a3a3a", "#5c5c5c", "#7e7e7e", "#b0b0b0",
                   "#1a1a1a", "#7a1f1f", "#a63333", "#d4af37", "#f5d76e", "#2b4a2b", "#e0e0e0", "#ffffff"],
    "coaster_car": ["#0f2a5a", "#1c4ea0", "#2f74d0", "#6aa6f0", "#b01e1e", "#e03a3a", "#f2c12e", "#ffe27a",
                    "#151515", "#333333", "#555555", "#8a8a8a", "#c0c0c0", "#e6e6e6", "#202020", "#ffffff"],
}


def hexc(h):
    return tuple(int(h[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def palette_texture(colors):
    img = Image.new("RGBA", (16, 16))
    for i, c in enumerate(colors):
        cx, cy = i % 4, i // 4
        for x in range(4):
            for y in range(4):
                shade = 0 if (x + y) % 3 else 6
                r, g, b, a = hexc(c)
                img.putpixel((cx * 4 + x, cy * 4 + y), (max(0, r - shade), max(0, g - shade), max(0, b - shade), a))
    return img


def cell_uv(i):
    cx, cy = i % 4, i // 4
    return [cx * 4 + 0.5, cy * 4 + 0.5, cx * 4 + 3.5, cy * 4 + 3.5]


# Each part: (name, group, from, to, colour index, optional rotation dict)
# Models face NORTH (front at low z). Model y=8 is the bottom of the path block; the rider sits at about y=16.
CARTS = {
    "shell_pod": [
        ("base", "chassis", [0, 8, 0], [16, 11, 16], 8),
        ("bumper", "chassis", [-0.5, 8.5, -0.5], [16.5, 10, 16.5], 9),
        ("seat", "seat", [1.5, 11, 6], [14.5, 15, 14], 4),
        ("seat_back", "seat", [1.5, 15, 13], [14.5, 22, 15], 5),
        ("side_left", "shell", [0, 11, 1], [1.5, 21, 16], 1),
        ("side_right", "shell", [14.5, 11, 1], [16, 21, 16], 1),
        ("front", "shell", [0, 11, -0.5], [16, 18, 2], 2),
        ("back", "shell", [0, 11, 15], [16, 27, 17.5], 1),
        ("hood", "shell", [0.5, 27, 8], [15.5, 30, 17.5], 2),
        ("hood_trim", "shell", [0, 26, 7.5], [16, 27, 17.5], 6),
        ("hood_left", "shell", [0, 21, 12], [1.5, 27, 16], 1),
        ("hood_right", "shell", [14.5, 21, 12], [16, 27, 16], 1),
        ("lap_bar", "lap_bar", [2, 17, 3.5], [14, 18, 4.5], 6),
        ("lap_bar_left", "lap_bar", [2, 15, 3.5], [3, 17, 4.5], 6),
        ("lap_bar_right", "lap_bar", [13, 15, 3.5], [14, 17, 4.5], 6),
        ("trim_left", "shell", [-0.25, 20.5, 1], [1.75, 21.5, 16], 6),
        ("trim_right", "shell", [14.25, 20.5, 1], [16.25, 21.5, 16], 6),
    ],
    "mine_train": [
        ("floor", "chassis", [1, 10, -2], [15, 11, 18], 1),
        ("wheel_fl", "wheels", [0, 7, 0], [2, 11, 4], 8),
        ("wheel_fr", "wheels", [14, 7, 0], [16, 11, 4], 8),
        ("wheel_bl", "wheels", [0, 7, 12], [2, 11, 16], 8),
        ("wheel_br", "wheels", [14, 7, 12], [16, 11, 16], 8),
        ("axle_front", "wheels", [1, 8, 1.5], [15, 9, 2.5], 4),
        ("axle_back", "wheels", [1, 8, 13.5], [15, 9, 14.5], 4),
        ("wall_left", "body", [1, 11, -2], [2.5, 19, 18], 2),
        ("wall_right", "body", [13.5, 11, -2], [15, 19, 18], 2),
        ("wall_front", "body", [1, 11, -2], [15, 19, -0.5], 3),
        ("wall_back", "body", [1, 11, 16.5], [15, 21, 18], 2),
        ("band_left", "body", [0.75, 14, -2.25], [2.75, 15, 18.25], 5),
        ("band_right", "body", [13.25, 14, -2.25], [15.25, 15, 18.25], 5),
        ("bench", "seat", [2.5, 11, 8], [13.5, 15, 15], 0),
        ("bench_back", "seat", [2.5, 15, 14.5], [13.5, 20, 16.5], 1),
        ("lantern", "details", [7, 19, -3], [9, 22, -1], 11),
        ("lantern_glow", "details", [7.5, 19.5, -3.25], [8.5, 21.5, -2.75], 12),
        ("coupler", "details", [7, 9, 18], [9, 10, 20], 4),
    ],
    "coaster_car": [
        ("chassis", "chassis", [1, 8, -4], [15, 11, 20], 9),
        ("wheel_left", "wheels", [0, 7, 0], [1.5, 10, 4], 8),
        ("wheel_right", "wheels", [14.5, 7, 0], [16, 10, 4], 8),
        ("wheel_left_back", "wheels", [0, 7, 12], [1.5, 10, 16], 8),
        ("wheel_right_back", "wheels", [14.5, 7, 12], [16, 10, 16], 8),
        ("nose", "body", [2, 9, -8], [14, 14, -4], 1),
        ("nose_tip", "body", [3, 9.5, -10], [13, 12.5, -8], 4),
        ("side_left", "body", [1, 11, -4], [2.5, 17, 20], 1),
        ("side_right", "body", [13.5, 11, -4], [15, 17, 20], 1),
        ("dash", "body", [2.5, 11, -4], [13.5, 17, -2], 2),
        ("stripe_left", "body", [0.75, 13, -4], [2.75, 14, 20], 6),
        ("stripe_right", "body", [13.25, 13, -4], [15.25, 14, 20], 6),
        ("seat_front", "seats", [2.5, 11, 0], [13.5, 14.5, 7], 4),
        ("seat_back_front", "seats", [2.5, 14.5, 6], [13.5, 21, 8], 5),
        ("seat_rear", "seats", [2.5, 11, 10], [13.5, 14.5, 17], 4),
        ("seat_back_rear", "seats", [2.5, 14.5, 16], [13.5, 21, 18], 5),
        ("lap_bar_front", "lap_bars", [3, 16.5, 0], [13, 17.5, 1], 12),
        ("lap_bar_rear", "lap_bars", [3, 16.5, 10], [13, 17.5, 11], 12),
        ("tail", "body", [2, 9, 20], [14, 15, 22], 2),
    ],
}

# ---- Steam train: drawn in real pixels (x/z from the centre of the block, y from the bottom of the path block),
# then halved, because the game shows these models at double size (models can't be bigger than 3 blocks otherwise).
def half(parts):
    out = []
    for pname, group, frm, to, color in parts:
        out.append((pname, group, [8 + frm[0] / 2, 8 + frm[1] / 2, 8 + frm[2] / 2],
                    [8 + to[0] / 2, 8 + to[1] / 2, 8 + to[2] / 2], color))
    return out


def sym(name, group, x0, x1, y0, y1, z0, z1, color):
    """A pair of parts mirrored left/right (x0..x1 on the right side)."""
    return [(name + "_r", group, [x0, y0, z0], [x1, y1, z1], color),
            (name + "_l", group, [-x1, y0, z0], [-x0, y1, z1], color)]


def coach_parts():
    p = []
    for i, zc in enumerate((-14, 14)):
        p += sym(f"wheel{i}a", "bogies", 11, 15, 4, 12, zc - 8, zc - 2, 0)
        p += sym(f"wheel{i}b", "bogies", 11, 15, 4, 12, zc + 2, zc + 8, 0)
        p.append((f"bogie{i}", "bogies", [-13, 6, zc - 6], [13, 10, zc + 6], 1))
    p.append(("chassis", "body", [-16, 10, -24], [16, 13, 24], 15))
    p.append(("floor", "body", [-15, 13, -23], [15, 14, 23], 7))
    for i, zs in enumerate((-14, 0, 14)):
        p.append((f"bench{i}", "seats", [-13, 14, zs - 4], [13, 16, zs + 3], 8))
        p.append((f"bench{i}_back", "seats", [-13, 16, zs + 3], [13, 22, zs + 5], 8))
    # low sides so riders can see out
    p += sym("side", "body", 15, 16.5, 14, 17, -23, 23, 2)
    p += sym("side_trim", "body", 14.5, 17, 17, 18, -23.5, 23.5, 4)
    p.append(("front_rail", "body", [-16, 14, -24], [16, 17, -23], 2))
    p.append(("back_rail", "body", [-16, 14, 23], [16, 17, 24], 2))
    for zc in (-22, 22):
        p += sym(f"post{zc}", "canopy", 14, 16, 18, 44, zc - 1, zc + 1, 4)
    p.append(("roof_trim", "canopy", [-18.5, 42.5, -26.5], [18.5, 44, 26.5], 2))
    p.append(("roof", "canopy", [-18, 44, -26], [18, 46, 26], 6))
    p.append(("coupler", "body", [-2, 9, -30], [2, 11, -24], 0))
    return half(p)


def locomotive_parts():
    p = []
    p += sym("pilot_wheel_a", "wheels", 11, 15, 4, 10, -30, -25, 0)
    for i, zc in enumerate((-10, 5, 20)):
        p += sym(f"driver{i}", "wheels", 11, 15, 4, 20, zc - 6, zc + 6, 15)
        p += sym(f"hub{i}", "wheels", 15, 15.5, 11, 13, zc - 1, zc + 1, 4)
    p += sym("side_rod", "wheels", 15.5, 16, 11, 12, -12, 22, 13)
    p.append(("frame", "frame", [-12, 10, -34], [12, 15, 36], 0))
    p += sym("running_board", "frame", 10, 17, 15, 16, -30, 8, 0)
    p.append(("cowcatcher", "frame", [-12, 3, -40], [12, 10, -34], 2))
    p.append(("buffer_beam", "frame", [-14, 10, -36], [14, 14, -34], 2))
    p.append(("smokebox", "boiler", [-9, 16, -34], [9, 34, -26], 1))
    p.append(("boiler", "boiler", [-9, 16, -26], [9, 34, 8], 3))
    for i, zb in enumerate((-20, -8, 4)):
        p.append((f"band{i}", "boiler", [-9.5, 15.5, zb], [9.5, 34.5, zb + 1], 4))
    p.append(("headlamp", "boiler", [-3, 26, -37], [3, 32, -34], 9))
    p.append(("stack", "boiler", [-3, 34, -32], [3, 42, -26], 0))
    p.append(("stack_top", "boiler", [-6, 42, -35], [6, 47, -23], 0))
    p.append(("sand_dome", "boiler", [-3.5, 34, -16], [3.5, 39, -10], 4))
    p.append(("steam_dome", "boiler", [-3.5, 34, -4], [3.5, 39, 2], 4))
    p += sym("cab_side", "cab", 13, 15, 15, 32, 8, 34, 11)
    p += sym("cab_trim", "cab", 15, 15.5, 24, 25, 8, 34, 4)
    p.append(("cab_front", "cab", [-15, 15, 8], [15, 32, 10], 11))
    p.append(("cab_front_top", "cab", [-15, 38, 8], [15, 42, 10], 11))
    p.append(("cab_back", "cab", [-15, 15, 32], [15, 22, 34], 11))
    for zc in (9, 33):
        p += sym(f"cab_post{zc}", "cab", 13, 15, 32, 42, zc - 1, zc + 1, 11)
    p.append(("cab_roof", "cab", [-17, 42, 6], [17, 45, 36], 0))
    p.append(("coupler", "frame", [-2, 9, 36], [2, 11, 42], 0))
    return half(p)


CARTS["steam_train"] = coach_parts()
CARTS["steam_locomotive"] = locomotive_parts()
STEAM_PALETTE = ["#151515", "#3a3a3a", "#b22222", "#1f5a32", "#d4af37", "#f5d76e", "#efe6cc", "#9a6a3a",
                 "#5a3a1e", "#ffe680", "#ffffff", "#6a1a2a", "#2a4a7a", "#9aa0a8", "#c8c0a8", "#7a1414"]
PALETTES["steam_train"] = STEAM_PALETTE
PALETTES["steam_locomotive"] = STEAM_PALETTE


# ---- Train track (3 blocks wide). Palette texture: 0 ballast, 1 dark ballast, 2 tie, 3 rail, 4 rail shadow.
TRAIN_TRACK_PALETTE = ["#6e6a64", "#57534e", "#5c3d22", "#a6abb3", "#6a6e75"] + ["#000000"] * 11


def tbox(frm, to, color, rotation=None):
    e = {"from": frm, "to": to, "faces": faces_for(color)}
    if rotation:
        e["rotation"] = rotation
    return e


def train_straight():
    els = [tbox([-16, 0, 0], [32, 1, 16], 0)]
    for z in (2, 10):
        els.append(tbox([-14, 1, z], [30, 2, z + 3.5], 2))
    for x in (-6, 20):
        els.append(tbox([x, 2, 0], [x + 2, 4, 16], 3))
    return els


def clamp_box(frm, to):
    return [max(-16, min(32, v)) for v in frm], [max(-16, min(32, v)) for v in to]


def arc_piece(a, r, length, width, y0, y1, color, radial):
    """A box centred on the arc point at angle a (degrees) and radius r around the curve centre (32, 32),
    lying radially (ties) or along the curve (rails). Models only allow coordinates from -16 to 32, so each box is
    built axis-aligned around its own centre and turned in place."""
    ra = math.radians(a)
    cx, cz = 32 - r * math.cos(ra), 32 - r * math.sin(ra)
    # radial pieces lie along x for a <= 45 and along z beyond; curve-following pieces the other way round
    along_x = (a <= 45) == radial
    hl, hw = length / 2, width / 2
    if along_x:
        frm, to = [cx - hl, y0, cz - hw], [cx + hl, y1, cz + hw]
    else:
        frm, to = [cx - hw, y0, cz - hl], [cx + hw, y1, cz + hl]
    angle = -a if a <= 45 else 90 - a
    frm, to = clamp_box(frm, to)
    return tbox(frm, to, color, {"origin": [cx, y0, cz], "axis": "y", "angle": round(angle, 3)})


def train_curve():
    """A wide 90-degree curve covering the corner block and the block either side of it (facing north: it comes
    in from the south edge of the block south of the corner and leaves at the east edge of the block east of it)."""
    els = []
    for k in range(18):
        a = (k + 0.5) * 5
        els.append(arc_piece(a, 24, 46, 2 * 46 * math.sin(math.radians(2.5)) + 0.4, 0, 1, 0, True))
    for k in range(5):
        a = (k + 0.5) * 18
        els.append(arc_piece(a, 24, 44, 3.5, 1, 2, 2, True))
    for r in (11, 37):
        segs = 15
        for k in range(segs):
            a = (k + 0.5) * 90 / segs
            seg_len = 2 * r * math.sin(math.radians(90 / segs / 2)) + 0.6
            els.append(arc_piece(a, r, seg_len, 2, 2, 4, 3, False))
    return els


# ---- Five-wide train track, drawn by item displays at double size (one block = 8 model units, centre at 8).
# Model forward is -z, right is +x. Rails 3 blocks apart (gauge), ties 4.4 blocks long, ballast 5 blocks wide.
WIDE_RAILS = (-1.5, 1.5)


def wide_straight():
    els = [tbox([-12, 8, 4], [28, 8.5, 12], 0)]
    els.append(tbox([-12, 8.02, 4], [-10, 8.6, 12], 1))
    els.append(tbox([26, 8.02, 4], [28, 8.6, 12], 1))
    els.append(tbox([-9.6, 8.5, 6.6], [25.6, 9.5, 9.4], 2))
    for off in WIDE_RAILS:
        x = 8 + off * 8
        els.append(tbox([x - 0.9, 8.5, 4], [x + 0.9, 9.6, 12], 4))
        els.append(tbox([x - 0.6, 9.6, 4], [x + 0.6, 11, 12], 3))
    return els


def wide_curve_segment(right, radius=6.5, step=9.0):
    """One 9-degree slice of a big curve; the game turns each slice to follow the circle."""
    def half_len(off):
        r = radius - (off if right else -off)
        return r * math.tan(math.radians(step / 2)) * 1.06 * 8

    els = []
    for off in (-2, -1, 0, 1, 2):
        hl = half_len(off)
        x0 = 8 + (off - 0.5) * 8
        els.append(tbox([x0, 8, 8 - hl], [x0 + 8, 8.5, 8 + hl], 0 if abs(off) < 2 else 1))
    els.append(tbox([-9.6, 8.5, 6.6], [25.6, 9.5, 9.4], 2))
    for off in WIDE_RAILS:
        x = 8 + off * 8
        hl = half_len(off)
        els.append(tbox([x - 0.9, 8.5, 8 - hl], [x + 0.9, 9.6, 8 + hl], 4))
        els.append(tbox([x - 0.6, 9.6, 8 - hl], [x + 0.6, 11, 8 + hl], 3))
    return els


def wide_slope():
    rot = {"angle": 45, "axis": "x", "origin": [8, 12, 8], "rescale": True}
    out = []
    for e in wide_straight():
        e = dict(e)
        e["from"] = [e["from"][0], e["from"][1] + 4, e["from"][2]]
        e["to"] = [e["to"][0], e["to"][1] + 4, e["to"][2]]
        e["rotation"] = rot
        out.append(e)
    return out


def mirror_x(elements):
    out = []
    for e in elements:
        e = dict(e)
        e["from"], e["to"] = [16 - e["to"][0], e["from"][1], e["from"][2]], [16 - e["from"][0], e["to"][1], e["to"][2]]
        if "rotation" in e:
            r = dict(e["rotation"])
            r["origin"] = [16 - r["origin"][0], r["origin"][1], r["origin"][2]]
            if r["axis"] != "x":
                r["angle"] = -r["angle"]
            e["rotation"] = r
        out.append(e)
    return out


def slope_of(elements):
    rot = {"angle": 45, "axis": "x", "origin": [8, 8, 8], "rescale": True}
    out = []
    for e in elements:
        e = dict(e)
        e["from"] = [e["from"][0], e["from"][1] + 7, e["from"][2]]
        e["to"] = [e["to"][0], e["to"][1] + 7, e["to"][2]]
        e["rotation"] = rot
        out.append(e)
    return out


# ---- Dreamineer Team maintenance cart (normal size). Texture 128x128: palette cells, with the
# "DREAMINEER TEAM" lettering in the bottom-right corner (cells 14 and 15).
MAINT_PALETTE = ["#151515", "#3a3d44", "#6b35c0", "#4a1f8a", "#d4af37", "#ff9a1f", "#efe6cc", "#9a6a3a",
                 "#5a3a1e", "#ffe680", "#ffffff", "#9aa0a8", "#7a4fd0", "#c0c4ca", "#4a1f8a", "#4a1f8a"]


def maint_texture():
    img = palette_texture(MAINT_PALETTE).resize((128, 128), Image.NEAREST)
    d = ImageDraw.Draw(img)
    d.rectangle([64, 96, 127, 127], fill=hexc("#4a1f8a"))
    d.rectangle([64, 96, 127, 97], fill=hexc("#d4af37"))
    d.rectangle([64, 126, 127, 127], fill=hexc("#d4af37"))
    try:
        font = ImageFont.load_default(size=10)
    except TypeError:
        font = ImageFont.load_default()
    for text, y in (("DREAMINEER", 99), ("TEAM", 112)):
        w = d.textlength(text, font=font)
        d.text((96 - w / 2, y), text, font=font, fill=hexc("#ffffff"))
    return img


LETTER_UV = [8, 12, 16, 16]


def maint_model():
    def b(frm, to, c, faces=None):
        f = faces_for(c)
        if faces:
            f.update(faces)
        return {"from": frm, "to": to, "faces": f}
    els = []
    for x0, x1 in ((0, 2), (14, 16)):
        for z0, z1 in ((-6, -1), (17, 22)):
            els.append(b([x0, 8, z0], [x1, 13, z1], 0))
    els.append(b([1, 10, -8], [15, 12, 26], 1))                 # chassis
    els.append(b([2, 12, -8], [14, 17, 2], 2))                  # hood
    els.append(b([1, 10, -9], [15, 13, -8], 1))                 # bumper
    els.append(b([3, 14, -8.5], [5, 16, -8], 9))                # headlights
    els.append(b([11, 14, -8.5], [13, 16, -8], 9))
    els.append(b([3, 12, 4], [13, 15, 10], 8))                  # seat
    els.append(b([3, 15, 9], [13, 21, 11], 8))                  # seat back
    els.append(b([7, 12, 1], [9, 19, 3], 0))                    # steering column
    els.append(b([5, 18.5, 0.5], [11, 19.5, 4], 0))             # steering wheel
    for x0, x1 in ((2, 3), (13, 14)):
        for z0, z1 in ((-1, 0), (10, 11)):
            els.append(b([x0, 12, z0], [x1, 29.5, z1], 11))     # roof posts
    els.append(b([1, 29.5, -3], [15, 31, 12], 6))               # roof
    els.append(b([7, 31, 4], [9, 32, 6], 5))                  # amber beacon
    els.append(b([1, 12, 11], [15, 13, 26], 7))                 # cargo bed floor
    letters = {"uv": LETTER_UV, "texture": "#0"}
    els.append(b([0.5, 12, 11], [1.5, 18, 26], 3, {"west": letters}))
    els.append(b([14.5, 12, 11], [15.5, 18, 26], 3, {"east": letters}))
    els.append(b([1, 12, 25], [15, 18, 26], 3))                 # tailgate
    els.append(b([1.5, 13, 11], [14.5, 18, 11.5], 3))           # bed front
    return {"textures": {"0": f"{NS}:item/maintenance_cart", "particle": f"{NS}:item/maintenance_cart"},
            "elements": els, "display": GUI_DISPLAY}


# ---- Double-decker bus: an original old-fashioned open-platform double-decker. Drawn in real pixels (x right,
# y up from the ground, z from the middle, front at -z) and shown at 3x size, so model units are a third of that.
BUS_PALETTE = ["#1f4d2b", "#163a20", "#efe6cc", "#e8c21a", "#151515", "#a9c7d6", "#6a6e75", "#3a3d44",
               "#ffe680", "#c0c4ca", "#7a4a2a", "#5a3a1e", "#ffffff", "#222222", "#d4af37", "#b22222"]
BUS_SCALE = 3
BUS_GROUND = -12  # model y of the ground


def bus_parts():
    p = []
    G, DG, CREAM, YEL, BLK, GLASS, GREY, DARK, LAMP, SILVER, SEAT, FLOOR, WHITE, BOARD, GOLD, RED = range(16)
    W = 23  # half width
    # wheels: black tyres with big yellow hubs
    for i, zc in enumerate((-44, 40)):
        p += sym(f"tyre{i}", "wheels", 17, 22, 0, 16, zc - 8, zc + 8, BLK)
        p += sym(f"hub{i}", "wheels", 22, 23.5, 3, 13, zc - 5, zc + 5, YEL)
    p.append(("chassis", "body", [-20, 4, -62], [20, 8, 62], DARK))
    p.append(("floor", "body", [-21, 8, -63], [21, 9, 63], FLOOR))
    # lower deck: green panels, window band with pillars
    p += sym("lower_panel", "body", 21, W, 8, 22, -64, 54, G)
    p += sym("skirt", "body", 21, W + 0.5, 6, 9, -64, 64, DG)
    for z in range(-64, 55, 16):
        p += sym(f"lower_pillar{z}", "body", 21, W, 22, 42, z, z + 2, G)
    p += sym("lower_sill", "body", 21, W + 0.3, 21, 22.5, -64, 54, CREAM)
    # open rear platform with a pole
    p.append(("platform_pole", "body", [-21, 9, 61], [-19.5, 42, 62.5], SILVER))
    # between the decks: cream band
    p += sym("band", "body", 21, W + 0.3, 42, 48, -64, 64, CREAM)
    p.append(("band_front", "body", [-W, 42, -64.3], [W, 48, -62], CREAM))
    p.append(("band_back", "body", [-W, 42, 62], [W, 48, 64.3], CREAM))
    p.append(("upper_floor", "body", [-21, 46, -62], [21, 48, 62], FLOOR))
    # upper deck
    p += sym("upper_panel", "body", 21, W, 48, 56, -64, 64, G)
    for z in list(range(-64, 63, 16)) + [62]:
        p += sym(f"upper_pillar{z}", "body", 21, W, 56, 74, z, z + 2, G)
    p += sym("upper_sill", "body", 21, W + 0.3, 55, 56.5, -64, 64, CREAM)
    p.append(("upper_front_panel", "body", [-W, 48, -64], [W, 56, -62], G))
    p += sym("upper_front_post", "body", 19, W, 56, 74, -64, -62, G)
    p.append(("upper_front_mid", "body", [-1, 56, -64], [1, 74, -62], G))
    p.append(("upper_back_panel", "body", [-W, 48, 62], [W, 56, 64], G))
    p += sym("upper_back_post", "body", 15, W, 56, 74, 62, 64, G)
    p.append(("roof", "body", [-W, 74, -64], [W, 78, 64], G))
    p.append(("roof_top", "body", [-20, 78, -60], [20, 80, 60], DG))
    p.append(("destination", "body", [-14, 49, -64.6], [14, 55, -64], BOARD))
    p.append(("destination_text", "body", [-11, 51, -64.8], [11, 53, -64.6], GOLD))
    # front: half cab on the right, bonnet and radiator in the middle
    p.append(("front_lower", "body", [-W, 8, -64], [W, 22, -62], G))
    p.append(("radiator", "body", [-8, 8, -66], [8, 24, -64], SILVER))
    p.append(("bonnet", "body", [-10, 22, -66], [10, 26, -54], G))
    p += sym("headlamp", "body", 15, 20, 12, 17, -65.5, -64, LAMP)
    p.append(("bumper", "body", [-W, 5, -66], [W, 8, -64], BLK))
    p.append(("windscreen_frame_r", "body", [21, 22, -64], [W, 42, -62], G))
    p.append(("windscreen_frame_l", "body", [-W, 22, -64], [-21, 42, -62], G))
    p.append(("windscreen_mid", "body", [-1, 22, -64], [1, 42, -62], G))
    p.append(("steering_wheel", "cab", [10, 24, -56], [18, 30, -55], BLK))
    # seats: pairs of benches on both decks, staircase at the back
    for deck, fy in (("lower", 9), ("upper", 48)):
        rows = (-48, -24, 0) if deck == "lower" else (-48, -22, 4, 30)
        for zr in rows:
            p += sym(f"{deck}_seat{zr}", "seats", 3, 19, fy, fy + 6, zr - 4, zr + 4, SEAT)
            p += sym(f"{deck}_back{zr}", "seats", 3, 19, fy + 6, fy + 14, zr + 4, zr + 6, SEAT)
    p.append(("driver_seat", "seats", [8, 9, -50], [19, 15, -42], SEAT))
    for i in range(5):
        y = 9 + i * 7.5
        p.append((f"stair{i}", "stairs", [5, y, 54 - i * 6], [19, y + 2, 60 - i * 6], DARK))
    # rear lights
    p += sym("tail_lamp", "body", 18, 21, 14, 18, 62, 64.4, RED)
    return p


def bus_model():
    els = []
    for pname, group, frm, to, color in bus_parts():
        cv = lambda v, i: (BUS_GROUND + v / BUS_SCALE) if i == 1 else 8 + v / BUS_SCALE
        e = {"name": pname, "from": [cv(frm[i], i) for i in range(3)], "to": [cv(to[i], i) for i in range(3)],
             "faces": faces_for(color)}
        els.append(e)
    display = {
        "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.32, 0.32, 0.32]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.15, 0.15, 0.15]},
        "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.15, 0.15, 0.15]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.15, 0.15, 0.15]},
        "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
    }
    return {"textures": {"0": f"{NS}:item/double_decker_bus", "particle": f"{NS}:item/double_decker_bus"},
            "elements": els, "display": display}


GUI_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, -2, 0], "scale": [0.45, 0.45, 0.45]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, -4, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.3, 0.3, 0.3]},
    "head": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.6, 0.6, 0.6]},
}


def faces_for(color, uv_fn=cell_uv):
    return {f: {"uv": uv_fn(color), "texture": "#0"} for f in ("north", "east", "south", "west", "up", "down")}


def cart_model(name):
    elements = []
    for part in CARTS[name]:
        pname, group, frm, to, color = part[:5]
        e = {"name": pname, "from": frm, "to": to, "faces": faces_for(color)}
        elements.append(e)
    return {
        "credit": "Dreamineer Department - edit in Blockbench (open the .bbmodel in /blockbench)",
        "textures": {"0": f"{NS}:item/cart/{name}", "particle": f"{NS}:item/cart/{name}"},
        "elements": elements,
        "display": GUI_DISPLAY,
    }


def bbmodel(name, img, scale=4):
    """A Blockbench 'Java Block/Item' project of the cart, with the texture embedded."""
    big = img.resize((16 * scale, 16 * scale), Image.NEAREST)
    buf = io.BytesIO()
    big.save(buf, "PNG")
    data_url = "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()
    res = 16 * scale
    elements, groups = [], {}
    for part in CARTS[name]:
        pname, group, frm, to, color = part[:5]
        uid = str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/{pname}"))
        uv = [v * scale for v in cell_uv(color)]
        elements.append({
            "name": pname, "box_uv": False, "rescale": False, "locked": False, "render_order": "default",
            "allow_mirror_modeling": True, "from": frm, "to": to, "autouv": 0, "color": color % 8,
            "origin": [8, 8, 8],
            "faces": {f: {"uv": uv, "texture": 0} for f in ("north", "east", "south", "west", "up", "down")},
            "type": "cube", "uuid": uid,
        })
        groups.setdefault(group, []).append(uid)
    outliner = []
    for g, children in groups.items():
        outliner.append({"name": g, "origin": [8, 8, 8], "color": 0,
                         "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/group/{g}")),
                         "export": True, "isOpen": True, "locked": False, "visibility": True,
                         "autouv": 0, "children": children})
    return {
        "meta": {"format_version": "4.10", "model_format": "java_block", "box_uv": False},
        "name": name, "parent": "", "ambientocclusion": True, "front_gui_light": False,
        "visible_box": [1, 1, 0], "variable_placeholders": "", "variable_placeholder_buttons": [],
        "unhandled_root_fields": {},
        "resolution": {"width": res, "height": res},
        "elements": elements, "outliner": outliner,
        "textures": [{
            "path": "", "name": f"{name}.png", "folder": "item/cart", "namespace": NS, "id": "0",
            "width": res, "height": res, "uv_width": res, "uv_height": res,
            "particle": True, "use_as_default": False, "layers_enabled": False, "sync_to_project": "",
            "render_mode": "default", "render_sides": "auto", "frame_time": 1, "frame_order_type": "loop",
            "frame_order": "", "frame_interpolate": False, "visible": True, "internal": True, "saved": False,
            "uuid": str(uuid.uuid5(uuid.NAMESPACE_URL, f"{name}/texture")),
            "relative_path": f"../src/main/resources/assets/{NS}/textures/item/cart/{name}.png",
            "source": data_url,
        }],
        "display": GUI_DISPLAY,
    }


# --------------------------------------------------------------------------- decorative track models

def rail_layout(style):
    """Returns (rails x-ranges, tie x-range, rail height range, tie height range)."""
    if style == "darkride":
        return [(5, 7), (9, 11)], (0, 16), (1, 2), (0, 1)
    return [(3, 5), (11, 13)], (1, 15), (1, 3), (0, 1)


RAIL_UV = [0, 0, 16, 8]
TIE_UV = [0, 8, 16, 16]


def box(frm, to, uv, rotation=None, name=None):
    e = {"from": frm, "to": to,
         "faces": {f: {"uv": uv, "texture": "#0"} for f in ("north", "east", "south", "west", "up", "down")}}
    if rotation:
        e["rotation"] = rotation
    if name:
        e["name"] = name
    return e


def decor_straight(style):
    rails, tie, ry, ty = rail_layout(style)
    els = []
    if style == "darkride":
        els.append(box([0, ty[0], 0], [16, ty[1], 16], TIE_UV, name="floor"))
    else:
        for z in (1.5, 7, 12.5):
            els.append(box([tie[0], ty[0], z], [tie[1], ty[1], z + 2], TIE_UV, name="tie"))
    for x0, x1 in rails:
        els.append(box([x0, ry[0], 0], [x1, ry[1], 16], RAIL_UV, name="rail"))
    return els


def decor_curve(style):
    """Curve from the south edge turning to the east edge (for facing north). Built from pixel runs."""
    rails, tie, ry, ty = rail_layout(style)
    radii = [(16 - x1, 16 - x0) for x0, x1 in rails]  # distance from the east edge at the south side
    els = []
    if style == "darkride":
        els.append(box([0, ty[0], 0], [16, ty[1], 16], TIE_UV, name="floor"))
    for z in range(16):
        for kind, (r0, r1) in enumerate(radii):
            run = None
            for x in range(16):
                dx, dz = 16 - (x + 0.5), 16 - (z + 0.5)
                r = math.hypot(dx, dz)
                inside = r0 <= r <= r1
                if inside and run is None:
                    run = x
                if (not inside or x == 15) and run is not None:
                    end = x + 1 if inside else x
                    els.append(box([run, ry[0], z], [end, ry[1], z + 1], RAIL_UV, name="rail"))
                    run = None
    if style != "darkride":
        lo, hi = min(r[0] for r in radii) - 1.5, max(r[1] for r in radii) + 1.5
        for ang in (22.5, 67.5):
            # tie along the radius at this angle, approximated with pixel runs
            for z in range(16):
                for x in range(16):
                    dx, dz = 16 - (x + 0.5), 16 - (z + 0.5)
                    r = math.hypot(dx, dz)
                    a = math.degrees(math.atan2(dz, dx))
                    if lo <= r <= hi and abs(a - ang) < 7:
                        els.append(box([x, ty[0], z], [x + 1, ty[1], z + 1], TIE_UV, name="tie"))
    return els


def decor_slope(style):
    """Rises toward the north, from the bottom of the south edge to the top of the north edge
    (like vanilla's raised rail): the flat piece lifted half a block and tilted 45 degrees."""
    rot = {"angle": 45, "axis": "x", "origin": [8, 8, 8], "rescale": True}
    els = []
    for e in decor_straight(style):
        e["from"] = [e["from"][0], e["from"][1] + 7, e["from"][2]]
        e["to"] = [e["to"][0], e["to"][1] + 7, e["to"][2]]
        e["rotation"] = rot
        els.append(e)
    return els


# --------------------------------------------------------------------------- main

TRACK_KINDS = ["track", "direction_track", "speed_track", "rotation_track", "stop_track",
               "station_track", "trigger_track", "lift_track", "gravity_track", "loop_track", "exit_station",
               "lap_counter"]
HORIZONTAL_Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def item_def(name, model):
    write_json(f"items/{name}.json", {"model": {"type": "minecraft:model", "model": model}})


def main():
    lang = {"itemGroup.darkride": "Dreamineer Department", "item.darkride.ride_wrench": "Ride Wrench"}

    # Invisible path blocks: a model with no shape, only a particle texture (shown while holding the wrench).
    icons = track_icons()
    for kind in TRACK_KINDS + ["ride_activator", "ride_gate"]:
        save_png(icons[kind], f"textures/block/{kind}.png")
        write_json(f"models/block/{kind}.json", {"textures": {"particle": f"{NS}:block/{kind}"}})
        parts = [{"apply": {"model": f"{NS}:block/{kind}"}}]
        if kind in TRACK_KINDS:
            # Visible track drawn on the control block (applied by clicking it with a track piece).
            for style in ("steel", "wooden", "darkride", "train"):
                for shape in ("straight", "curve", "slope"):
                    for d, y in HORIZONTAL_Y.items():
                        part = {"when": {"skin": style, "shape": shape, "skin_facing": d},
                                "apply": {"model": f"{NS}:block/{style}_track_{shape}"}}
                        if y:
                            part["apply"]["y"] = y
                        parts.append(part)
        write_json(f"blockstates/{kind}.json", {"multipart": parts})
        write_json(f"models/item/{kind}.json", {"parent": "minecraft:item/generated",
                                                "textures": {"layer0": f"{NS}:block/{kind}"}})
        item_def(kind, f"{NS}:item/{kind}")
    names = {"track": "Ride Path", "direction_track": "Direction Block", "speed_track": "Speed Block",
             "rotation_track": "Rotation Block", "stop_track": "Stop Block", "station_track": "Entrance Station",
             "trigger_track": "Scene Trigger Block", "lift_track": "Lift Hill Block", "gravity_track": "Gravity Block",
             "ride_activator": "Ride Activator", "ride_gate": "Ride Gate", "loop_track": "Loop Block", "exit_station": "Exit Station",
             "lap_counter": "Lap Counter"}
    for k, v in names.items():
        lang[f"block.darkride.{k}"] = v

    # Speaker
    side, front = speaker_textures()
    save_png(side, "textures/block/speaker_side.png")
    save_png(front, "textures/block/speaker_front.png")
    write_json("models/block/speaker.json", {"parent": "minecraft:block/cube", "textures": {
        "particle": f"{NS}:block/speaker_side", "down": f"{NS}:block/speaker_side", "up": f"{NS}:block/speaker_front",
        "north": f"{NS}:block/speaker_front", "south": f"{NS}:block/speaker_front",
        "east": f"{NS}:block/speaker_front", "west": f"{NS}:block/speaker_front"}})
    write_json("blockstates/speaker.json", {"multipart": [{"apply": {"model": f"{NS}:block/speaker"}}]})
    item_def("speaker", f"{NS}:block/speaker")
    lang["block.darkride.speaker"] = "Speaker"

    # Moving walkway (animated belt on top)
    save_png(belt_texture(), "textures/block/walkway_belt.png")
    with open(os.path.join(A, "textures/block/walkway_belt.png.mcmeta"), "w") as f:
        json.dump({"animation": {"frametime": 2}}, f, indent=2)
    esc_top, esc_side = escalator_textures()
    esc_down_top, _ = escalator_textures(down=True)
    save_png(esc_side, "textures/block/escalator_side.png")
    for name, img in (("escalator_steps", esc_top), ("escalator_steps_down", esc_down_top)):
        save_png(img, f"textures/block/{name}.png")
        with open(os.path.join(A, f"textures/block/{name}.png.mcmeta"), "w") as f:
            json.dump({"animation": {"frametime": 3}}, f, indent=2)
    write_json("models/block/moving_walkway.json", {"parent": "minecraft:block/cube", "textures": {
        "particle": f"{NS}:block/escalator_side", "down": f"{NS}:block/escalator_side", "up": f"{NS}:block/walkway_belt",
        "north": f"{NS}:block/escalator_side", "south": f"{NS}:block/escalator_side",
        "east": f"{NS}:block/escalator_side", "west": f"{NS}:block/escalator_side"}})
    write_json("blockstates/moving_walkway.json", {"variants": {
        f"facing={d}": {"model": f"{NS}:block/moving_walkway", **({"y": y} if y else {})} for d, y in HORIZONTAL_Y.items()}})
    item_def("moving_walkway", f"{NS}:block/moving_walkway")
    lang["block.darkride.moving_walkway"] = "Moving Walkway"

    # Escalators: vanilla stairs model (its high step is on the east side), rotated so the high step faces FACING.
    esc_y = {"east": 0, "south": 90, "west": 180, "north": 270}
    for name, steps, label in (("escalator", "escalator_steps", "Escalator (Up)"),
                               ("escalator_down", "escalator_steps_down", "Escalator (Down)")):
        write_json(f"models/block/{name}.json", {"parent": "minecraft:block/stairs", "textures": {
            "particle": f"{NS}:block/escalator_side", "bottom": f"{NS}:block/escalator_side",
            "top": f"{NS}:block/{steps}", "side": f"{NS}:block/escalator_side"}})
        write_json(f"blockstates/{name}.json", {"variants": {
            f"facing={d}": {"model": f"{NS}:block/{name}", **({"y": y} if y else {})} for d, y in esc_y.items()}})
        item_def(name, f"{NS}:block/{name}")
        lang[f"block.darkride.{name}"] = label

    # Curved moving walkways (animated belt that sweeps round the corner)
    for name, right, label in (("moving_walkway_curve_right", True, "Moving Walkway (Right Curve)"),
                               ("moving_walkway_curve_left", False, "Moving Walkway (Left Curve)")):
        save_png(curve_belt_texture(right), f"textures/block/{name}.png")
        with open(os.path.join(A, f"textures/block/{name}.png.mcmeta"), "w") as f:
            json.dump({"animation": {"frametime": 2}}, f, indent=2)
        write_json(f"models/block/{name}.json", {"parent": "minecraft:block/cube", "textures": {
            "particle": f"{NS}:block/escalator_side", "down": f"{NS}:block/escalator_side", "up": f"{NS}:block/{name}",
            "north": f"{NS}:block/escalator_side", "south": f"{NS}:block/escalator_side",
            "east": f"{NS}:block/escalator_side", "west": f"{NS}:block/escalator_side"}})
        write_json(f"blockstates/{name}.json", {"variants": {
            f"facing={d}": {"model": f"{NS}:block/{name}", **({"y": y} if y else {})} for d, y in HORIZONTAL_Y.items()}})
        item_def(name, f"{NS}:block/{name}")
        lang[f"block.darkride.{name}"] = label

    # Decorative track
    dtex = decor_textures()
    builders = {"straight": decor_straight, "curve": decor_curve, "slope": decor_slope}
    save_png(palette_texture(TRAIN_TRACK_PALETTE), "textures/block/decor/train_track.png")
    save_png(palette_texture(TRAIN_TRACK_PALETTE), "textures/item/train_track.png")
    wide = {"straight_wide": wide_straight, "slope_wide": wide_slope,
            "curve_right": lambda: wide_curve_segment(True), "curve_left": lambda: wide_curve_segment(False)}
    for name, fn in wide.items():
        write_json(f"models/item/train_track/{name}.json", {
            "textures": {"0": f"{NS}:item/train_track", "particle": f"{NS}:item/train_track"},
            "elements": fn(),
        })
        item_def(f"train_track/{name}", f"{NS}:item/train_track/{name}")
    train_builders = {"straight": train_straight, "curve": train_curve, "curve_left": lambda: mirror_x(train_curve()),
                      "slope": lambda: slope_of(train_straight())}
    train_names = {"straight": "Straight", "curve": "Right Curve", "curve_left": "Left Curve", "slope": "Slope"}
    for shape, fn in train_builders.items():
        name = f"train_track_{shape}"
        write_json(f"models/block/{name}.json", {
            "textures": {"0": f"{NS}:block/decor/train_track", "particle": f"{NS}:block/decor/train_track"},
            "elements": fn(),
            "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, -3, 0], "scale": [0.3, 0.3, 0.3]}},
        })
        write_json(f"blockstates/{name}.json", {"variants": {
            f"facing={d}": {"model": f"{NS}:block/{name}", **({"y": y} if y else {})} for d, y in HORIZONTAL_Y.items()}})
        item_def(name, f"{NS}:block/{name}")
        lang[f"block.darkride.{name}"] = f"Train Track ({train_names[shape]})"
    for style, img in dtex.items():
        save_png(img, f"textures/block/decor/{style}_track.png")
        for shape, fn in builders.items():
            name = f"{style}_track_{shape}"
            write_json(f"models/block/{name}.json", {
                "textures": {"0": f"{NS}:block/decor/{style}_track", "particle": f"{NS}:block/decor/{style}_track"},
                "elements": fn(style),
                "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, -3, 0], "scale": [0.625, 0.625, 0.625]}},
            })
            write_json(f"blockstates/{name}.json", {"variants": {
                f"facing={d}": {"model": f"{NS}:block/{name}", **({"y": y} if y else {})} for d, y in HORIZONTAL_Y.items()}})
            item_def(name, f"{NS}:block/{name}")
            lang[f"block.darkride.{name}"] = f"{style.replace('darkride', 'Dark Ride').title()} Track ({shape.title()})"

    # Wrench
    save_png(wrench_texture(), "textures/item/ride_wrench.png")
    write_json("models/item/ride_wrench.json", {"parent": "minecraft:item/handheld",
                                                "textures": {"layer0": f"{NS}:item/ride_wrench"}})
    item_def("ride_wrench", f"{NS}:item/ride_wrench")

    # Carts
    bb_dir = os.path.join(ROOT, "blockbench")
    os.makedirs(bb_dir, exist_ok=True)
    for name, colors in PALETTES.items():
        img = palette_texture(colors)
        save_png(img, f"textures/item/cart/{name}.png")
        write_json(f"models/item/cart/{name}.json", cart_model(name))
        item_def(f"cart/{name}", f"{NS}:item/cart/{name}")
        with open(os.path.join(bb_dir, f"{name}.bbmodel"), "w") as f:
            json.dump(bbmodel(name, img), f, indent=1)
    lang["item.darkride.cart.steam_train"] = "Steam Train"

    # Maintenance cart
    save_png(palette_texture(BUS_PALETTE), "textures/item/double_decker_bus.png")
    write_json("models/item/double_decker_bus.json", bus_model())
    item_def("double_decker_bus", f"{NS}:item/double_decker_bus")
    lang["item.darkride.double_decker_bus"] = "Double-Decker Bus"
    save_png(maint_texture(), "textures/item/maintenance_cart.png")
    write_json("models/item/maintenance_cart.json", maint_model())
    item_def("maintenance_cart", f"{NS}:item/maintenance_cart")
    lang["item.darkride.maintenance_cart"] = "Dreamineer Team Maintenance Cart"

    # Dreamineer Chest (item look only; it places a normal chest full of the mod's items)
    dpal = ["#2a1050", "#4a1f8a", "#6b35c0", "#9a6ae8", "#d4af37", "#f5d76e", "#fff3b0", "#ffffff",
            "#1a0a30", "#7a2fd0", "#40e0ff", "#a0f6ff", "#ff7ad9", "#ffc2ee", "#3a3a3a", "#000000"]
    dimg = palette_texture(dpal)
    # sprinkle sparkles on the purple cells
    for (sx, sy) in ((1, 1), (6, 2), (9, 5), (13, 1), (2, 6)):
        dimg.putpixel((sx, sy), hexc("#ffffff"))
    save_png(dimg, "textures/item/dreamineer_chest.png")
    def dbox(frm, to, color):
        return {"from": frm, "to": to, "faces": faces_for(color)}
    write_json("models/item/dreamineer_chest.json", {
        "textures": {"0": f"{NS}:item/dreamineer_chest", "particle": f"{NS}:item/dreamineer_chest"},
        "elements": [
            dbox([1, 0, 1], [15, 10, 15], 2),
            dbox([0.75, 9, 0.75], [15.25, 10.5, 15.25], 4),
            dbox([1, 10.5, 1], [15, 14, 15], 1),
            dbox([2, 14, 2], [14, 15, 14], 3),
            dbox([0.75, 0, 0.75], [2.25, 14, 2.25], 4),
            dbox([13.75, 0, 0.75], [15.25, 14, 2.25], 4),
            dbox([0.75, 0, 13.75], [2.25, 14, 15.25], 4),
            dbox([13.75, 0, 13.75], [15.25, 14, 15.25], 4),
            dbox([7, 7, 0.5], [9, 11, 1], 5),
            dbox([7.5, 15, 7.5], [8.5, 17, 8.5], 10),
            dbox([6.5, 15.5, 7.75], [9.5, 16.5, 8.25], 11),
        ],
        "display": {
            "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
            "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
            "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
            "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
            "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
        },
    })
    item_def("dreamineer_chest", f"{NS}:item/dreamineer_chest")

    # Ride Reset button and Control Panel (palette-textured models, rotate with facing)
    cpal = ["#3a3d44", "#55595f", "#2a2c30", "#d4af37", "#d02020", "#ff6050", "#2eb84a", "#f0c419",
            "#1a2a4a", "#40e0ff", "#c8ccd2", "#101010", "#ffffff", "#7a1010", "#0f5a2a", "#8a6a00"]
    save_png(palette_texture(cpal), "textures/block/controls.png")

    def cbox(frm, to, color):
        return {"from": frm, "to": to, "faces": faces_for(color)}
    control_models = {
        "ride_reset": [
            cbox([3, 0, 3], [13, 6, 13], 0),
            cbox([3.5, 6, 3.5], [12.5, 7, 12.5], 7),
            cbox([5, 7, 5], [11, 9, 11], 4),
            cbox([6, 9, 6], [10, 10, 10], 5),
            cbox([2.75, 2, 2.75], [13.25, 3, 13.25], 11),
        ],
        "control_panel": [
            cbox([1, 0, 1], [15, 10, 15], 0),
            cbox([0.75, 10, 0.75], [15.25, 11, 15.25], 10),
            cbox([1, 11, 1], [15, 12, 15], 2),
            cbox([2.5, 12, 2.5], [13.5, 12.25, 7.5], 8),
            cbox([3, 12.25, 3], [13, 12.5, 7], 9),
            cbox([3, 12, 9.5], [5, 13, 11.5], 6),
            cbox([6.5, 12, 9.5], [8.5, 13, 11.5], 7),
            cbox([10.5, 12, 9], [13.5, 13, 12], 15),
            cbox([11, 13, 9.5], [13, 14, 11.5], 4),
            cbox([1, 4, 0.5], [15, 5, 1], 3),
        ],
    }
    for name, elements in control_models.items():
        write_json(f"models/block/{name}.json", {
            "textures": {"0": f"{NS}:block/controls", "particle": f"{NS}:block/controls"},
            "elements": elements,
            "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}},
        })
        write_json(f"blockstates/{name}.json", {"multipart": [
            {"when": {"facing": d}, "apply": {"model": f"{NS}:block/{name}", **({"y": y} if y else {})}}
            for d, y in HORIZONTAL_Y.items()]})
        item_def(name, f"{NS}:block/{name}")
    # Animated swing gate: 4 looks x 5 swing stages (0 = shut, 4 = fully open)
    gate_pals = {
        "iron": ["#4a4d52", "#8a8f96", "#b8bcc2", "#2a2c30"],
        "wooden": ["#5a3a1e", "#8a5a30", "#b07a45", "#3a2410"],
        "golden": ["#6b35c0", "#d4af37", "#f5d76e", "#4a1f8a"],
        "queue": ["#2a2c30", "#d02020", "#f0f0f0", "#101010"],
    }
    for style, pal in gate_pals.items():
        save_png(palette_texture(pal + ["#000000"] * 12), f"textures/block/gate_{style}.png")
        for stage in range(5):
            ang = 22.5 * stage
            def leaf(x0, x1, hinge, sign):
                rot = {"origin": [hinge, 8, 8], "axis": "y", "angle": sign * ang} if stage else None
                parts = [
                    ([x0, 2, 7.5], [x1, 4, 8.5], 1), ([x0, 11, 7.5], [x1, 13, 8.5], 1),
                    ([min(x0, x1) + 2, 4, 7.75], [min(x0, x1) + 3, 11, 8.25], 2),
                    ([max(x0, x1) - 3, 4, 7.75], [max(x0, x1) - 2, 11, 8.25], 2),
                    ([(x0 + x1) / 2 - 0.5, 4, 7.75], [(x0 + x1) / 2 + 0.5, 11, 8.25], 2),
                    ([8 - 0.75 if hinge < 8 else 8, 1, 7.25], [8 if hinge < 8 else 8.75, 14, 8.75], 3),
                ]
                out = []
                for frm, to, c in parts:
                    e = {"from": frm, "to": to, "faces": faces_for(c)}
                    if rot:
                        e["rotation"] = rot
                    out.append(e)
                return out
            elements = [cbox([0, 0, 6.5], [1.5, 16, 9.5], 0), cbox([14.5, 0, 6.5], [16, 16, 9.5], 0),
                        cbox([-0.25, 15, 6.25], [1.75, 16.5, 9.75], 3), cbox([14.25, 15, 6.25], [16.25, 16.5, 9.75], 3)]
            elements += leaf(1.5, 8, 1.5, 1) + leaf(8, 14.5, 14.5, -1)
            write_json(f"models/block/gate/{style}_{stage}.json", {
                "textures": {"0": f"{NS}:block/gate_{style}", "particle": f"{NS}:block/gate_{style}"},
                "elements": elements,
                "display": {"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]}},
            })
    variants = {}
    for d, y in HORIZONTAL_Y.items():
        for style in gate_pals:
            for stage in range(5):
                variants[f"facing={d},stage={stage},style={style}"] = {"model": f"{NS}:block/gate/{style}_{stage}", **({"y": y} if y else {})}
    write_json("blockstates/animated_gate.json", {"variants": variants})
    item_def("animated_gate", f"{NS}:block/gate/iron_0")
    lang["block.darkride.animated_gate"] = "Animated Ride Gate"
    lang["block.darkride.ride_reset"] = "Ride Reset Button"
    lang["block.darkride.control_panel"] = "Ride Control Panel"

    write_json("lang/en_us.json", dict(sorted(lang.items())))

    # Mod icon (128x128): a coaster car icon on a dark background
    icon = Image.new("RGBA", (128, 128), (25, 15, 40, 255))
    d = ImageDraw.Draw(icon)
    d.arc([-40, 30, 168, 230], 200, 340, fill=(200, 200, 210, 255), width=6)
    d.rounded_rectangle([34, 52, 94, 84], 10, fill=(110, 63, 160, 255), outline=(212, 175, 55, 255), width=3)
    d.ellipse([40, 78, 54, 92], fill=(30, 30, 30, 255))
    d.ellipse([74, 78, 88, 92], fill=(30, 30, 30, 255))
    save_png(icon, "icon.png")


if __name__ == "__main__":
    main()
