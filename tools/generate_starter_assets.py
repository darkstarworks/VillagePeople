#!/usr/bin/env python3
"""
Clean-room asset generator for VillagePeople.

Generates 100% original Blockbench (.bbmodel) source rigs under art_src/models/
(kept outside the shipped .jar so artists can open and iterate directly in Blockbench)
and matching UV-aligned handcrafted-style pixel-art textures under
src/main/resources/assets/villagepeople/textures/entity/.

Run tools/bbmodel_export.py afterward (or pass --export) to export every .bbmodel
into src/main/resources/assets/villagepeople/models/mob/.
"""

from __future__ import annotations

import argparse
import json
import math
import uuid as uuid_mod
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
ART_MODELS = ROOT / "art_src" / "models"
RES_MODELS = ROOT / "src" / "main" / "resources" / "assets" / "villagepeople" / "models" / "mob"
RES_TEX = ROOT / "src" / "main" / "resources" / "assets" / "villagepeople" / "textures" / "entity"
RES_ICON = ROOT / "src" / "main" / "resources" / "assets" / "villagepeople" / "icon.png"

RGBA = tuple[int, int, int, int]


def stable_uuid(tag: str) -> str:
    return str(uuid_mod.uuid5(uuid_mod.NAMESPACE_URL, f"villagepeople:{tag}"))


def clamp_byte(v: float) -> int:
    return max(0, min(255, int(round(v))))


def shade(rgba: RGBA, factor: float) -> RGBA:
    """Hue-shifted pixel-art shading: shadows cool slightly, highlights warm gently."""
    r, g, b, a = rgba
    if factor < 1.0:
        depth = 1.0 - factor
        return (
            clamp_byte(r * (factor - depth * 0.09)),
            clamp_byte(g * (factor - depth * 0.03)),
            clamp_byte(b * (factor + depth * 0.14)),
            a,
        )
    if factor > 1.0:
        lift = factor - 1.0
        return (
            clamp_byte(r * (factor + lift * 0.08) + lift * 6.0),
            clamp_byte(g * (factor + lift * 0.04) + lift * 4.0),
            clamp_byte(b * (factor - lift * 0.04)),
            a,
        )
    return rgba


def blend(c1: RGBA, c2: RGBA, t: float) -> RGBA:
    return (
        clamp_byte(c1[0] + (c2[0] - c1[0]) * t),
        clamp_byte(c1[1] + (c2[1] - c1[1]) * t),
        clamp_byte(c1[2] + (c2[2] - c1[2]) * t),
        clamp_byte(c1[3] + (c2[3] - c1[3]) * t),
    )


def tex_hash(x: int, y: int, salt: int = 0) -> int:
    n = (x * 374761393 + y * 668265263 + salt * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return (n ^ (n >> 16)) & 0xFF


@dataclass
class CubeSpec:
    name: str
    frm: tuple[float, float, float]
    to: tuple[float, float, float]
    uv: tuple[int, int]
    color: RGBA = (200, 200, 200, 255)
    accent: RGBA | None = None
    inflate: float = 0.0
    rotation: tuple[float, float, float] = (0.0, 0.0, 0.0)
    origin: tuple[float, float, float] | None = None
    mirror: bool = False
    # Material / detail pattern:
    # shaded, face_villager, face_baby, face_zombie, face_llama, face_golem,
    # pupil, eyelid, nose, brow, robe, sleeve, boot, hoof, llama_muzzle, llama_ear,
    # stripe, woven, leather, straw, wood, book, goggle, leaf, flower, metal,
    # golem_plate, fur, crystal
    pattern: str = "shaded"
    emissive_color: RGBA | None = None


@dataclass
class BoneSpec:
    name: str
    origin: tuple[float, float, float]
    rotation: tuple[float, float, float] = (0.0, 0.0, 0.0)
    emissive: bool = False
    cubes: list[CubeSpec] = field(default_factory=list)
    children: list["BoneSpec"] = field(default_factory=list)


class ShelfPacker:
    """Deterministic shelf UV packer guaranteeing zero UV overlap inside texture bounds."""

    def __init__(self, width: int, height: int) -> None:
        self.width = width
        self.height = height
        self.x = 0
        self.y = 0
        self.row_h = 0

    def alloc(self, dx: float, dy: float, dz: float) -> tuple[int, int]:
        ix = max(1, int(math.ceil(abs(dx))))
        iy = max(1, int(math.ceil(abs(dy))))
        iz = max(1, int(math.ceil(abs(dz))))
        w = max(2, 2 * iz + 2 * ix)
        h = max(2, iz + iy)
        if self.x + w > self.width:
            self.x = 0
            self.y += self.row_h
            self.row_h = 0
        if self.y + h > self.height:
            raise RuntimeError(
                f"Texture sheet {self.width}x{self.height} overflowed placing box ({dx}x{dy}x{dz}) at y={self.y}"
            )
        u, v = self.x, self.y
        self.x += w
        self.row_h = max(self.row_h, h)
        return (u, v)


def auto_pack_uvs(bones: list[BoneSpec], tex_w: int, tex_h: int) -> list[CubeSpec]:
    packer = ShelfPacker(tex_w, tex_h)
    all_cubes: list[CubeSpec] = []

    def walk(b: BoneSpec) -> None:
        for c in b.cubes:
            dx = c.to[0] - c.frm[0]
            dy = c.to[1] - c.frm[1]
            dz = c.to[2] - c.frm[2]
            c.uv = packer.alloc(dx, dy, dz)
            all_cubes.append(c)
        for ch in b.children:
            walk(ch)

    for b in bones:
        walk(b)
    return all_cubes


def build_bbmodel_dict(
    model_name: str,
    tex_w: int,
    tex_h: int,
    bones: list[BoneSpec],
    metadata: dict[str, Any] | None = None,
) -> dict[str, Any]:
    elements: list[dict[str, Any]] = []
    elem_counter = [0]

    def build_group(bone: BoneSpec, path: str) -> dict[str, Any]:
        grp_path = f"{path}/{bone.name}"
        children_out: list[Any] = []
        for cube in bone.cubes:
            elem_counter[0] += 1
            cuuid = stable_uuid(f"{model_name}:{grp_path}:{cube.name}:{elem_counter[0]}")
            elem: dict[str, Any] = {
                "name": cube.name,
                "box_uv": True,
                "rescale": False,
                "locked": False,
                "from": [round(v, 4) for v in cube.frm],
                "to": [round(v, 4) for v in cube.to],
                "autouv": 0,
                "color": 0,
                "origin": [round(v, 4) for v in (cube.origin if cube.origin is not None else bone.origin)],
                "uv_offset": [int(cube.uv[0]), int(cube.uv[1])],
                "uuid": cuuid,
            }
            if abs(cube.inflate) > 1e-5:
                elem["inflate"] = round(cube.inflate, 4)
            if any(abs(r) > 1e-5 for r in cube.rotation):
                elem["rotation"] = [round(r, 4) for r in cube.rotation]
            if cube.mirror:
                elem["mirror_uv"] = True
            elements.append(elem)
            children_out.append(cuuid)

        for ch in bone.children:
            children_out.append(build_group(ch, grp_path))

        grp: dict[str, Any] = {
            "name": bone.name,
            "origin": [round(v, 4) for v in bone.origin],
            "color": 0,
            "uuid": stable_uuid(f"{model_name}:{grp_path}"),
            "export": True,
            "mirror_uv": False,
            "isOpen": True,
            "locked": False,
            "visibility": True,
            "autouv": 0,
            "children": children_out,
        }
        if any(abs(r) > 1e-5 for r in bone.rotation):
            grp["rotation"] = [round(r, 4) for r in bone.rotation]
        if bone.emissive:
            grp["emissive"] = True
        return grp

    outliner = [build_group(b, "") for b in bones]
    data: dict[str, Any] = {
        "meta": {
            "format_version": "4.10",
            "model_format": "modded_entity",
            "box_uv": True,
        },
        "name": model_name,
        "model_identifier": f"villagepeople:{model_name}",
        "visible_box": [1, 1, 0],
        "variable_placeholders": "",
        "variable_placeholder_buttons": [],
        "timeline_setups": [],
        "unhandled_root_fields": {},
        "resolution": {"width": tex_w, "height": tex_h},
        "elements": elements,
        "outliner": outliner,
        "textures": [],
    }
    if metadata:
        data["villagepeople"] = metadata
    return data


def paint_cube_uv(
    img: Image.Image,
    cube: CubeSpec,
    override_color: RGBA | None = None,
    override_accent: RGBA | None = None,
    emissive_only: bool = False,
) -> None:
    if emissive_only and cube.emissive_color is None:
        return
    base = cube.emissive_color if emissive_only else (override_color or cube.color)
    if base is None:
        return
    accent = override_accent if override_accent is not None else (cube.accent or shade(base, 0.80))

    u, v = cube.uv
    dx = max(1, int(math.ceil(abs(cube.to[0] - cube.frm[0]))))
    dy = max(1, int(math.ceil(abs(cube.to[1] - cube.frm[1]))))
    dz = max(1, int(math.ceil(abs(cube.to[2] - cube.frm[2]))))

    # Match Minecraft's floor() UV stride for thin/fractional detail cubes
    fdx = int(math.floor(abs(cube.to[0] - cube.frm[0])))
    fdz = int(math.floor(abs(cube.to[2] - cube.frm[2])))
    ux = max(1, fdx)

    px = img.load()
    w_img, h_img = img.size
    salt = sum(ord(ch) for ch in cube.name)

    def put(x: int, y: int, col: RGBA) -> None:
        if 0 <= x < w_img and 0 <= y < h_img:
            px[x, y] = col

    def fill_rect(
        x0: int,
        y0: int,
        rw: int,
        rh: int,
        col: RGBA,
        grain: float = 0.055,
        v_grad: float = 0.0,
    ) -> None:
        for yy in range(rh):
            t_y = (yy / max(1, rh - 1)) - 0.5 if rh > 1 else 0.0
            row_col = shade(col, 1.0 - t_y * v_grad) if abs(v_grad) > 1e-4 else col
            for xx in range(rw):
                c = row_col
                if grain > 0.0 and not emissive_only:
                    h = tex_hash(x0 + xx, y0 + yy, salt)
                    if h < 42:
                        c = shade(row_col, 1.0 + grain)
                    elif h > 212:
                        c = shade(row_col, 1.0 - grain * 1.15)
                put(x0 + xx, y0 + yy, c)

    # Fill entire bounding box first (guarantees zero transparent seams on fractional cubes)
    total_w = 2 * dz + 2 * dx
    total_h = dz + dy
    fill_rect(u, v, total_w, total_h, base, grain=0.0 if emissive_only else 0.045)

    # Emissive glow core gradient (brighter center pixel, rich saturated outer rim)
    if emissive_only:
        fx0, fy0 = u + fdz, v + fdz
        bright_core = blend(base, (255, 255, 255, 255), 0.36)
        soft_rim = shade(base, 0.86)
        if dx >= 2 and dy >= 2:
            for yy in range(dy):
                for xx in range(dx):
                    edge = xx == 0 or yy == 0 or xx == dx - 1 or yy == dy - 1
                    put(fx0 + xx, fy0 + yy, soft_rim if (edge and dx >= 3 and dy >= 3) else bright_core if (xx == dx // 2 and yy == dy // 2) else base)
        else:
            put(fx0, fy0, bright_core)
        return

    # Standard Minecraft box-UV face coordinates
    fx0, fy0 = u + fdz, v + fdz
    rx0, ry0 = u, v + fdz
    lx0, ly0 = u + fdz + ux, v + fdz
    bx0, by0 = u + fdz + ux + fdz, v + fdz
    tx0, ty0 = u + fdz, v
    bot_x0, bot_y0 = u + fdz + ux, v

    # Base directional shading with subtle top-to-bottom vertical ambient occlusion
    vgrad = 0.09 if dy >= 4 else 0.04
    fill_rect(tx0, ty0, dx, dz, shade(base, 1.11), grain=0.05)
    fill_rect(bot_x0, bot_y0, dx, dz, shade(base, 0.74), grain=0.04)
    fill_rect(rx0, ry0, dz, dy, shade(base, 0.93), grain=0.05, v_grad=vgrad)
    fill_rect(fx0, fy0, dx, dy, base, grain=0.05, v_grad=vgrad)
    fill_rect(lx0, ly0, dz, dy, shade(base, 0.91), grain=0.05, v_grad=vgrad)
    fill_rect(bx0, by0, dx, dy, shade(base, 0.86), grain=0.05, v_grad=vgrad)

    pat = cube.pattern

    if pat == "robe":
        # Tailored tunic with vertical cloth folds, front lapel opening, collar shadow & stitched hem trim
        for face_x, face_w, is_front in ((fx0, dx, True), (bx0, dx, False), (rx0, dz, False), (lx0, dz, False)):
            if face_w < 3 or dy < 3:
                continue
            # Soft vertical fabric pleats
            for xx in range(face_w):
                if (xx % 3 == 1) and dy >= 5:
                    for yy in range(1, dy - 2):
                        put(face_x + xx, fy0 + yy, shade(base, 0.93 if is_front else 0.86))
            # Collar shadow along top row
            fill_rect(face_x, fy0, face_w, 1, shade(base, 0.82), grain=0.02)
            # Front center tunic lapel + undershirt peek on taller torsos
            if is_front and face_w >= 6 and dy >= 6:
                mid = face_w // 2
                under = blend(accent, (238, 228, 208, 255), 0.35)
                put(face_x + mid - 1, fy0, under)
                put(face_x + mid, fy0, under)
                for yy in range(1, dy - 2):
                    put(face_x + mid - 1, fy0 + yy, shade(base, 0.80))
                    put(face_x + mid, fy0 + yy, shade(base, 1.07))
            # Decorative geometric hem border along bottom 2px
            if dy >= 4:
                fill_rect(face_x, fy0 + dy - 2, face_w, 2, shade(accent, 0.92), grain=0.03)
                for xx in range(face_w):
                    if xx % 2 == 0:
                        put(face_x + xx, fy0 + dy - 2, shade(accent, 1.12))
                    else:
                        put(face_x + xx, fy0 + dy - 1, shade(accent, 0.78))
            # Waist sash highlight on tall torsos
            if dy >= 9:
                wy = fy0 + dy - 3
                fill_rect(face_x, wy, face_w, 1, shade(accent, 0.74), grain=0.02)
                if is_front and face_w >= 6:
                    put(face_x + face_w // 2 - 1, wy, shade(accent, 1.16))
                    put(face_x + face_w // 2, wy, shade(accent, 1.16))

    elif pat == "sleeve":
        # Sleeves with shoulder shadow, elbow crease, and embroidered wrist cuffs
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            if face_w < 2 or dy < 3:
                continue
            # Top shoulder shadow
            fill_rect(face_x, fy0, face_w, 1, shade(base, 0.84), grain=0.02)
            # Elbow fold
            if dy >= 6:
                fill_rect(face_x, fy0 + dy // 2, face_w, 1, shade(base, 0.86), grain=0.02)
            # Decorative cuff near wrist
            cuff_y = fy0 + dy - 2
            fill_rect(face_x, cuff_y, face_w, 1, accent, grain=0.02)
            for xx in range(face_w):
                if xx % 2 == 0:
                    put(face_x + xx, cuff_y, shade(accent, 1.12))
            # Wrist/hem rim
            fill_rect(face_x, fy0 + dy - 1, face_w, 1, shade(base, 0.76), grain=0.02)

    elif pat == "boot":
        # Upper trousers + darker leather cuffed boots on the lower portion of legs
        boot_col = shade(blend(base, (62, 44, 32, 255), 0.55), 0.82)
        cuff_col = shade(boot_col, 1.24)
        boot_h = max(1, min(4, dy // 3 + (1 if dy >= 6 else 0)))
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            # Inner leg seam shadow
            if dy > boot_h:
                fill_rect(face_x, fy0, face_w, 1, shade(base, 0.78), grain=0.02)
            # Boot cuff + leather body + dark sole
            by = fy0 + dy - boot_h
            fill_rect(face_x, by, face_w, boot_h, boot_col, grain=0.04)
            if boot_h >= 2:
                fill_rect(face_x, by, face_w, 1, cuff_col, grain=0.03)
                fill_rect(face_x, fy0 + dy - 1, face_w, 1, shade(boot_col, 0.72), grain=0.02)
        # Toe highlight on front face
        if dx >= 2 and boot_h >= 2:
            put(fx0 + dx // 2, fy0 + dy - 2, shade(boot_col, 1.26))

    elif pat == "hoof":
        # Woolly llama leg tapering into darker cloven hooves at the bottom 2px
        hoof_col = shade(blend(base, (66, 54, 46, 255), 0.72), 0.78)
        hoof_h = 2 if dy >= 6 else 1
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            # Subtle wool tufts on upper leg
            for yy in range(max(0, dy - hoof_h)):
                for xx in range(face_w):
                    if (xx + yy * 2) % 3 == 0:
                        put(face_x + xx, fy0 + yy, shade(base, 1.07))
            # Dark cloven hooves
            fill_rect(face_x, fy0 + dy - hoof_h, face_w, hoof_h, hoof_col, grain=0.03)
            if face_w >= 3:
                put(face_x + face_w // 2, fy0 + dy - 1, shade(hoof_col, 0.65))

    elif pat == "stripe":
        # Clean tailored border trim with stitched highlight & subtle cloth folds
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            if dy >= 3:
                fill_rect(face_x, fy0 + dy - 2, face_w, 2, accent, grain=0.03)
                for xx in range(face_w):
                    if xx % 2 == 0:
                        put(face_x + xx, fy0 + dy - 2, shade(accent, 1.12))
                    else:
                        put(face_x + xx, fy0 + dy - 1, shade(accent, 0.82))
            if dy >= 7:
                fill_rect(face_x, fy0 + dy // 2, face_w, 1, shade(accent, 0.92), grain=0.02)
                fill_rect(face_x, fy0 + dy // 2 + 1, face_w, 1, shade(base, 0.84), grain=0.02)
            if dy >= 4:
                fill_rect(face_x, fy0, face_w, 1, shade(base, 1.07), grain=0.02)

    elif pat == "woven":
        # Rich tapestry weave with alternating diamond/zigzag embroidered trim along top & bottom edges
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            for yy in range(dy):
                for xx in range(face_w):
                    if (xx + yy) % 2 == 0:
                        put(face_x + xx, fy0 + yy, shade(base, 1.04))
                    elif (xx * 2 + yy) % 5 == 0:
                        put(face_x + xx, fy0 + yy, shade(base, 0.91))
            if dy >= 3:
                # Bottom embroidered border + diamond accents
                fill_rect(face_x, fy0 + dy - 2, face_w, 2, shade(accent, 0.92), grain=0.02)
                for xx in range(face_w):
                    if xx % 2 == 0:
                        put(face_x + xx, fy0 + dy - 2, shade(accent, 1.18))
                        if dy >= 5:
                            put(face_x + xx, fy0 + dy - 3, shade(accent, 0.96))
                    else:
                        put(face_x + xx, fy0 + dy - 1, shade(accent, 0.78))
            if dy >= 6:
                # Subtle top collar trim
                for xx in range(face_w):
                    if xx % 2 == 1:
                        put(face_x + xx, fy0, shade(accent, 1.08))
                    else:
                        put(face_x + xx, fy0, shade(base, 0.82))

    elif pat == "leather":
        # Hand-stitched tanned leather with beveled border, saddle-stitch dots & brass buckle clasp
        stitch = shade(accent, 1.14)
        dark_edge = shade(base, 0.72)
        for face_x, face_w, is_front in ((fx0, dx, True), (bx0, dx, False), (rx0, dz, False), (lx0, dz, False)):
            if face_w >= 3 and dy >= 3:
                # Beveled dark edge outline
                fill_rect(face_x, fy0 + dy - 1, face_w, 1, dark_edge, grain=0.02)
                fill_rect(face_x, fy0, face_w, 1, shade(base, 1.10), grain=0.02)
                for yy in range(dy):
                    put(face_x, fy0 + yy, shade(base, 0.82))
                    put(face_x + face_w - 1, fy0 + yy, dark_edge)
                # Perimeter saddle stitching
                if face_w >= 4 and dy >= 4:
                    for yy in range(1, dy - 1, 2):
                        put(face_x + 1, fy0 + yy, stitch)
                        put(face_x + face_w - 2, fy0 + yy, stitch)
                # Center strap + brass clasp on front/back
                if dy >= 5 and face_w >= 4:
                    sy = fy0 + dy // 2
                    fill_rect(face_x, sy, face_w, 1, shade(base, 0.74), grain=0.01)
                    if is_front:
                        put(face_x + face_w // 2, sy, shade(accent, 1.24))
                        if face_w >= 6:
                            put(face_x + face_w // 2 - 1, sy, shade(accent, 1.18))

    elif pat == "straw":
        # Woven sunlit wheat straw hat with diagonal weave & crisp crimson hatband
        for face_x, face_w in ((tx0, dx), (fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            face_y = ty0 if face_x == tx0 else fy0
            face_h = dz if face_x == tx0 else dy
            for yy in range(face_h):
                for xx in range(face_w):
                    mod = (xx + yy) % 4
                    if mod == 0:
                        put(face_x + xx, face_y + yy, shade(base, 1.12))
                    elif mod == 2:
                        put(face_x + xx, face_y + yy, shade(base, 0.87))
                    elif mod == 3:
                        put(face_x + xx, face_y + yy, shade(base, 0.95))
        # Ribbon band along bottom row of crown (when dy >= 3)
        if dy >= 3:
            for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
                fill_rect(face_x, fy0 + dy - 1, face_w, 1, accent, grain=0.03)
                for xx in range(0, face_w, 3):
                    put(face_x + xx, fy0 + dy - 1, shade(accent, 1.14))

    elif pat == "wood":
        # Horizontal woven wicker / timber slats with warm grain & dark seams
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            for yy in range(dy):
                is_seam = (yy % 2 == 1)
                for xx in range(face_w):
                    if is_seam:
                        put(face_x + xx, fy0 + yy, shade(base, 0.82 if (xx + yy) % 2 == 0 else 0.74))
                    else:
                        put(face_x + xx, fy0 + yy, shade(base, 1.10 if (xx % 3 == 0) else 0.98))
            if dy >= 3:
                fill_rect(face_x, fy0, face_w, 1, accent, grain=0.03)
                fill_rect(face_x, fy0 + dy - 1, face_w, 1, shade(accent, 0.82), grain=0.03)

    elif pat == "book":
        # Embossed crimson leather book cover with golden corners & spine filigree
        for face_x, face_w, face_y, face_h in (
            (tx0, dx, ty0, dz),
            (fx0, dx, fy0, dy),
            (bx0, dx, by0, dy),
            (rx0, dz, ry0, dy),
            (lx0, dz, ly0, dy),
        ):
            if face_w >= 4 and face_h >= 2:
                # Corner gold bosses
                for cx, cy in ((face_x, face_y), (face_x + face_w - 1, face_y), (face_x, face_y + face_h - 1), (face_x + face_w - 1, face_y + face_h - 1)):
                    put(cx, cy, shade(accent, 1.14))
                # Inner gold frame on top cover
                if face_x == tx0 and face_w >= 6 and face_h >= 6:
                    for xx in range(2, face_w - 2):
                        put(face_x + xx, face_y + 1, accent)
                        put(face_x + xx, face_y + face_h - 2, accent)
                    for yy in range(2, face_h - 2):
                        put(face_x + 1, face_y + yy, accent)
                        put(face_x + face_w - 2, face_y + yy, accent)
                    put(face_x + face_w // 2, face_y + face_h // 2, shade(accent, 1.20))

    elif pat == "goggle":
        # Brass workshop goggle rim surrounding a glossy cyan-tinted glass lens
        lens = accent
        rim = shade(base, 0.94)
        for yy in range(dy):
            for xx in range(dx):
                border = (xx == 0 or yy == 0 or xx == dx - 1 or yy == dy - 1)
                if border:
                    put(fx0 + xx, fy0 + yy, shade(rim, 1.18 if (xx == 0 or yy == 0) else 0.78))
                else:
                    # Glossy lens with top-left specular gleam
                    if xx == 1 and yy == 1:
                        put(fx0 + xx, fy0 + yy, blend(lens, (255, 255, 255, 255), 0.55))
                    else:
                        put(fx0 + xx, fy0 + yy, shade(lens, 0.88 if yy == dy - 2 else 1.04))

    elif pat == "leaf":
        # Lush veined leaf / lily-pad surface with sunlit highlights and deep organic ridges
        for face_x, face_w, face_y, face_h in ((tx0, dx, ty0, dz), (fx0, dx, fy0, dy), (bx0, dx, by0, dy), (rx0, dz, ry0, dy), (lx0, dz, ly0, dy)):
            for yy in range(face_h):
                for xx in range(face_w):
                    h = tex_hash(face_x + xx, face_y + yy, salt + 7)
                    if (xx == face_w // 2 or yy == face_h // 2) and face_x == tx0:
                        put(face_x + xx, face_y + yy, shade(accent, 0.94))
                    elif h < 55:
                        put(face_x + xx, face_y + yy, shade(base, 1.14))
                    elif h > 195:
                        put(face_x + xx, face_y + yy, accent)

    elif pat == "flower":
        # Layered blossom petals with glowing warm yellow stamen center on top face
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            for xx in range(face_w):
                put(face_x + xx, fy0, shade(accent, 1.08))
                if dy >= 2:
                    put(face_x + xx, fy0 + dy - 1, shade(base, 0.82))
        if dx >= 2 and dz >= 2:
            put(tx0 + dx // 2, ty0 + dz // 2, (248, 224, 96, 255))

    elif pat == "metal":
        # Forged metallic bevel: crisp bright top/left catchlight, dark bottom/right bevel, corner rivets
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            if face_w >= 2 and dy >= 2:
                fill_rect(face_x, fy0, face_w, 1, shade(base, 1.15), grain=0.03)
                fill_rect(face_x, fy0 + dy - 1, face_w, 1, shade(base, 0.74), grain=0.03)
                for yy in range(dy):
                    put(face_x, fy0 + yy, shade(base, 1.09))
                    put(face_x + face_w - 1, fy0 + yy, shade(base, 0.78))
            if face_w >= 3 and dy >= 3:
                for rx, ry in (
                    (face_x + 1, fy0 + 1),
                    (face_x + face_w - 2, fy0 + 1),
                    (face_x + 1, fy0 + dy - 2),
                    (face_x + face_w - 2, fy0 + dy - 2),
                ):
                    put(rx, ry, shade(base, 1.24))

    elif pat == "golem_plate":
        # Ancient forged iron-golem masonry plates with beveled seams, bolts & subtle weathered pitting
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            if face_w >= 3 and dy >= 3:
                fill_rect(face_x, fy0, face_w, 1, shade(base, 1.14), grain=0.04)
                fill_rect(face_x, fy0 + dy - 1, face_w, 1, shade(base, 0.74), grain=0.04)
                for yy in range(dy):
                    put(face_x, fy0 + yy, shade(base, 1.07))
                    put(face_x + face_w - 1, fy0 + yy, shade(base, 0.78))
                # Forged plate panel seam lines
                if dy >= 8:
                    mid_y = fy0 + dy // 2
                    fill_rect(face_x + 1, mid_y, max(1, face_w - 2), 1, shade(base, 0.78), grain=0.02)
                    fill_rect(face_x + 1, mid_y + 1, max(1, face_w - 2), 1, shade(base, 1.10), grain=0.02)
                if face_w >= 10 and dy >= 8:
                    # Sculpted chest breastplate contour
                    for yy in range(2, dy - 2):
                        put(face_x + face_w // 2, fy0 + yy, shade(base, 0.80))
                        put(face_x + face_w // 2 - 1, fy0 + yy, shade(base, 1.08))
                    # Corner bolt rivets
                    for bx, by in ((2, 2), (face_w - 3, 2), (2, dy - 3), (face_w - 3, dy - 3)):
                        put(face_x + bx, fy0 + by, shade(base, 0.68))
                        put(face_x + bx, fy0 + by - 1, shade(base, 1.20))

    elif pat == "fur":
        # Soft clumped fur/fleece texture with subsurface shadow pockets & fluffy trim flecks
        for face_x, face_w, face_y, face_h in (
            (tx0, dx, ty0, dz),
            (fx0, dx, fy0, dy),
            (bx0, dx, by0, dy),
            (rx0, dz, ry0, dy),
            (lx0, dz, ly0, dy),
        ):
            for yy in range(face_h):
                for xx in range(face_w):
                    h = tex_hash(face_x + xx, face_y + yy, salt + 19)
                    if h < 52:
                        put(face_x + xx, face_y + yy, shade(base, 1.11))
                    elif h > 205:
                        put(face_x + xx, face_y + yy, shade(base, 0.84))
            # Fluffy edge trim along bottom edge of side/front faces
            if face_x != tx0 and face_h >= 2:
                for xx in range(face_w):
                    if xx % 2 == 0:
                        put(face_x + xx, face_y + face_h - 1, shade(accent, 1.06))
                    else:
                        put(face_x + xx, face_y + max(0, face_h - 2), shade(accent, 0.90))

    elif pat == "pupil":
        # Rich, soulful iris shading: upper-lid cast shadow on top, warm sunlit lower iris
        dark_top = shade(base, 0.72)
        bright_low = shade(base, 1.16)
        fill_rect(fx0, fy0, dx, dy, base, grain=0.0)
        if dy >= 2:
            fill_rect(fx0, fy0, dx, 1, dark_top, grain=0.0)
            fill_rect(fx0, fy0 + dy - 1, dx, 1, bright_low, grain=0.0)
        if dx >= 2 and dy >= 2:
            put(fx0 + dx - 1, fy0 + dy - 1, blend(base, (255, 255, 255, 255), 0.28))

    elif pat == "eyelid":
        # Soft upper lid + crisp darker lash-line along bottom edge so blinks & sleeping eyes pop!
        fill_rect(fx0, fy0, dx, dy, base, grain=0.02)
        if dy >= 2:
            fill_rect(fx0, fy0, dx, 1, shade(base, 1.06), grain=0.0)
            fill_rect(fx0, fy0 + dy - 1, dx, 1, shade(base, 0.64), grain=0.0)

    elif pat == "nose":
        # Warm bridge highlight down front + gentle shadow at bottom tip
        fill_rect(fx0, fy0, dx, dy, base, grain=0.03)
        if dx >= 2 and dy >= 2:
            fill_rect(fx0, fy0, 1, max(1, dy - 1), shade(base, 1.08), grain=0.02)
            fill_rect(fx0, fy0 + dy - 1, dx, 1, shade(base, 0.80), grain=0.02)

    elif pat == "brow":
        # Sculpted eyebrow with subtle sunlit upper ridge & darker lower shadow
        fill_rect(fx0, fy0, dx, dy, base, grain=0.04)
        if dy >= 1:
            for xx in range(dx):
                put(fx0 + xx, fy0, shade(base, 1.08 if xx % 2 == 0 else 0.94))

    elif pat == "llama_muzzle":
        # Lighter soft cream snout with adorable dark split llama nose ("Y" shape) on the front face!
        snout = shade(base, 1.07)
        nose_dark = shade(blend(base, (48, 36, 30, 255), 0.82), 0.75)
        fill_rect(fx0, fy0, dx, dy, snout, grain=0.03)
        if dx >= 3 and dy >= 2:
            mid = dx // 2
            # Left & right nostrils + central vertical philtrum + gentle smile corners
            put(fx0 + max(0, mid - 1), fy0 + 1 if dy >= 3 else fy0, nose_dark)
            put(fx0 + min(dx - 1, mid), fy0 + 1 if dy >= 3 else fy0, nose_dark)
            if dy >= 3:
                put(fx0 + mid - 1, fy0 + 2, shade(nose_dark, 1.15))
                put(fx0 + mid, fy0 + 2, shade(nose_dark, 1.15))
            if dx >= 4:
                put(fx0 + mid - 2, fy0 + min(dy - 1, 1), shade(nose_dark, 1.25))
                put(fx0 + min(dx - 1, mid + 1), fy0 + min(dy - 1, 1), shade(nose_dark, 1.25))

    elif pat == "llama_ear":
        # Fuzzy outer ear with soft rosy-tan inner ear hollow on front face
        inner = blend(base, (206, 152, 138, 255), 0.42)
        if dx >= 2 and dy >= 3:
            for yy in range(1, dy - 1):
                put(fx0 + dx // 2, fy0 + yy, inner)
                if dx >= 3:
                    put(fx0 + dx // 2 - 1, fy0 + yy, shade(inner, 0.92))

    elif pat in ("face_villager", "face_baby", "face_zombie"):
        is_zombie = pat == "face_zombie"
        is_baby = pat == "face_baby"
        # Soft warm sclera (never blinding stark white); zombie keeps undead sockets
        sclera = (236, 231, 221, 255) if not is_zombie else (194, 212, 174, 255)
        eye_y = fy0 + (5 if is_baby else 6)
        if dx >= 8 and dy >= 8:
            # Subtle crown forehead highlight + soft jaw shadow + ear indentations on head sides
            fill_rect(fx0 + 1, fy0 + 1, 6, 2, shade(base, 1.05), grain=0.03)
            fill_rect(fx0, fy0 + dy - 1, 8, 1, shade(base, 0.84), grain=0.02)
            # Subtle side ear detail on right & left head faces
            for side_x in (rx0, lx0):
                if dz >= 6:
                    ear_x = side_x + dz // 2
                    put(ear_x, fy0 + (5 if not is_baby else 4), shade(base, 0.84))
                    put(ear_x, fy0 + (6 if not is_baby else 5), shade(base, 0.88))

            # Zombie decayed skin mottling & sunken dark 2px-tall eye sockets
            if is_zombie:
                z_eye_y = fy0 + (4 if dy <= 8 else 5)
                rot_dark = shade(base, 0.74)
                rot_moss = blend(base, (72, 114, 62, 255), 0.45)
                for mx, my in ((1, 2), (2, 1), (6, 2), (5, 3), (0, 7), (7, 6), (2, 8)):
                    if my < dy:
                        put(fx0 + mx, fy0 + my, rot_moss if (mx + my) % 2 == 0 else rot_dark)
                fill_rect(fx0 + 1, max(fy0, z_eye_y - 1), 2, 1, rot_dark, grain=0.0)
                fill_rect(fx0 + 5, max(fy0, z_eye_y - 1), 2, 1, rot_dark, grain=0.0)
                fill_rect(fx0 + 1, min(fy0 + dy - 1, z_eye_y + 2), 2, 1, rot_dark, grain=0.0)
                fill_rect(fx0 + 5, min(fy0 + dy - 1, z_eye_y + 2), 2, 1, rot_dark, grain=0.0)
                fill_rect(fx0 + 1, z_eye_y, 2, 2, sclera, grain=0.0)
                fill_rect(fx0 + 5, z_eye_y, 2, 2, sclera, grain=0.0)
                put(fx0 + 1, z_eye_y, shade(sclera, 0.93))
                put(fx0 + 2, z_eye_y, shade(sclera, 0.93))
                put(fx0 + 5, z_eye_y, shade(sclera, 0.93))
                put(fx0 + 6, z_eye_y, shade(sclera, 0.93))
            else:
                # Natural relaxed 1px-tall villager eye sockets with soft warm upper-lid crease above
                lid_crease = shade(base, 0.87)
                fill_rect(fx0 + 1, eye_y - 1, 2, 1, lid_crease, grain=0.01)
                fill_rect(fx0 + 5, eye_y - 1, 2, 1, lid_crease, grain=0.01)
                put(fx0 + 3, eye_y - 1, shade(base, 0.93))
                put(fx0 + 4, eye_y - 1, shade(base, 0.93))

                # 2x1 sclera sockets (exact vanilla villager proportion, shaded softly at outer corners)
                fill_rect(fx0 + 1, eye_y, 2, 1, sclera, grain=0.0)
                fill_rect(fx0 + 5, eye_y, 2, 1, sclera, grain=0.0)
                put(fx0 + 1, eye_y, shade(sclera, 0.93))
                put(fx0 + 6, eye_y, shade(sclera, 0.93))

            # Warm cheek blush (extra rosy on babies) & friendly mouth crease below nose
            cheek = (
                blend(base, (226, 122, 110, 255), 0.28 if is_baby else 0.18)
                if not is_zombie
                else shade(base, 0.80)
            )
            cheek_y = min(fy0 + dy - 1, eye_y + 1)
            put(fx0 + 1, cheek_y, cheek)
            put(fx0 + 6, cheek_y, cheek)
            if is_baby:
                put(fx0 + 0, cheek_y, shade(cheek, 0.96))
                put(fx0 + 7, cheek_y, shade(cheek, 0.96))
            mouth_y = min(fy0 + dy - 1, eye_y + 2)
            put(fx0 + 3, mouth_y, shade(base, 0.72))
            put(fx0 + 4, mouth_y, shade(base, 0.72))

    elif pat == "face_llama":
        if dx >= 4 and dy >= 4:
            # Soft wool tuft highlights on forehead + bright eye sclera behind animated pupils
            sclera = (248, 245, 240, 255)
            put(fx0 + 1, fy0 + 2, sclera)
            put(fx0 + dx - 2, fy0 + 2, sclera)
            if dx >= 6:
                put(fx0 + 2, fy0 + 2, shade(sclera, 0.93))
                put(fx0 + dx - 3, fy0 + 2, shade(sclera, 0.93))
            # Forehead wool curl
            put(fx0 + dx // 2, fy0, shade(base, 1.12))
            put(fx0 + max(0, dx // 2 - 1), fy0 + 1, shade(base, 1.08))

    elif pat == "face_golem":
        if dx >= 8 and dy >= 8:
            # Forged stone/iron brow seams & deep recessed eye sockets
            fill_rect(fx0, fy0, dx, 1, shade(base, 1.14), grain=0.03)
            fill_rect(fx0, fy0 + dy - 1, dx, 1, shade(base, 0.74), grain=0.03)
            fill_rect(fx0 + 1, fy0 + 4, 6, 1, shade(base, 0.82), grain=0.02)
            socket = (42, 36, 36, 255)
            fill_rect(fx0 + 1, fy0 + 5, 2, 1, socket, grain=0.0)
            fill_rect(fx0 + 5, fy0 + 5, 2, 1, socket, grain=0.0)
            # Subtle riveted cheek lines & mouth groove
            put(fx0 + 2, fy0 + 8, shade(base, 0.78))
            put(fx0 + 3, fy0 + 8, shade(base, 0.74))
            put(fx0 + 4, fy0 + 8, shade(base, 0.74))
            put(fx0 + 5, fy0 + 8, shade(base, 0.78))
            # Organic moss / patina corner trace (uses accent if provided)
            moss = accent if cube.accent is not None else (82, 132, 64, 255)
            put(fx0 + 6, fy0 + 1, moss)
            put(fx0 + 7, fy0 + 1, shade(moss, 1.12))
            put(fx0 + 7, fy0 + 2, shade(moss, 0.88))

    elif pat in ("face_illager", "face_witch"):
        is_witch = pat == "face_witch"
        sclera = (238, 240, 236, 255)
        eye_y = fy0 + 5
        if dx >= 8 and dy >= 8:
            fill_rect(fx0 + 1, fy0 + 1, 6, 2, shade(base, 1.05), grain=0.03)
            fill_rect(fx0, fy0 + dy - 1, 8, 1, shade(base, 0.82), grain=0.02)
            # Stern shadowed brow crease above eye sockets
            fill_rect(fx0 + 1, eye_y - 1, 6, 1, shade(base, 0.80), grain=0.02)
            fill_rect(fx0 + 1, eye_y, 2, 2, sclera, grain=0.0)
            fill_rect(fx0 + 5, eye_y, 2, 2, sclera, grain=0.0)
            put(fx0 + 1, eye_y, shade(sclera, 0.90))
            put(fx0 + 2, eye_y, shade(sclera, 0.90))
            put(fx0 + 5, eye_y, shade(sclera, 0.90))
            put(fx0 + 6, eye_y, shade(sclera, 0.90))
            # Grim frown line (or mischievous smirk on Witch)
            mouth_y = min(fy0 + dy - 1, eye_y + 3)
            put(fx0 + 2, mouth_y, shade(base, 0.72 if not is_witch else 0.78))
            put(fx0 + 3, mouth_y, shade(base, 0.70))
            put(fx0 + 4, mouth_y, shade(base, 0.70))
            put(fx0 + 5, mouth_y, shade(base, 0.72 if not is_witch else 0.78))
            if is_witch:
                # Subtle violet-tinted cheek shadow
                put(fx0 + 1, min(fy0 + dy - 1, eye_y + 2), blend(base, (158, 118, 162, 255), 0.22))
                put(fx0 + 6, min(fy0 + dy - 1, eye_y + 2), blend(base, (158, 118, 162, 255), 0.22))

    elif pat == "snow":
        # Crisp packed winter snow with sunlit icy-blue underside shadows & sparkling flecks
        for face_x, face_w, face_y, face_h in (
            (tx0, dx, ty0, dz),
            (fx0, dx, fy0, dy),
            (bx0, dx, by0, dy),
            (rx0, dz, ry0, dy),
            (lx0, dz, ly0, dy),
        ):
            for yy in range(face_h):
                for xx in range(face_w):
                    h = tex_hash(face_x + xx, face_y + yy, salt + 31)
                    if h < 45:
                        put(face_x + xx, face_y + yy, (252, 254, 255, 255))
                    elif h > 210:
                        put(face_x + xx, face_y + yy, blend(base, (176, 208, 232, 255), 0.35))
            if face_x != tx0 and face_h >= 4:
                fill_rect(face_x, face_y + face_h - 1, face_w, 1, blend(base, (164, 198, 226, 255), 0.42), grain=0.02)

    elif pat == "face_snowman":
        # Crisp snow head with subtle frosty shading + cheerful coal-pebble smile beneath carrot nose
        for yy in range(dy):
            for xx in range(dx):
                h = tex_hash(fx0 + xx, fy0 + yy, salt + 41)
                if h < 42:
                    put(fx0 + xx, fy0 + yy, (252, 254, 255, 255))
                elif h > 216:
                    put(fx0 + xx, fy0 + yy, blend(base, (182, 212, 236, 255), 0.30))
        if dx >= 8 and dy >= 8:
            coal = (44, 42, 48, 255)
            # Cheerful curved coal smile
            for sx, sy in ((2, 5), (3, 6), (4, 6), (5, 5)):
                put(fx0 + sx, fy0 + sy, coal)
            # Soft rosy winter cheeks
            cheek = (242, 184, 186, 255)
            put(fx0 + 1, fy0 + 4, cheek)
            put(fx0 + 6, fy0 + 4, cheek)

    elif pat == "pumpkin":
        # Ribbed carved autumn pumpkin with vertical ridges + carved Jack-o'-Lantern face on front!
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            for yy in range(dy):
                for xx in range(face_w):
                    if xx % 2 == 0:
                        put(face_x + xx, fy0 + yy, shade(base, 0.88))
                    else:
                        put(face_x + xx, fy0 + yy, shade(base, 1.07))
            fill_rect(face_x, fy0, face_w, 1, shade(base, 0.80), grain=0.02)
            fill_rect(face_x, fy0 + dy - 1, face_w, 1, shade(base, 0.72), grain=0.02)
        # Carved dark eyes, triangle nose, and toothy Jack-o'-Lantern grin on front face
        if dx >= 8 and dy >= 8:
            carved = (48, 26, 12, 255)
            fill_rect(fx0 + 2, fy0 + 3, 2, 2, carved, grain=0.0)
            fill_rect(fx0 + dx - 4, fy0 + 3, 2, 2, carved, grain=0.0)
            put(fx0 + dx // 2, fy0 + 5, carved)
            for gx in range(2, dx - 2):
                gy = fy0 + (7 if gx % 2 == 0 else 6)
                put(fx0 + gx, gy, carved)
                if gx in (3, dx - 4):
                    put(fx0 + gx, fy0 + 7, carved)

    elif pat == "face_ravager":
        if dx >= 12 and dy >= 10:
            # Heavy scarred illager-beast brow ridge, deep orbital sockets & scarred snout hide
            fill_rect(fx0, fy0, dx, 2, shade(base, 0.80), grain=0.04)
            fill_rect(fx0, fy0 + dy - 2, dx, 2, shade(base, 0.74), grain=0.04)
            # Recessed dark eye sockets on wide 16px skull
            socket = (34, 30, 34, 255)
            eye_y = fy0 + 5
            fill_rect(fx0 + 2, eye_y, 3, 2, socket, grain=0.0)
            fill_rect(fx0 + dx - 5, eye_y, 3, 2, socket, grain=0.0)
            # War-scar crosshatch on cheek
            scar = shade(base, 1.18)
            put(fx0 + 2, eye_y + 3, scar)
            put(fx0 + 3, eye_y + 4, scar)
            put(fx0 + 4, eye_y + 3, scar)

    elif pat in ("face_vex", "face_allay"):
        is_allay = pat == "face_allay"
        if dx >= 5 and dy >= 5:
            # Soft ethereal forehead glow + crisp eye sockets on 6px spirit head
            fill_rect(fx0 + 1, fy0, max(1, dx - 2), 1, shade(base, 1.12), grain=0.02)
            fill_rect(fx0, fy0 + dy - 1, dx, 1, shade(base, 0.86), grain=0.02)
            socket = (224, 248, 255, 255) if is_allay else (48, 56, 72, 255)
            eye_y = fy0 + 2
            put(fx0 + 1, eye_y, socket)
            put(fx0 + dx - 2, eye_y, socket)
            if dy >= 6:
                put(fx0 + 1, eye_y + 1, shade(socket, 0.92))
                put(fx0 + dx - 2, eye_y + 1, shade(socket, 0.92))
            if is_allay:
                # Cute gentle aqua blush specks
                cheek = blend(base, (186, 248, 255, 255), 0.55)
                put(fx0, min(fy0 + dy - 1, eye_y + 2), cheek)
                put(fx0 + dx - 1, min(fy0 + dy - 1, eye_y + 2), cheek)
            else:
                # Mischievous spectral grimace
                put(fx0 + 2, min(fy0 + dy - 1, eye_y + 2), shade(base, 0.68))
                put(fx0 + 3, min(fy0 + dy - 1, eye_y + 2), shade(base, 0.68))

    elif pat == "wing":
        # Silky feathered spirit wing with bright leading top edge & smooth diagonal energy veins
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            for yy in range(dy):
                t_y = yy / max(1, dy - 1)
                row_base = shade(base, 1.08 - t_y * 0.20)
                for xx in range(face_w):
                    if yy == 0:
                        put(face_x + xx, fy0 + yy, shade(accent, 1.10))
                    elif xx == face_w - 1:
                        put(face_x + xx, fy0 + yy, blend(row_base, accent, 0.55))
                    elif (xx - yy) % 3 == 0:
                        put(face_x + xx, fy0 + yy, shade(row_base, 1.10))
                    else:
                        put(face_x + xx, fy0 + yy, row_base)

    elif pat == "horn":
        # Ringed ivory/bone war horn with weathered grooves and iron base collar
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            for yy in range(dy):
                ring = (yy % 2 == 0)
                t = yy / max(1, dy - 1)
                col = shade(base, 1.12 - t * 0.24)
                if ring:
                    col = shade(col, 0.88)
                fill_rect(face_x, fy0 + yy, face_w, 1, col, grain=0.03)
            if dy >= 3:
                fill_rect(face_x, fy0 + dy - 1, face_w, 1, accent, grain=0.02)

    elif pat == "copper_plate":
        # Hammered riveted copper armor plate with warm top specular, corner bolts & patina flecks (accent)
        for face_x, face_w, face_y, face_h in (
            (tx0, dx, ty0, dz),
            (fx0, dx, fy0, dy),
            (bx0, dx, by0, dy),
            (rx0, dz, ry0, dy),
            (lx0, dz, ly0, dy),
        ):
            if face_w >= 2 and face_h >= 2:
                fill_rect(face_x, face_y, face_w, 1, shade(base, 1.15), grain=0.03)
                fill_rect(face_x, face_y + face_h - 1, face_w, 1, shade(base, 0.72), grain=0.03)
                for yy in range(face_h):
                    put(face_x, face_y + yy, shade(base, 1.09))
                    put(face_x + face_w - 1, face_y + yy, shade(base, 0.78))
            if face_w >= 4 and face_h >= 4:
                # Corner copper rivets + subtle patina weathering speckles along edges
                for rx, ry in (
                    (face_x + 1, face_y + 1),
                    (face_x + face_w - 2, face_y + 1),
                    (face_x + 1, face_y + face_h - 2),
                    (face_x + face_w - 2, face_y + face_h - 2),
                ):
                    put(rx, ry, shade(base, 1.24))
                for yy in range(face_h):
                    for xx in range(face_w):
                        h = tex_hash(face_x + xx, face_y + yy, salt + 73)
                        if h < 34 and (xx <= 1 or yy <= 1 or xx >= face_w - 2 or yy >= face_h - 2):
                            put(face_x + xx, face_y + yy, accent)
                        elif h > 230:
                            put(face_x + xx, face_y + yy, shade(accent, 0.88))

    elif pat == "face_copper_golem":
        # Hammered copper golem head with riveted seams, patina corner accents & recessed visor eye sockets
        for face_x, face_w, face_y, face_h in (
            (tx0, dx, ty0, dz),
            (fx0, dx, fy0, dy),
            (bx0, dx, by0, dy),
            (rx0, dz, ry0, dy),
            (lx0, dz, ly0, dy),
        ):
            if face_w >= 3 and face_h >= 3:
                fill_rect(face_x, face_y, face_w, 1, shade(base, 1.15), grain=0.03)
                fill_rect(face_x, face_y + face_h - 1, face_w, 1, shade(base, 0.72), grain=0.03)
                for yy in range(face_h):
                    for xx in range(face_w):
                        h = tex_hash(face_x + xx, face_y + yy, salt + 91)
                        if h < 36 and (xx <= 1 or yy == 0 or xx >= face_w - 2):
                            put(face_x + xx, face_y + yy, accent)
        if dx >= 8 and dy >= 5:
            # Deep dark visor sockets at y=2
            socket = (26, 28, 30, 255)
            fill_rect(fx0 + 1, fy0 + 2, 2, 1, socket, grain=0.0)
            fill_rect(fx0 + 5, fy0 + 2, 2, 1, socket, grain=0.0)
            # Rivet bolts on cheeks
            put(fx0 + 1, fy0 + 4, shade(base, 1.22))
            put(fx0 + 6, fy0 + 4, shade(base, 1.22))
            put(fx0 + 3, fy0 + 4, shade(base, 0.72))
            put(fx0 + 4, fy0 + 4, shade(base, 0.72))

    elif pat == "cat_fur":
        # Plush feline coat with subtle tabby/brindle stripes or organic coat mottling using accent
        for face_x, face_w, face_y, face_h in (
            (tx0, dx, ty0, dz),
            (fx0, dx, fy0, dy),
            (bx0, dx, by0, dy),
            (rx0, dz, ry0, dy),
            (lx0, dz, ly0, dy),
        ):
            for yy in range(face_h):
                for xx in range(face_w):
                    h = tex_hash(face_x + xx, face_y + yy, salt + 53)
                    # Gentle tiger/tabby dorsal bands along Z on sides/top when accent differs from base
                    if face_x in (rx0, lx0, tx0) and (xx % 3 == 1) and yy < max(2, face_h - 1):
                        put(face_x + xx, face_y + yy, blend(base, accent, 0.52 if h < 190 else 0.78))
                    elif h < 44:
                        put(face_x + xx, face_y + yy, shade(base, 1.09))
                    elif h > 214:
                        put(face_x + xx, face_y + yy, shade(base, 0.88))

    elif pat == "cat_paw":
        # Sleek feline leg tapering into cute soft contrast mittens/paws (accent) at bottom 2px
        paw_h = 2 if dy >= 5 else 1
        for face_x, face_w in ((fx0, dx), (bx0, dx), (rx0, dz), (lx0, dz)):
            fill_rect(face_x, fy0 + dy - paw_h, face_w, paw_h, accent, grain=0.03)
            if face_w >= 2:
                put(face_x + face_w // 2, fy0 + dy - 1, shade(accent, 0.84))

    elif pat == "cat_ear":
        # Sculpted triangular cat ear with warm rosy/contrast inner ear hollow on front face
        inner = accent
        if dx >= 2 and dy >= 2:
            put(fx0 + dx // 2, fy0 + dy - 1, inner)
            if dy >= 3:
                put(fx0 + dx // 2, fy0 + dy - 2, shade(inner, 1.08))

    elif pat == "cat_muzzle":
        # Soft cat muzzle with cute pink/dark triangular nose pad & gentle whisker mouth line
        fill_rect(fx0, fy0, dx, dy, base, grain=0.02)
        if dx >= 3 and dy >= 2:
            mid = dx // 2
            put(fx0 + mid, fy0, accent)
            put(fx0 + max(0, mid - 1), fy0 + 1, shade(base, 0.76))
            put(fx0 + min(dx - 1, mid + 1), fy0 + 1, shade(base, 0.76))

    elif pat == "face_cat":
        # Expressive feline face with forehead tabby "M" mark, warm cheek fur & almond eye sockets
        for yy in range(dy):
            for xx in range(dx):
                h = tex_hash(fx0 + xx, fy0 + yy, salt + 61)
                if h < 42:
                    put(fx0 + xx, fy0 + yy, shade(base, 1.08))
                elif h > 218:
                    put(fx0 + xx, fy0 + yy, shade(base, 0.89))
        if dx >= 5 and dy >= 4:
            # Subtle forehead tabby/fur markings
            put(fx0 + dx // 2, fy0, blend(base, accent, 0.65))
            put(fx0 + 1, fy0, blend(base, accent, 0.45))
            put(fx0 + dx - 2, fy0, blend(base, accent, 0.45))
            # Soft sclera/eye socket corners behind animated feline pupils
            sclera = (242, 240, 232, 255)
            eye_y = fy0 + min(dy - 2, 2)
            put(fx0 + 1, eye_y, sclera)
            put(fx0 + dx - 2, eye_y, sclera)
            if dx >= 6:
                put(fx0 + 2, eye_y, shade(sclera, 0.94))
                put(fx0 + dx - 3, eye_y, shade(sclera, 0.94))

    elif pat == "carpet_weave":
        # Bright neutral hand-loomed wool carpet designed for crisp dynamic DyeColor tinting!
        for face_x, face_w, face_y, face_h in (
            (tx0, dx, ty0, dz),
            (fx0, dx, fy0, dy),
            (bx0, dx, by0, dy),
            (rx0, dz, ry0, dy),
            (lx0, dz, ly0, dy),
        ):
            for yy in range(face_h):
                for xx in range(face_w):
                    if (xx + yy) % 2 == 0:
                        put(face_x + xx, face_y + yy, shade(base, 1.04))
                    elif (xx * 2 + yy) % 5 == 0:
                        put(face_x + xx, face_y + yy, shade(base, 0.92))
            if face_x == tx0 and face_w >= 6 and face_h >= 6:
                # Woven geometric center medallion on saddle top
                cx, cy = face_w // 2, face_h // 2
                for oy in (-2, -1, 0, 1, 2):
                    for ox in (-2, -1, 0, 1, 2):
                        if abs(ox) + abs(oy) == 2:
                            put(face_x + cx + ox, face_y + cy + oy, accent)
                        elif ox == 0 and oy == 0:
                            put(face_x + cx, face_y + cy, shade(base, 1.12))
            elif face_x != tx0 and face_h >= 3:
                # Embroidered woven border + dangling carpet fringe along bottom 2px
                fill_rect(face_x, face_y + face_h - 2, face_w, 2, shade(accent, 0.96), grain=0.02)
                for xx in range(face_w):
                    if xx % 2 == 0:
                        put(face_x + xx, face_y + face_h - 2, shade(base, 1.10))
                    else:
                        put(face_x + xx, face_y + face_h - 1, shade(accent, 0.76))

    elif pat == "wood_chest":
        # Oak caravan storage chest with plank seams, dark iron corner strapping & brass clasp
        iron = (78, 82, 90, 255)
        brass = accent
        for face_x, face_w, face_y, face_h in (
            (tx0, dx, ty0, dz),
            (fx0, dx, fy0, dy),
            (bx0, dx, by0, dy),
            (rx0, dz, ry0, dy),
            (lx0, dz, ly0, dy),
        ):
            for yy in range(face_h):
                plank_shade = 0.84 if (yy % 2 == 1) else 1.04
                for xx in range(face_w):
                    put(face_x + xx, face_y + yy, shade(base, plank_shade))
            if face_w >= 3 and face_h >= 3:
                # Iron rim strapping along top, bottom & corners
                fill_rect(face_x, face_y, face_w, 1, iron, grain=0.02)
                fill_rect(face_x, face_y + face_h - 1, face_w, 1, shade(iron, 0.80), grain=0.02)
                for yy in range(face_h):
                    put(face_x, face_y + yy, iron)
                    put(face_x + face_w - 1, face_y + yy, shade(iron, 0.82))
            if face_x in (rx0, lx0, fx0) and face_w >= 4 and face_h >= 5:
                # Lid seam + gleaming brass latch clasp
                ly = face_y + 2
                fill_rect(face_x + 1, ly, face_w - 2, 1, shade(base, 0.65), grain=0.0)
                put(face_x + face_w // 2, ly, brass)
                put(face_x + face_w // 2, ly + 1, shade(brass, 0.86))


def render_texture(
    tex_w: int,
    tex_h: int,
    cubes: list[CubeSpec],
    palette_overrides: dict[str, RGBA] | None = None,
    accent_overrides: dict[str, RGBA] | None = None,
    emissive_only: bool = False,
) -> Image.Image:
    img = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    pal = palette_overrides or {}
    acc = accent_overrides or {}
    for c in cubes:
        paint_cube_uv(
            img,
            c,
            override_color=pal.get(c.name),
            override_accent=acc.get(c.name),
            emissive_only=emissive_only,
        )
    return img


def save_bbmodel(rel_path: str, data: dict[str, Any]) -> Path:
    dst = ART_MODELS / rel_path
    dst.parent.mkdir(parents=True, exist_ok=True)
    with dst.open("w", encoding="utf-8") as fh:
        json.dump(data, fh, indent=2)
        fh.write("\n")
    return dst


def save_png(rel_path: str, img: Image.Image) -> Path:
    dst = RES_TEX / rel_path
    dst.parent.mkdir(parents=True, exist_ok=True)
    img.save(dst, format="PNG")
    return dst


# ---------------------------------------------------------------------------
# 1. ADULT & BABY VILLAGERS (and reusable biome/profession attachment helpers)
# ---------------------------------------------------------------------------

def make_villager_adult_bones(
    skin: RGBA = (204, 152, 118, 255),
    robe: RGBA = (138, 92, 58, 255),
    trim: RGBA = (188, 144, 92, 255),
    eye_color: RGBA = (42, 134, 78, 255),
    brow_color: RGBA = (92, 60, 40, 255),
    zombie: bool = False,
) -> list[BoneSpec]:
    face_pat = "face_zombie" if zombie else "face_villager"
    if zombie:
        eye_bones: list[BoneSpec] = [
            BoneSpec(
                "right_eyelid",
                origin=(2.0, 29.0, -4.08),
                cubes=[CubeSpec("eyelid_r", (1.0, 27.0, -4.22), (3.0, 29.0, -4.02), (0, 0), shade(skin, 0.90), pattern="eyelid")],
            ),
            BoneSpec(
                "left_eyelid",
                origin=(-2.0, 29.0, -4.08),
                cubes=[CubeSpec("eyelid_l", (-3.0, 27.0, -4.22), (-1.0, 29.0, -4.02), (0, 0), shade(skin, 0.90), pattern="eyelid")],
            ),
            BoneSpec(
                "right_pupil",
                origin=(2.0, 28.0, -4.05),
                cubes=[CubeSpec("pupil_r", (1.5, 27.3, -4.16), (2.5, 28.7, -4.01), (0, 0), eye_color, pattern="pupil")],
            ),
            BoneSpec(
                "left_pupil",
                origin=(-2.0, 28.0, -4.05),
                cubes=[CubeSpec("pupil_l", (-2.5, 27.3, -4.16), (-1.5, 28.7, -4.01), (0, 0), eye_color, pattern="pupil")],
            ),
            BoneSpec(
                "right_eyebrow",
                origin=(2.0, 29.5, -4.15),
                cubes=[CubeSpec("brow_r", (0.8, 29.1, -4.45), (3.4, 30.1, -4.0), (0, 0), brow_color, pattern="brow")],
            ),
            BoneSpec(
                "left_eyebrow",
                origin=(-2.0, 29.5, -4.15),
                cubes=[CubeSpec("brow_l", (-3.4, 29.1, -4.45), (-0.8, 30.1, -4.0), (0, 0), brow_color, pattern="brow")],
            ),
        ]
    else:
        # Relaxed, grounded 1px-tall villager eyes with full-height irises and expressive eyebrows
        eye_bones = [
            BoneSpec(
                "right_eyelid",
                origin=(2.0, 28.12, -4.08),
                cubes=[CubeSpec("eyelid_r", (1.0, 26.92, -4.22), (3.0, 28.12, -4.02), (0, 0), shade(skin, 0.90), pattern="eyelid")],
            ),
            BoneSpec(
                "left_eyelid",
                origin=(-2.0, 28.12, -4.08),
                cubes=[CubeSpec("eyelid_l", (-3.0, 26.92, -4.22), (-1.0, 28.12, -4.02), (0, 0), shade(skin, 0.90), pattern="eyelid")],
            ),
            BoneSpec(
                "right_pupil",
                origin=(2.0, 27.50, -4.05),
                cubes=[CubeSpec("pupil_r", (1.42, 26.96, -4.16), (2.58, 28.04, -4.01), (0, 0), eye_color, pattern="pupil")],
            ),
            BoneSpec(
                "left_pupil",
                origin=(-2.0, 27.50, -4.05),
                cubes=[CubeSpec("pupil_l", (-2.58, 26.96, -4.16), (-1.42, 28.04, -4.01), (0, 0), eye_color, pattern="pupil")],
            ),
            BoneSpec(
                "right_eyebrow",
                origin=(2.0, 28.75, -4.15),
                cubes=[CubeSpec("brow_r", (0.65, 28.20, -4.46), (3.40, 29.35, -4.0), (0, 0), brow_color, pattern="brow")],
            ),
            BoneSpec(
                "left_eyebrow",
                origin=(-2.0, 28.75, -4.15),
                cubes=[CubeSpec("brow_l", (-3.40, 28.20, -4.46), (-0.65, 29.35, -4.0), (0, 0), brow_color, pattern="brow")],
            ),
        ]

    head_children: list[BoneSpec] = [
        BoneSpec(
            "nose",
            origin=(0.0, 26.0, -4.0),
            cubes=[CubeSpec("nose", (-1.0, 23.0, -6.0), (1.0, 27.0, -4.0), (0, 0), shade(skin, 0.94), pattern="nose")],
        ),
        *eye_bones,
    ]

    if zombie:
        head_children.append(
            BoneSpec(
                "emissive_eyes",
                origin=(0.0, 28.0, -4.10),
                emissive=True,
                cubes=[
                    CubeSpec("emissive_eye_r", (1.3, 27.4, -4.20), (2.7, 28.6, -4.05), (0, 0), (0, 0, 0, 0), emissive_color=(158, 255, 108, 255)),
                    CubeSpec("emissive_eye_l", (-2.7, 27.4, -4.20), (-1.3, 28.6, -4.05), (0, 0), (0, 0, 0, 0), emissive_color=(158, 255, 108, 255)),
                ],
            )
        )

    head = BoneSpec(
        "head",
        origin=(0.0, 24.0, 0.0),
        cubes=[CubeSpec("head", (-4.0, 24.0, -4.0), (4.0, 34.0, 4.0), (0, 0), skin, pattern=face_pat)],
        children=head_children,
    )

    body = BoneSpec(
        "body",
        origin=(0.0, 12.0, 0.0),
        cubes=[
            CubeSpec("torso", (-4.0, 12.0, -3.0), (4.0, 24.0, 3.0), (0, 0), robe, accent=trim, pattern="robe"),
            CubeSpec("robe_hem", (-4.0, 6.0, -3.0), (4.0, 12.0, 3.0), (0, 0), shade(robe, 0.92), accent=trim, inflate=0.25, pattern="robe"),
        ],
    )

    upper_children: list[BoneSpec] = [body, head]
    if zombie:
        upper_children.extend([
            BoneSpec(
                "right_arm",
                origin=(5.0, 22.0, 0.0),
                cubes=[CubeSpec("arm_r", (4.0, 12.0, -2.0), (8.0, 24.0, 2.0), (0, 0), robe, accent=skin, pattern="sleeve")],
            ),
            BoneSpec(
                "left_arm",
                origin=(-5.0, 22.0, 0.0),
                cubes=[CubeSpec("arm_l", (-8.0, 12.0, -2.0), (-4.0, 24.0, 2.0), (0, 0), robe, accent=skin, pattern="sleeve")],
            ),
        ])
    else:
        upper_children.append(
            BoneSpec(
                "arms",
                origin=(0.0, 21.0, -1.0),
                rotation=(43.0, 0.0, 0.0),
                cubes=[
                    CubeSpec("sleeve_r", (4.0, 14.0, -3.0), (8.0, 22.0, 1.0), (0, 0), robe, accent=trim, pattern="sleeve"),
                    CubeSpec("sleeve_l", (-8.0, 14.0, -3.0), (-4.0, 22.0, 1.0), (0, 0), robe, accent=trim, pattern="sleeve"),
                    CubeSpec("forearms", (-4.0, 14.0, -3.0), (4.0, 18.0, 1.0), (0, 0), shade(robe, 0.90), accent=trim, pattern="sleeve"),
                ],
            )
        )

    upper_body = BoneSpec("upper_body", origin=(0.0, 12.0, 0.0), children=upper_children)
    right_leg = BoneSpec(
        "right_leg",
        origin=(2.0, 12.0, 0.0),
        cubes=[CubeSpec("leg_r", (0.0, 0.0, -2.0), (4.0, 12.0, 2.0), (0, 0), shade(robe, 0.78), pattern="boot")],
    )
    left_leg = BoneSpec(
        "left_leg",
        origin=(-2.0, 12.0, 0.0),
        cubes=[CubeSpec("leg_l", (-4.0, 0.0, -2.0), (0.0, 12.0, 2.0), (0, 0), shade(robe, 0.78), pattern="boot")],
    )

    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[upper_body, right_leg, left_leg])]


def make_villager_baby_bones(
    skin: RGBA = (210, 160, 126, 255),
    robe: RGBA = (146, 102, 70, 255),
    trim: RGBA = (196, 154, 102, 255),
    eye_color: RGBA = (46, 140, 84, 255),
    brow_color: RGBA = (94, 62, 42, 255),
    zombie: bool = False,
) -> list[BoneSpec]:
    # True 1:1 baby scale (16px tall, feet cleanly at y=0)
    face_pat = "face_zombie" if zombie else "face_baby"
    if zombie:
        baby_eye_bones: list[BoneSpec] = [
            BoneSpec(
                "right_eyelid",
                origin=(2.0, 12.0, -3.56),
                cubes=[CubeSpec("eyelid_r", (1.0, 10.2, -3.72), (3.0, 12.0, -3.52), (0, 0), shade(skin, 0.90), pattern="eyelid")],
            ),
            BoneSpec(
                "left_eyelid",
                origin=(-2.0, 12.0, -3.56),
                cubes=[CubeSpec("eyelid_l", (-3.0, 10.2, -3.72), (-1.0, 12.0, -3.52), (0, 0), shade(skin, 0.90), pattern="eyelid")],
            ),
            BoneSpec(
                "right_pupil",
                origin=(2.0, 11.1, -3.54),
                cubes=[CubeSpec("pupil_r", (1.5, 10.5, -3.66), (2.5, 11.7, -3.51), (0, 0), eye_color, pattern="pupil")],
            ),
            BoneSpec(
                "left_pupil",
                origin=(-2.0, 11.1, -3.54),
                cubes=[CubeSpec("pupil_l", (-2.5, 10.5, -3.66), (-1.5, 11.7, -3.51), (0, 0), eye_color, pattern="pupil")],
            ),
            BoneSpec(
                "right_eyebrow",
                origin=(2.0, 12.4, -3.62),
                cubes=[CubeSpec("brow_r", (1.0, 12.1, -3.88), (3.1, 12.9, -3.52), (0, 0), brow_color, pattern="brow")],
            ),
            BoneSpec(
                "left_eyebrow",
                origin=(-2.0, 12.4, -3.62),
                cubes=[CubeSpec("brow_l", (-3.1, 12.1, -3.88), (-1.0, 12.9, -3.52), (0, 0), brow_color, pattern="brow")],
            ),
        ]
        nose_cube = CubeSpec("nose", (-1.0, 8.2, -5.0), (1.0, 10.6, -3.5), (0, 0), shade(skin, 0.94), pattern="nose")
    else:
        # Cozy, adorable 1px-tall baby eyes with full-height irises and snug warm brows
        baby_eye_bones = [
            BoneSpec(
                "right_eyelid",
                origin=(2.0, 11.10, -3.56),
                cubes=[CubeSpec("eyelid_r", (1.0, 9.94, -3.72), (3.0, 11.10, -3.52), (0, 0), shade(skin, 0.90), pattern="eyelid")],
            ),
            BoneSpec(
                "left_eyelid",
                origin=(-2.0, 11.10, -3.56),
                cubes=[CubeSpec("eyelid_l", (-3.0, 9.94, -3.72), (-1.0, 11.10, -3.52), (0, 0), shade(skin, 0.90), pattern="eyelid")],
            ),
            BoneSpec(
                "right_pupil",
                origin=(2.0, 10.50, -3.54),
                cubes=[CubeSpec("pupil_r", (1.40, 9.96, -3.66), (2.60, 11.04, -3.51), (0, 0), eye_color, pattern="pupil")],
            ),
            BoneSpec(
                "left_pupil",
                origin=(-2.0, 10.50, -3.54),
                cubes=[CubeSpec("pupil_l", (-2.60, 9.96, -3.66), (-1.40, 11.04, -3.51), (0, 0), eye_color, pattern="pupil")],
            ),
            BoneSpec(
                "right_eyebrow",
                origin=(2.0, 11.62, -3.62),
                cubes=[CubeSpec("brow_r", (0.85, 11.20, -3.88), (3.20, 12.08, -3.52), (0, 0), brow_color, pattern="brow")],
            ),
            BoneSpec(
                "left_eyebrow",
                origin=(-2.0, 11.62, -3.62),
                cubes=[CubeSpec("brow_l", (-3.20, 11.20, -3.88), (-0.85, 12.08, -3.52), (0, 0), brow_color, pattern="brow")],
            ),
        ]
        nose_cube = CubeSpec("nose", (-1.0, 8.1, -4.9), (1.0, 10.2, -3.5), (0, 0), shade(skin, 0.94), pattern="nose")

    head_children: list[BoneSpec] = [
        BoneSpec(
            "nose",
            origin=(0.0, 9.8, -3.5),
            cubes=[nose_cube],
        ),
        *baby_eye_bones,
    ]
    if zombie:
        head_children.append(
            BoneSpec(
                "emissive_eyes",
                origin=(0.0, 11.1, -3.58),
                emissive=True,
                cubes=[
                    CubeSpec("emissive_eye_r", (1.3, 10.6, -3.69), (2.7, 11.6, -3.54), (0, 0), (0, 0, 0, 0), emissive_color=(158, 255, 108, 255)),
                    CubeSpec("emissive_eye_l", (-2.7, 10.6, -3.69), (-1.3, 11.6, -3.54), (0, 0), (0, 0, 0, 0), emissive_color=(158, 255, 108, 255)),
                ],
            )
        )

    head = BoneSpec(
        "head",
        origin=(0.0, 8.0, 0.0),
        cubes=[CubeSpec("head", (-4.0, 8.0, -3.5), (4.0, 16.0, 3.5), (0, 0), skin, pattern=face_pat)],
        children=head_children,
    )
    body = BoneSpec(
        "body",
        origin=(0.0, 3.0, 0.0),
        cubes=[CubeSpec("torso", (-2.5, 3.0, -2.0), (2.5, 8.2, 2.0), (0, 0), robe, accent=trim, pattern="robe")],
    )

    upper_children: list[BoneSpec] = [body, head]
    if zombie:
        upper_children.extend([
            BoneSpec("right_arm", origin=(3.0, 7.5, 0.0), cubes=[CubeSpec("arm_r", (2.5, 3.5, -1.0), (4.5, 8.0, 1.0), (0, 0), robe, accent=skin, pattern="sleeve")]),
            BoneSpec("left_arm", origin=(-3.0, 7.5, 0.0), cubes=[CubeSpec("arm_l", (-4.5, 3.5, -1.0), (-2.5, 8.0, 1.0), (0, 0), robe, accent=skin, pattern="sleeve")]),
        ])
    else:
        upper_children.append(
            BoneSpec(
                "arms",
                origin=(0.0, 6.8, -0.6),
                rotation=(45.0, 0.0, 0.0),
                cubes=[
                    CubeSpec("sleeve_r", (2.4, 4.0, -1.6), (4.2, 7.2, 0.4), (0, 0), robe, accent=trim, pattern="sleeve"),
                    CubeSpec("sleeve_l", (-4.2, 4.0, -1.6), (-2.4, 7.2, 0.4), (0, 0), robe, accent=trim, pattern="sleeve"),
                    CubeSpec("forearms", (-2.4, 4.0, -1.6), (2.4, 5.8, 0.4), (0, 0), shade(robe, 0.90), accent=trim, pattern="sleeve"),
                ],
            )
        )

    upper_body = BoneSpec("upper_body", origin=(0.0, 3.0, 0.0), children=upper_children)
    right_leg = BoneSpec("right_leg", origin=(1.2, 3.0, 0.0), cubes=[CubeSpec("leg_r", (0.2, 0.0, -1.0), (2.2, 3.2, 1.0), (0, 0), shade(robe, 0.78), pattern="boot")])
    left_leg = BoneSpec("left_leg", origin=(-1.2, 3.0, 0.0), cubes=[CubeSpec("leg_l", (-2.2, 0.0, -1.0), (-0.2, 3.2, 1.0), (0, 0), shade(robe, 0.78), pattern="boot")])
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[upper_body, right_leg, left_leg])]


def wrap_humanoid_gear(
    head_cubes: list[CubeSpec] | None = None,
    head_children: list[BoneSpec] | None = None,
    body_cubes: list[CubeSpec] | None = None,
    body_children: list[BoneSpec] | None = None,
    baby: bool = False,
) -> list[BoneSpec]:
    waist_y = 3.0 if baby else 12.0
    neck_y = 8.0 if baby else 24.0
    upper_children: list[BoneSpec] = []
    if body_cubes or body_children:
        upper_children.append(
            BoneSpec("body", origin=(0.0, waist_y, 0.0), cubes=body_cubes or [], children=body_children or [])
        )
    if head_cubes or head_children:
        upper_children.append(
            BoneSpec("head", origin=(0.0, neck_y, 0.0), cubes=head_cubes or [], children=head_children or [])
        )
    return [
        BoneSpec(
            "root",
            origin=(0.0, 0.0, 0.0),
            children=[BoneSpec("upper_body", origin=(0.0, waist_y, 0.0), children=upper_children)],
        )
    ]


# ---------------------------------------------------------------------------
# 2. ALL 13 CLEAN-ROOM 3D PROFESSION GEAR SETS + NITWIT GREEN COAT
# ---------------------------------------------------------------------------

def build_profession_models() -> dict[str, tuple[list[BoneSpec], bool, int]]:
    """Returns mapping of profession_id -> (bones, has_emissive, tex_width)."""
    profs: dict[str, tuple[list[BoneSpec], bool, int]] = {}

    # 1. Armorer: forged riveted visor helmet + layered shoulder pauldrons + forge leather belt & anvil clasp
    profs["armorer"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("visor_band", (-4.4, 30.2, -4.4), (4.4, 32.6, 4.4), (0, 0), (108, 116, 128, 255), pattern="metal"),
                CubeSpec("visor_plate", (-4.6, 29.2, -5.25), (4.6, 33.4, -3.8), (0, 0), (144, 152, 164, 255), rotation=(-18.0, 0.0, 0.0), origin=(0.0, 31.5, -4.0), pattern="metal"),
                CubeSpec("visor_crest", (-1.0, 32.6, -4.5), (1.0, 34.4, 4.5), (0, 0), (126, 134, 146, 255), pattern="metal"),
            ],
            body_cubes=[
                CubeSpec("pauldron_r", (3.6, 20.8, -3.6), (7.4, 24.8, 3.6), (0, 0), (122, 130, 142, 255), pattern="metal"),
                CubeSpec("pauldron_l", (-7.4, 20.8, -3.6), (-3.6, 24.8, 3.6), (0, 0), (122, 130, 142, 255), pattern="metal"),
                CubeSpec("forge_belt", (-4.45, 11.8, -3.45), (4.45, 14.0, 3.45), (0, 0), (88, 60, 42, 255), accent=(224, 186, 86, 255), pattern="leather"),
            ],
        ),
        False,
        128,
    )

    # 2. Butcher: crimson chef headband with back knot + crisp white apron + hip cleaver sheath & blade grip
    profs["butcher"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("headband", (-4.35, 30.2, -4.35), (4.35, 32.2, 4.35), (0, 0), (192, 52, 48, 255), accent=(242, 234, 224, 255), pattern="woven"),
                CubeSpec("knot", (-1.1, 29.5, 4.0), (1.1, 32.1, 5.2), (0, 0), (174, 44, 42, 255), pattern="stripe"),
                CubeSpec("ribbon_tail", (-0.8, 26.8, 4.1), (0.8, 29.8, 4.8), (0, 0), (186, 48, 44, 255), rotation=(12.0, 0.0, 0.0), origin=(0.0, 29.8, 4.4)),
            ],
            body_children=[
                BoneSpec("apron", origin=(0.0, 22.0, -3.2), cubes=[CubeSpec("apron_cloth", (-3.8, 8.2, -3.7), (3.8, 22.2, -3.0), (0, 0), (242, 238, 232, 255), accent=(184, 52, 48, 255), pattern="stripe")]),
                BoneSpec(
                    "pouch",
                    origin=(4.2, 13.0, 0.0),
                    cubes=[
                        CubeSpec("cleaver_sheath", (4.0, 8.8, -1.4), (5.2, 13.6, 1.4), (0, 0), (104, 70, 46, 255), accent=(194, 200, 208, 255), pattern="leather"),
                        CubeSpec("cleaver_handle", (4.2, 13.4, -0.6), (5.0, 15.6, 0.6), (0, 0), (144, 96, 56, 255), accent=(196, 202, 210, 255), pattern="wood"),
                    ],
                ),
            ],
        ),
        False,
        64,
    )

    # 3. Cartographer: open brass monocle ring + leather strap + diagonal map tube with parchment scroll + leather satchel
    profs["cartographer"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("monocle_strap", (-4.3, 28.4, -4.3), (4.3, 29.4, 4.3), (0, 0), (112, 78, 46, 255), pattern="leather"),
                CubeSpec("monocle_top", (0.7, 28.35, -4.9), (3.4, 28.85, -4.1), (0, 0), (228, 188, 76, 255), pattern="metal"),
                CubeSpec("monocle_bot", (0.7, 26.25, -4.9), (3.4, 26.75, -4.1), (0, 0), (228, 188, 76, 255), pattern="metal"),
                CubeSpec("monocle_out", (2.9, 26.55, -4.9), (3.4, 28.55, -4.1), (0, 0), (228, 188, 76, 255), pattern="metal"),
                CubeSpec("monocle_in", (0.7, 26.55, -4.9), (1.2, 28.55, -4.1), (0, 0), (228, 188, 76, 255), pattern="metal"),
            ],
            body_cubes=[
                CubeSpec("map_tube", (-2.2, 13.0, 3.0), (2.2, 22.8, 5.4), (0, 0), (154, 110, 64, 255), accent=(224, 186, 82, 255), rotation=(0.0, 0.0, 24.0), origin=(0.0, 18.0, 4.2), pattern="leather"),
                CubeSpec("parchment_roll", (-1.5, 22.4, 3.4), (1.5, 25.0, 5.0), (0, 0), (238, 224, 186, 255), accent=(182, 148, 96, 255), rotation=(0.0, 0.0, 24.0), origin=(0.0, 18.0, 4.2), pattern="stripe"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(-4.2, 13.5, 0.0), cubes=[CubeSpec("satchel", (-5.7, 9.4, -2.0), (-3.8, 14.0, 2.0), (0, 0), (134, 90, 52, 255), accent=(226, 188, 84, 255), pattern="leather")]),
            ],
        ),
        False,
        128,
    )

    # 4. Cleric: sculpted royal violet high collar + gold-embroidered stole + glowing amethyst throat clasp & hem rune
    profs["cleric"] = (
        wrap_humanoid_gear(
            body_cubes=[
                CubeSpec("collar_back", (-4.8, 22.6, 2.2), (4.8, 27.6, 4.0), (0, 0), (122, 48, 154, 255), accent=(238, 202, 82, 255), pattern="woven"),
                CubeSpec("collar_r", (3.8, 22.6, -2.2), (4.9, 26.0, 3.0), (0, 0), (122, 48, 154, 255), accent=(238, 202, 82, 255), pattern="woven"),
                CubeSpec("collar_l", (-4.9, 22.6, -2.2), (-3.8, 26.0, 3.0), (0, 0), (122, 48, 154, 255), accent=(238, 202, 82, 255), pattern="woven"),
                CubeSpec("stole", (-2.6, 9.2, -3.5), (2.6, 23.6, -3.0), (0, 0), (138, 56, 172, 255), accent=(242, 206, 86, 255), pattern="woven"),
            ],
            body_children=[
                BoneSpec(
                    "emissive_rune",
                    origin=(0.0, 22.2, -3.7),
                    emissive=True,
                    cubes=[
                        CubeSpec("rune_clasp", (-1.1, 21.1, -4.1), (1.1, 23.1, -3.4), (0, 0), (0, 0, 0, 0), emissive_color=(234, 134, 255, 255)),
                        CubeSpec("rune_hem", (-1.0, 10.4, -3.9), (1.0, 12.0, -3.3), (0, 0), (0, 0, 0, 0), emissive_color=(220, 114, 255, 255)),
                    ],
                ),
            ],
        ),
        True,
        64,
    )

    # 5. Farmer: woven wide-brimmed straw sunhat + crimson band + tucked wheat sprig + stitched seed pouch
    profs["farmer"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("straw_brim", (-7.0, 31.2, -7.0), (7.0, 32.4, 7.0), (0, 0), (224, 194, 110, 255), accent=(182, 148, 72, 255), pattern="straw"),
                CubeSpec("straw_crown", (-4.5, 32.4, -4.5), (4.5, 35.6, 4.5), (0, 0), (232, 202, 118, 255), accent=(184, 54, 48, 255), pattern="straw"),
                CubeSpec("wheat_sprig", (4.3, 32.4, -1.2), (5.3, 36.2, -0.2), (0, 0), (236, 206, 94, 255), accent=(148, 176, 74, 255), rotation=(-18.0, 0.0, -24.0), origin=(4.6, 32.4, -0.7), pattern="straw"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(4.2, 13.0, 0.0), cubes=[CubeSpec("seed_pouch", (3.8, 9.4, -1.8), (5.8, 13.6, 1.8), (0, 0), (156, 114, 68, 255), accent=(212, 178, 98, 255), pattern="leather")]),
            ],
        ),
        False,
        128,
    )

    # 6. Fisherman: angled oilcloth bucket hat with red/white lure + woven back wicker creel & rope strap
    profs["fisherman"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("bucket_brim", (-5.6, 31.0, -5.6), (5.6, 32.2, 5.6), (0, 0), (96, 122, 134, 255), accent=(66, 88, 98, 255), pattern="woven"),
                CubeSpec("bucket_top", (-4.4, 32.2, -4.4), (4.4, 35.0, 4.4), (0, 0), (88, 112, 124, 255), accent=(174, 148, 102, 255), pattern="stripe"),
                CubeSpec("bobber", (4.5, 31.8, -2.5), (5.7, 33.4, -1.3), (0, 0), (224, 60, 52, 255), accent=(246, 244, 238, 255), pattern="stripe"),
            ],
            body_cubes=[
                CubeSpec("creel", (-3.2, 12.4, 3.0), (3.2, 20.6, 6.4), (0, 0), (178, 138, 84, 255), accent=(126, 88, 48, 255), pattern="wood"),
                CubeSpec("creel_lid", (-3.4, 20.4, 2.8), (3.4, 21.8, 6.6), (0, 0), (154, 114, 64, 255), accent=(206, 176, 98, 255), pattern="leather"),
            ],
        ),
        False,
        128,
    )

    # 7. Fletcher: forest ranger cap with crimson-tipped feather + stitched back quiver & 3 distinct arrows
    profs["fletcher"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("cap", (-4.5, 31.2, -4.6), (4.5, 34.8, 4.6), (0, 0), (98, 128, 72, 255), accent=(152, 108, 58, 255), pattern="woven"),
                CubeSpec("feather", (4.3, 33.0, -0.8), (5.5, 38.0, 1.0), (0, 0), (242, 232, 208, 255), accent=(204, 64, 54, 255), rotation=(-14.0, 0.0, -18.0), origin=(4.6, 33.0, 0.0), pattern="stripe"),
            ],
            body_cubes=[
                CubeSpec("quiver", (-2.0, 12.5, 3.0), (2.0, 22.4, 6.0), (0, 0), (132, 86, 50, 255), accent=(206, 164, 90, 255), rotation=(0.0, 0.0, -22.0), origin=(0.0, 17.5, 4.5), pattern="leather"),
                CubeSpec("arrow_1", (-1.3, 22.2, 3.6), (-0.4, 25.4, 4.5), (0, 0), (240, 236, 228, 255), accent=(196, 62, 54, 255), rotation=(0.0, 0.0, -22.0), origin=(0.0, 17.5, 4.5), pattern="stripe"),
                CubeSpec("arrow_2", (0.2, 22.2, 3.8), (1.1, 25.8, 4.7), (0, 0), (240, 236, 228, 255), accent=(72, 146, 78, 255), rotation=(0.0, 0.0, -22.0), origin=(0.0, 17.5, 4.5), pattern="stripe"),
                CubeSpec("arrow_3", (-0.5, 22.2, 4.7), (0.4, 25.0, 5.6), (0, 0), (240, 236, 228, 255), accent=(224, 182, 74, 255), rotation=(0.0, 0.0, -22.0), origin=(0.0, 17.5, 4.5), pattern="stripe"),
            ],
        ),
        False,
        128,
    )

    # 8. Leatherworker: heavy hand-stitched tanned apron + twine-tied rolled hide pack + brass tool pouch
    profs["leatherworker"] = (
        wrap_humanoid_gear(
            body_cubes=[
                CubeSpec("hide_roll", (-4.2, 12.5, 3.0), (4.2, 16.5, 6.2), (0, 0), (156, 102, 56, 255), accent=(214, 182, 114, 255), pattern="leather"),
            ],
            body_children=[
                BoneSpec("apron", origin=(0.0, 22.0, -3.2), cubes=[CubeSpec("leather_apron", (-4.0, 8.0, -3.8), (4.0, 22.2, -3.0), (0, 0), (144, 84, 46, 255), accent=(214, 178, 86, 255), pattern="leather")]),
                BoneSpec("pouch", origin=(4.2, 13.0, 0.0), cubes=[CubeSpec("tool_pouch", (3.8, 9.8, -1.6), (5.5, 13.8, 1.6), (0, 0), (112, 66, 36, 255), accent=(218, 182, 86, 255), pattern="leather")]),
            ],
        ),
        False,
        64,
    )

    # 9. Librarian: gold-embossed book hat with bookmark ribbon + open wire spectacles + ink & quill pouch
    profs["librarian"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("book_cover", (-4.6, 33.4, -4.8), (4.6, 35.8, 4.8), (0, 0), (162, 42, 46, 255), accent=(232, 196, 82, 255), pattern="book"),
                CubeSpec("book_pages", (-4.2, 32.8, -4.3), (4.2, 34.4, 4.3), (0, 0), (242, 232, 206, 255), accent=(206, 192, 164, 255), pattern="wood"),
                CubeSpec("bookmark", (3.6, 31.2, -2.6), (4.7, 33.8, -1.6), (0, 0), (228, 188, 72, 255), pattern="stripe"),
                # Open wire spectacle frames centered neatly around relaxed eyes
                CubeSpec("spec_bridge", (-0.8, 27.4, -4.75), (0.8, 27.9, -4.2), (0, 0), (218, 182, 86, 255), pattern="metal"),
                CubeSpec("spec_top_r", (0.7, 28.25, -4.75), (3.4, 28.70, -4.2), (0, 0), (218, 182, 86, 255), pattern="metal"),
                CubeSpec("spec_bot_r", (0.7, 26.35, -4.75), (3.4, 26.80, -4.2), (0, 0), (218, 182, 86, 255), pattern="metal"),
                CubeSpec("spec_out_r", (3.0, 26.55, -4.75), (3.45, 28.50, -4.2), (0, 0), (218, 182, 86, 255), pattern="metal"),
                CubeSpec("spec_top_l", (-3.4, 28.25, -4.75), (-0.7, 28.70, -4.2), (0, 0), (218, 182, 86, 255), pattern="metal"),
                CubeSpec("spec_bot_l", (-3.4, 26.35, -4.75), (-0.7, 26.80, -4.2), (0, 0), (218, 182, 86, 255), pattern="metal"),
                CubeSpec("spec_out_l", (-3.45, 26.55, -4.75), (-3.0, 28.50, -4.2), (0, 0), (218, 182, 86, 255), pattern="metal"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(-4.2, 13.0, 0.0), cubes=[CubeSpec("ink_pouch", (-5.5, 9.8, -1.5), (-3.8, 13.6, 1.5), (0, 0), (124, 42, 48, 255), accent=(236, 206, 94, 255), pattern="leather")]),
            ],
        ),
        False,
        128,
    )

    # 10. Mason: carved stonecutter headband + asymmetric stone shoulder guard + chisel pouch with chisel handles
    profs["mason"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("mason_band", (-4.35, 30.8, -4.35), (4.35, 32.6, 4.35), (0, 0), (136, 132, 126, 255), accent=(92, 88, 84, 255), pattern="metal"),
                CubeSpec("mason_emblem", (-1.1, 30.6, -4.75), (1.1, 32.8, -4.2), (0, 0), (168, 166, 162, 255), pattern="metal"),
            ],
            body_cubes=[
                CubeSpec("shoulder_pad", (-6.2, 20.8, -3.4), (-3.6, 24.4, 3.4), (0, 0), (150, 142, 132, 255), pattern="metal"),
                CubeSpec("mason_belt", (-4.4, 11.8, -3.4), (4.4, 14.0, 3.4), (0, 0), (112, 80, 56, 255), accent=(182, 186, 192, 255), pattern="leather"),
            ],
            body_children=[
                BoneSpec(
                    "pouch",
                    origin=(4.2, 13.0, 0.0),
                    cubes=[
                        CubeSpec("chisel_bag", (3.8, 9.4, -1.6), (5.5, 13.6, 1.6), (0, 0), (124, 94, 68, 255), accent=(176, 180, 186, 255), pattern="leather"),
                        CubeSpec("chisel_tip", (4.2, 13.4, -0.6), (5.1, 15.2, 0.6), (0, 0), (186, 192, 198, 255), pattern="metal"),
                    ],
                ),
            ],
        ),
        False,
        128,
    )

    # 11. Shepherd: fluffy cuffed wool cap + fleece shawl wrap + wool-shear pouch
    profs["shepherd"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("wool_cuff", (-4.6, 30.8, -4.6), (4.6, 32.8, 4.6), (0, 0), (238, 234, 226, 255), accent=(202, 192, 176, 255), pattern="fur"),
                CubeSpec("wool_crown", (-4.2, 32.8, -4.2), (4.2, 35.6, 4.2), (0, 0), (138, 92, 60, 255), accent=(196, 166, 122, 255), pattern="woven"),
                CubeSpec("pom", (-1.1, 35.4, -1.1), (1.1, 37.5, 1.1), (0, 0), (244, 240, 232, 255), accent=(214, 206, 194, 255), pattern="fur"),
            ],
            body_cubes=[
                CubeSpec("shawl", (-5.0, 20.0, -3.8), (5.0, 24.2, 3.8), (0, 0), (234, 228, 216, 255), accent=(178, 142, 98, 255), pattern="fur"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(-4.2, 13.0, 0.0), cubes=[CubeSpec("shear_pouch", (-5.4, 9.6, -1.4), (-3.8, 13.4, 1.4), (0, 0), (126, 86, 54, 255), accent=(196, 202, 208, 255), pattern="leather")]),
            ],
        ),
        False,
        128,
    )

    # 12. Toolsmith: glossy brass-rimmed workshop goggles + heavy riveted apron + hip hammer
    profs["toolsmith"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("goggle_strap", (-4.3, 30.8, -4.3), (4.3, 32.4, 4.3), (0, 0), (88, 64, 46, 255), pattern="leather"),
                CubeSpec("goggle_r", (0.6, 30.2, -5.2), (3.6, 33.0, -4.0), (0, 0), (206, 160, 68, 255), accent=(114, 202, 222, 255), pattern="goggle"),
                CubeSpec("goggle_l", (-3.6, 30.2, -5.2), (-0.6, 33.0, -4.0), (0, 0), (206, 160, 68, 255), accent=(114, 202, 222, 255), pattern="goggle"),
            ],
            body_children=[
                BoneSpec("apron", origin=(0.0, 22.0, -3.2), cubes=[CubeSpec("smith_apron", (-3.9, 8.2, -3.7), (3.9, 22.2, -3.0), (0, 0), (66, 66, 72, 255), accent=(168, 174, 184, 255), pattern="leather")]),
                BoneSpec(
                    "pouch",
                    origin=(4.2, 13.0, 0.0),
                    cubes=[
                        CubeSpec("hammer_loop", (3.9, 9.2, -0.8), (4.9, 13.8, 0.8), (0, 0), (126, 88, 54, 255), pattern="wood"),
                        CubeSpec("hammer_head", (3.7, 13.4, -1.6), (5.4, 15.0, 1.6), (0, 0), (154, 160, 170, 255), pattern="metal"),
                    ],
                ),
            ],
        ),
        False,
        128,
    )

    # 13. Weaponsmith: stitched eyepatch + riveted iron pauldron + armored chest strap + whetstone case
    profs["weaponsmith"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("patch_strap", (-4.3, 28.4, -4.3), (4.3, 29.8, 4.3), (0, 0), (54, 52, 58, 255), pattern="leather"),
                CubeSpec("eyepatch", (0.7, 26.4, -4.8), (3.5, 28.9, -4.0), (0, 0), (42, 40, 46, 255), accent=(182, 188, 196, 255), pattern="leather"),
            ],
            body_cubes=[
                CubeSpec("weapon_pauldron", (3.6, 20.6, -3.6), (7.5, 24.8, 3.6), (0, 0), (92, 98, 108, 255), pattern="metal"),
                CubeSpec("chest_strap", (-4.3, 13.0, -3.4), (4.3, 23.6, -2.9), (0, 0), (74, 56, 44, 255), accent=(128, 122, 118, 255), pattern="leather"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(-4.2, 13.0, 0.0), cubes=[CubeSpec("whetstone_case", (-5.5, 9.4, -1.6), (-3.8, 13.8, 1.6), (0, 0), (104, 108, 114, 255), pattern="metal")]),
            ],
        ),
        False,
        64,
    )

    # 14. Nitwit: iconic draped forest-green slouch coat (folded collar, full tunic, lower skirt, knotted hemp sash)
    profs["nitwit"] = (
        wrap_humanoid_gear(
            body_cubes=[
                CubeSpec("nitwit_collar", (-4.7, 21.4, -3.55), (4.7, 24.4, 3.55), (0, 0), (66, 136, 60, 255), accent=(108, 178, 88, 255), pattern="woven"),
                CubeSpec("nitwit_coat_torso", (-4.4, 13.6, -3.4), (4.4, 21.6, 3.4), (0, 0), (54, 120, 50, 255), accent=(98, 166, 82, 255), pattern="robe"),
                CubeSpec("nitwit_coat_skirt", (-4.45, 7.2, -3.45), (4.45, 13.6, 3.45), (0, 0), (58, 124, 54, 255), accent=(98, 166, 82, 255), pattern="robe"),
                CubeSpec("nitwit_sash", (-4.6, 12.6, -3.6), (4.6, 14.2, 3.6), (0, 0), (186, 162, 116, 255), accent=(72, 142, 64, 255), pattern="woven"),
            ],
        ),
        False,
        64,
    )

    return profs


# ---------------------------------------------------------------------------
# 3. VILLAGER BIOME 3D GEAR (all 8 biomes incl. ICE_CAVES!)
# ---------------------------------------------------------------------------

def build_biome_gear_models() -> dict[str, tuple[list[BoneSpec], bool, int]]:
    models: dict[str, tuple[list[BoneSpec], bool, int]] = {}

    # Ice Caves adult: open fur-framed glacial parka hood + sculpted shoulder mantle + glowing frost crystal clasp
    models["ice_caves"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("hood_top", (-4.8, 31.2, -4.4), (4.8, 34.9, 4.9), (0, 0), (70, 126, 168, 255), accent=(216, 240, 252, 255), pattern="woven"),
                CubeSpec("hood_back", (-4.8, 24.4, 2.2), (4.8, 31.4, 4.9), (0, 0), (64, 116, 158, 255), accent=(216, 240, 252, 255), pattern="woven"),
                CubeSpec("hood_side_r", (3.8, 24.4, -3.4), (4.9, 31.4, 2.6), (0, 0), (70, 126, 168, 255), pattern="woven"),
                CubeSpec("hood_side_l", (-4.9, 24.4, -3.4), (-3.8, 31.4, 2.6), (0, 0), (70, 126, 168, 255), pattern="woven"),
                # Fluffy frost-white fur framing the open face
                CubeSpec("fur_brow", (-5.0, 31.0, -5.0), (5.0, 33.0, -3.4), (0, 0), (232, 246, 254, 255), accent=(172, 222, 244, 255), pattern="fur"),
                CubeSpec("fur_cheek_r", (3.8, 24.4, -4.9), (5.0, 31.2, -3.3), (0, 0), (232, 246, 254, 255), accent=(172, 222, 244, 255), pattern="fur"),
                CubeSpec("fur_cheek_l", (-5.0, 24.4, -4.9), (-3.8, 31.2, -3.3), (0, 0), (232, 246, 254, 255), accent=(172, 222, 244, 255), pattern="fur"),
            ],
            body_cubes=[
                CubeSpec("glacial_mantle", (-5.2, 19.6, -3.6), (5.2, 24.4, 4.0), (0, 0), (64, 116, 158, 255), accent=(226, 246, 254, 255), pattern="fur"),
            ],
            body_children=[
                BoneSpec(
                    "emissive_frost",
                    origin=(0.0, 22.2, -3.9),
                    emissive=True,
                    cubes=[CubeSpec("frost_crystal", (-1.0, 21.1, -4.3), (1.0, 23.1, -3.5), (0, 0), (0, 0, 0, 0), emissive_color=(122, 244, 255, 255))],
                ),
            ],
        ),
        True,
        128,
    )

    # Ice Caves baby: cozy miniature open fur-framed hood + frost crystal pin
    models["ice_caves_baby"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("hood_top", (-4.5, 13.4, -3.9), (4.5, 16.6, 4.2), (0, 0), (70, 126, 168, 255), accent=(224, 244, 254, 255), pattern="woven"),
                CubeSpec("hood_back", (-4.5, 8.2, 1.8), (4.5, 13.6, 4.2), (0, 0), (64, 116, 158, 255), pattern="woven"),
                CubeSpec("fur_brow", (-4.7, 13.2, -4.3), (4.7, 14.6, -3.1), (0, 0), (232, 246, 254, 255), accent=(172, 222, 244, 255), pattern="fur"),
                CubeSpec("fur_cheek_r", (3.7, 8.2, -4.2), (4.7, 13.4, -3.0), (0, 0), (232, 246, 254, 255), accent=(172, 222, 244, 255), pattern="fur"),
                CubeSpec("fur_cheek_l", (-4.7, 8.2, -4.2), (-3.7, 13.4, -3.0), (0, 0), (232, 246, 254, 255), accent=(172, 222, 244, 255), pattern="fur"),
            ],
            body_children=[
                BoneSpec(
                    "emissive_frost",
                    origin=(0.0, 6.8, -2.2),
                    emissive=True,
                    cubes=[CubeSpec("frost_crystal", (-0.7, 6.0, -2.5), (0.7, 7.4, -2.0), (0, 0), (0, 0, 0, 0), emissive_color=(122, 244, 255, 255))],
                ),
            ],
            baby=True,
        ),
        True,
        128,
    )

    # Snow adult & baby: plush open fur-framed winter parka hood & cozy shoulder collar
    models["snow"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("snow_hood", (-4.7, 31.0, -4.3), (4.7, 34.8, 4.8), (0, 0), (88, 128, 166, 255), accent=(240, 244, 248, 255), pattern="woven"),
                CubeSpec("snow_hood_back", (-4.7, 24.4, 2.4), (4.7, 31.2, 4.8), (0, 0), (82, 120, 158, 255), pattern="woven"),
                CubeSpec("snow_fur_brow", (-4.9, 30.8, -4.85), (4.9, 32.6, -3.5), (0, 0), (240, 242, 246, 255), accent=(206, 218, 228, 255), pattern="fur"),
                CubeSpec("snow_fur_r", (3.8, 24.6, -4.75), (4.9, 31.0, -3.4), (0, 0), (240, 242, 246, 255), accent=(206, 218, 228, 255), pattern="fur"),
                CubeSpec("snow_fur_l", (-4.9, 24.6, -4.75), (-3.8, 31.0, -3.4), (0, 0), (240, 242, 246, 255), accent=(206, 218, 228, 255), pattern="fur"),
            ],
            body_cubes=[
                CubeSpec("parka_collar", (-5.0, 20.6, -3.6), (5.0, 24.2, 3.8), (0, 0), (84, 124, 162, 255), accent=(238, 244, 248, 255), pattern="fur"),
            ],
        ),
        False,
        128,
    )
    models["snow_baby"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("snow_hood", (-4.4, 13.6, -3.8), (4.4, 16.5, 4.1), (0, 0), (88, 128, 166, 255), accent=(240, 244, 248, 255), pattern="woven"),
                CubeSpec("snow_fur_brow", (-4.6, 13.3, -4.2), (4.6, 14.5, -3.1), (0, 0), (240, 242, 246, 255), accent=(206, 218, 228, 255), pattern="fur"),
            ],
            baby=True,
        ),
        False,
        64,
    )

    # Desert adult & baby: layered woven sun-cloth keffiyeh headwrap with turquoise & gold trim
    models["desert"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("desert_wrap", (-4.6, 30.8, -4.6), (4.6, 34.6, 4.6), (0, 0), (226, 192, 122, 255), accent=(56, 146, 140, 255), pattern="woven"),
                CubeSpec("desert_cord", (-4.75, 31.8, -4.75), (4.75, 33.0, 4.75), (0, 0), (218, 174, 68, 255), accent=(56, 146, 140, 255), pattern="woven"),
                CubeSpec("wrap_tail", (-3.8, 24.4, 3.6), (3.8, 31.2, 4.9), (0, 0), (218, 182, 112, 255), accent=(56, 146, 140, 255), pattern="woven"),
            ],
        ),
        False,
        128,
    )
    models["desert_baby"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("desert_wrap", (-4.4, 13.6, -3.9), (4.4, 16.4, 4.0), (0, 0), (226, 192, 122, 255), accent=(56, 146, 140, 255), pattern="woven"),
            ],
            baby=True,
        ),
        False,
        64,
    )

    # Swamp adult & baby: veined lily-pad cap + layered pink lotus blossom + mossy shoulder shawl
    models["swamp"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("lily_pad", (-5.5, 33.4, -5.5), (5.5, 34.6, 5.5), (0, 0), (74, 132, 60, 255), accent=(48, 96, 42, 255), pattern="leaf"),
                CubeSpec("lily_petals", (-2.0, 34.4, -2.2), (2.0, 35.6, 1.4), (0, 0), (222, 122, 172, 255), accent=(246, 192, 220, 255), pattern="flower"),
                CubeSpec("lily_notch", (-1.1, 35.4, -1.3), (1.1, 36.8, 0.7), (0, 0), (236, 152, 194, 255), accent=(248, 224, 96, 255), pattern="flower"),
            ],
            body_cubes=[
                CubeSpec("moss_shawl", (-4.7, 21.0, -3.5), (4.7, 24.0, 3.7), (0, 0), (74, 118, 60, 255), accent=(108, 84, 128, 255), pattern="leaf"),
            ],
        ),
        False,
        128,
    )
    models["swamp_baby"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("lily_pad", (-4.8, 15.6, -4.4), (4.8, 16.6, 4.4), (0, 0), (74, 132, 60, 255), accent=(48, 96, 42, 255), pattern="leaf"),
                CubeSpec("lily_bud", (-1.2, 16.5, -1.3), (1.2, 18.0, 1.1), (0, 0), (228, 134, 182, 255), accent=(248, 224, 96, 255), pattern="flower"),
            ],
            baby=True,
        ),
        False,
        64,
    )

    # Taiga adult: warm fur-trimmed pinewood shoulder collar + woven clasp
    models["taiga"] = (
        wrap_humanoid_gear(
            body_cubes=[
                CubeSpec("taiga_fur", (-5.0, 20.6, -3.6), (5.0, 24.2, 3.8), (0, 0), (118, 82, 56, 255), accent=(224, 214, 200, 255), pattern="fur"),
                CubeSpec("taiga_clasp", (-1.1, 21.2, -3.95), (1.1, 23.0, -3.45), (0, 0), (176, 56, 50, 255), accent=(224, 186, 82, 255), pattern="metal"),
            ],
        ),
        False,
        64,
    )

    # Jungle adult: woven tropical leaf headband + leaf plume + vine sash
    models["jungle"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("leaf_band", (-4.4, 31.0, -4.4), (4.4, 32.8, 4.4), (0, 0), (74, 142, 58, 255), accent=(222, 182, 68, 255), pattern="leaf"),
                CubeSpec("leaf_plume", (-4.8, 32.4, -0.8), (-3.8, 35.8, 0.8), (0, 0), (88, 162, 64, 255), accent=(224, 184, 68, 255), rotation=(0.0, 0.0, 18.0), origin=(-4.3, 32.4, 0.0), pattern="leaf"),
            ],
            body_cubes=[
                CubeSpec("jungle_sash", (-4.4, 13.0, -3.4), (4.4, 23.2, 3.4), (0, 0), (146, 108, 60, 255), accent=(74, 152, 64, 255), pattern="woven"),
            ],
        ),
        False,
        128,
    )

    # Savanna adult: woven terracotta & sun-gold headband + beaded shoulder collar
    models["savanna"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("savanna_band", (-4.4, 31.0, -4.4), (4.4, 33.0, 4.4), (0, 0), (192, 90, 52, 255), accent=(238, 192, 74, 255), pattern="woven"),
            ],
            body_cubes=[
                CubeSpec("bead_collar", (-4.8, 21.6, -3.55), (4.8, 23.8, 3.65), (0, 0), (230, 182, 68, 255), accent=(186, 72, 46, 255), pattern="woven"),
            ],
        ),
        False,
        64,
    )

    return models


def make_level_badge_bones() -> list[BoneSpec]:
    """Sculpted 3D profession rank leather belt buckle & hip medallion (Levels 1-5: Stone..Diamond)."""
    return wrap_humanoid_gear(
        body_cubes=[
            CubeSpec("belt_strap", (-4.45, 11.4, -3.45), (4.45, 13.2, 3.45), (0, 0), (84, 60, 42, 255), accent=(146, 110, 70, 255), pattern="leather"),
            CubeSpec("buckle_frame", (-1.5, 11.0, -4.05), (1.5, 13.6, -3.35), (0, 0), (148, 152, 158, 255), pattern="metal"),
            CubeSpec("hip_badge", (-4.9, 10.6, -1.2), (-4.1, 13.2, 1.2), (0, 0), (148, 152, 158, 255), pattern="metal"),
        ],
        body_children=[
            BoneSpec(
                "emissive_level_gem",
                origin=(0.0, 12.3, -4.1),
                emissive=True,
                cubes=[
                    CubeSpec("buckle_gem", (-0.85, 11.6, -4.25), (0.85, 13.0, -3.85), (0, 0), (0, 0, 0, 0), emissive_color=(72, 234, 248, 255)),
                    CubeSpec("hip_gem", (-5.05, 11.3, -0.6), (-4.65, 12.5, 0.6), (0, 0), (0, 0, 0, 0), emissive_color=(72, 234, 248, 255)),
                ],
            ),
        ],
    )


# ---------------------------------------------------------------------------
# 4. WANDERING TRADER (Sculpted Open Hood + Cloak + Backpack + Connected Lantern)
# ---------------------------------------------------------------------------

def make_wandering_trader_bones(
    robe: RGBA = (40, 86, 148, 255),
    trim: RGBA = (230, 188, 74, 255),
    pack: RGBA = (134, 86, 50, 255),
    lantern_glow: RGBA = (255, 210, 104, 255),
    fur_trim: bool = False,
) -> list[BoneSpec]:
    base = make_villager_adult_bones(
        skin=(202, 152, 120, 255),
        robe=robe,
        trim=trim,
        eye_color=(44, 128, 146, 255),
        brow_color=(86, 56, 38, 255),
        zombie=False,
    )
    upper_body = base[0].children[0]
    body = upper_body.children[0]
    head = upper_body.children[1]

    trim_pat = "fur" if fur_trim else "woven"
    face_trim_pat = "fur" if fur_trim else "stripe"
    face_trim_col = (232, 246, 254, 255) if fur_trim else shade(robe, 0.94)
    face_trim_acc = (172, 222, 244, 255) if fur_trim else trim

    # Sculpted open 3D traveler hood framing the face cleanly (no flat box overhang)
    head.cubes.extend([
        CubeSpec("hood_top", (-4.75, 31.0, -4.4), (4.75, 35.0, 5.0), (0, 0), shade(robe, 0.94), accent=trim, pattern="shaded"),
        CubeSpec("hood_drape", (-4.75, 24.4, 2.4), (4.75, 31.2, 5.1), (0, 0), shade(robe, 0.88), accent=trim, pattern="woven"),
        CubeSpec("hood_side_r", (3.85, 24.4, -3.4), (4.85, 31.2, 2.8), (0, 0), shade(robe, 0.92), accent=trim, pattern="shaded"),
        CubeSpec("hood_side_l", (-4.85, 24.4, -3.4), (-3.85, 31.2, 2.8), (0, 0), shade(robe, 0.92), accent=trim, pattern="shaded"),
        CubeSpec("hood_brow_trim", (-4.9, 30.8, -4.9), (4.9, 32.3, -3.5), (0, 0), face_trim_col, accent=face_trim_acc, pattern=face_trim_pat),
        CubeSpec("hood_cheek_r", (3.85, 24.6, -4.75), (4.9, 31.0, -3.35), (0, 0), face_trim_col, accent=face_trim_acc, pattern=face_trim_pat),
        CubeSpec("hood_cheek_l", (-4.9, 24.6, -4.75), (-3.85, 31.0, -3.35), (0, 0), face_trim_col, accent=face_trim_acc, pattern=face_trim_pat),
    ])

    # Draped traveler shoulder cowl
    body.cubes.append(
        CubeSpec("hood_collar", (-4.9, 21.4, -3.4), (4.9, 24.4, 3.8), (0, 0), shade(robe, 0.90), accent=trim, pattern=trim_pat)
    )

    # Flowing embroidered cloak trailing from shoulders
    cloak = BoneSpec(
        "cloak",
        origin=(0.0, 23.0, 3.2),
        cubes=[CubeSpec("cloak_panel", (-4.6, 5.5, 3.0), (4.6, 23.2, 4.2), (0, 0), shade(robe, 0.88), accent=trim, pattern=trim_pat)],
    )

    # Hanging swinging brass-and-iron lantern with real iron hanger hook attached to pack
    lantern = BoneSpec(
        "lantern",
        origin=(-4.2, 18.2, 6.2),
        children=[
            BoneSpec(
                "lantern_frame",
                origin=(-4.2, 18.2, 6.2),
                cubes=[
                    CubeSpec("lantern_hook", (-4.6, 17.6, 5.8), (-3.6, 19.2, 6.6), (0, 0), (76, 76, 84, 255), pattern="metal"),
                    CubeSpec("lantern_cap", (-5.5, 16.7, 5.0), (-2.9, 17.7, 7.4), (0, 0), (74, 74, 82, 255), pattern="metal"),
                    CubeSpec("lantern_base", (-5.5, 13.1, 5.0), (-2.9, 14.1, 7.4), (0, 0), (74, 74, 82, 255), pattern="metal"),
                ],
            ),
            BoneSpec(
                "emissive_lantern",
                origin=(-4.2, 15.4, 6.2),
                emissive=True,
                cubes=[CubeSpec("lantern_core", (-5.1, 14.1, 5.4), (-3.3, 16.7, 7.0), (0, 0), (0, 0, 0, 0), emissive_color=lantern_glow)],
            ),
        ],
    )

    # Stitched leather adventurer backpack + rolled bedroll + lantern mounting bar + side pouch
    backpack = BoneSpec(
        "backpack",
        origin=(0.0, 19.0, 3.6),
        cubes=[
            CubeSpec("pack_body", (-4.0, 12.0, 3.6), (4.0, 22.0, 8.8), (0, 0), pack, accent=trim, pattern="leather"),
            CubeSpec("pack_flap", (-4.2, 18.4, 3.8), (4.2, 22.2, 9.1), (0, 0), shade(pack, 0.92), accent=trim, pattern="leather"),
            CubeSpec("bedroll", (-4.9, 22.0, 3.8), (4.9, 25.4, 7.4), (0, 0), (192, 66, 58, 255) if not fur_trim else (196, 234, 248, 255), accent=trim, pattern="fur" if fur_trim else "woven"),
            CubeSpec("side_pouch", (3.8, 13.0, 4.4), (5.6, 18.4, 8.0), (0, 0), shade(pack, 0.88), accent=trim, pattern="leather"),
            CubeSpec("lantern_bracket", (-4.8, 18.4, 5.8), (-3.4, 19.4, 6.8), (0, 0), (88, 86, 94, 255), pattern="metal"),
        ],
        children=[lantern],
    )

    body.children.extend([cloak, backpack])
    return base


# ---------------------------------------------------------------------------
# 5. ADULT & BABY TRADER LLAMAS + 3D SADDLEBAGS, HALTER & COLLAR TASSELS
# ---------------------------------------------------------------------------

def make_trader_llama_bones(
    coat: RGBA = (228, 214, 184, 255),
    baby: bool = False,
) -> list[BoneSpec]:
    if baby:
        head_children = [
            BoneSpec("ear_right", origin=(1.6, 17.5, -4.5), cubes=[CubeSpec("ear_r", (0.8, 17.5, -5.2), (2.4, 20.2, -3.8), (0, 0), shade(coat, 0.94), pattern="llama_ear")]),
            BoneSpec("ear_left", origin=(-1.6, 17.5, -4.5), cubes=[CubeSpec("ear_l", (-2.4, 17.5, -5.2), (-0.8, 20.2, -3.8), (0, 0), shade(coat, 0.94), pattern="llama_ear")]),
            BoneSpec("right_eyelid", origin=(1.5, 16.3, -6.58), cubes=[CubeSpec("eyelid_r", (0.9, 15.2, -6.72), (2.1, 16.3, -6.52), (0, 0), shade(coat, 0.90), pattern="eyelid")]),
            BoneSpec("left_eyelid", origin=(-1.5, 16.3, -6.58), cubes=[CubeSpec("eyelid_l", (-2.1, 15.2, -6.72), (-0.9, 16.3, -6.52), (0, 0), shade(coat, 0.90), pattern="eyelid")]),
            BoneSpec("right_pupil", origin=(1.5, 15.7, -6.55), cubes=[CubeSpec("pupil_r", (1.2, 15.3, -6.66), (1.8, 16.1, -6.51), (0, 0), (46, 36, 28, 255), pattern="pupil")]),
            BoneSpec("left_pupil", origin=(-1.5, 15.7, -6.55), cubes=[CubeSpec("pupil_l", (-1.8, 15.3, -6.66), (-1.2, 16.1, -6.51), (0, 0), (46, 36, 28, 255), pattern="pupil")]),
            BoneSpec("right_eyebrow", origin=(1.5, 16.6, -6.60), cubes=[CubeSpec("brow_r", (0.8, 16.4, -6.82), (2.2, 17.0, -6.52), (0, 0), shade(coat, 0.65), pattern="brow")]),
            BoneSpec("left_eyebrow", origin=(-1.5, 16.6, -6.60), cubes=[CubeSpec("brow_l", (-2.2, 16.4, -6.82), (-0.8, 17.0, -6.52), (0, 0), shade(coat, 0.65), pattern="brow")]),
        ]
        head = BoneSpec(
            "head",
            origin=(0.0, 14.5, -4.5),
            cubes=[
                CubeSpec("skull", (-2.5, 14.0, -6.5), (2.5, 17.8, -2.5), (0, 0), coat, pattern="face_llama"),
                CubeSpec("muzzle", (-1.6, 14.0, -8.5), (1.6, 16.0, -6.5), (0, 0), shade(coat, 0.94), pattern="llama_muzzle"),
            ],
            children=head_children,
        )
        neck = BoneSpec(
            "neck",
            origin=(0.0, 9.5, -3.5),
            cubes=[CubeSpec("neck_col", (-2.0, 9.5, -5.5), (2.0, 14.6, -2.5), (0, 0), coat, pattern="fur")],
            children=[head],
        )
        tail = BoneSpec("tail", origin=(0.0, 9.5, 4.5), cubes=[CubeSpec("tail_tuft", (-1.0, 7.5, 4.5), (1.0, 10.0, 6.2), (0, 0), shade(coat, 0.92), pattern="fur")])
        body = BoneSpec(
            "body",
            origin=(0.0, 8.0, 0.0),
            cubes=[CubeSpec("torso", (-3.5, 5.8, -4.8), (3.5, 11.0, 4.8), (0, 0), coat, pattern="fur")],
            children=[neck, tail],
        )
        legs = [
            BoneSpec("right_front_leg", origin=(2.0, 6.0, -3.2), cubes=[CubeSpec("leg_rf", (1.0, 0.0, -4.2), (3.0, 6.2, -2.2), (0, 0), shade(coat, 0.88), pattern="hoof")]),
            BoneSpec("left_front_leg", origin=(-2.0, 6.0, -3.2), cubes=[CubeSpec("leg_lf", (-3.0, 0.0, -4.2), (-1.0, 6.2, -2.2), (0, 0), shade(coat, 0.88), pattern="hoof")]),
            BoneSpec("right_hind_leg", origin=(2.0, 6.0, 3.2), cubes=[CubeSpec("leg_rh", (1.0, 0.0, 2.2), (3.0, 6.2, 4.2), (0, 0), shade(coat, 0.88), pattern="hoof")]),
            BoneSpec("left_hind_leg", origin=(-2.0, 6.0, 3.2), cubes=[CubeSpec("leg_lh", (-3.0, 0.0, 2.2), (-1.0, 6.2, 4.2), (0, 0), shade(coat, 0.88), pattern="hoof")]),
        ]
        return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[body, *legs])]

    # Adult Trader Llama (feet at y=0, total height ~32px)
    head_children = [
        BoneSpec("ear_right", origin=(2.5, 29.5, -7.2), cubes=[CubeSpec("ear_r", (1.2, 29.5, -8.4), (3.6, 33.4, -6.2), (0, 0), shade(coat, 0.94), pattern="llama_ear")]),
        BoneSpec("ear_left", origin=(-2.5, 29.5, -7.2), cubes=[CubeSpec("ear_l", (-3.6, 29.5, -8.4), (-1.2, 33.4, -6.2), (0, 0), shade(coat, 0.94), pattern="llama_ear")]),
        BoneSpec("right_eyelid", origin=(2.2, 28.0, -10.58), cubes=[CubeSpec("eyelid_r", (1.2, 26.4, -10.74), (3.2, 28.0, -10.52), (0, 0), shade(coat, 0.90), pattern="eyelid")]),
        BoneSpec("left_eyelid", origin=(-2.2, 28.0, -10.58), cubes=[CubeSpec("eyelid_l", (-3.2, 26.4, -10.74), (-1.2, 28.0, -10.52), (0, 0), shade(coat, 0.90), pattern="eyelid")]),
        BoneSpec("right_pupil", origin=(2.2, 27.2, -10.55), cubes=[CubeSpec("pupil_r", (1.7, 26.6, -10.68), (2.7, 27.8, -10.51), (0, 0), (46, 36, 28, 255), pattern="pupil")]),
        BoneSpec("left_pupil", origin=(-2.2, 27.2, -10.55), cubes=[CubeSpec("pupil_l", (-2.7, 26.6, -10.68), (-1.7, 27.8, -10.51), (0, 0), (46, 36, 28, 255), pattern="pupil")]),
        BoneSpec("right_eyebrow", origin=(2.2, 28.4, -10.62), cubes=[CubeSpec("brow_r", (1.0, 28.1, -10.88), (3.4, 28.9, -10.52), (0, 0), shade(coat, 0.65), pattern="brow")]),
        BoneSpec("left_eyebrow", origin=(-2.2, 28.4, -10.62), cubes=[CubeSpec("brow_l", (-3.4, 28.1, -10.88), (-1.0, 28.9, -10.52), (0, 0), shade(coat, 0.65), pattern="brow")]),
    ]
    head = BoneSpec(
        "head",
        origin=(0.0, 25.0, -7.5),
        cubes=[
            CubeSpec("skull", (-4.0, 24.5, -10.5), (4.0, 29.8, -4.5), (0, 0), coat, pattern="face_llama"),
            CubeSpec("muzzle", (-2.4, 24.4, -14.0), (2.4, 27.4, -10.5), (0, 0), shade(coat, 0.94), pattern="llama_muzzle"),
        ],
        children=head_children,
    )
    neck = BoneSpec(
        "neck",
        origin=(0.0, 17.0, -6.5),
        cubes=[CubeSpec("neck_col", (-3.2, 16.5, -9.5), (3.2, 25.2, -4.5), (0, 0), coat, pattern="fur")],
        children=[head],
    )
    tail = BoneSpec("tail", origin=(0.0, 17.5, 8.5), cubes=[CubeSpec("tail_tuft", (-1.5, 13.5, 8.5), (1.5, 18.2, 11.0), (0, 0), shade(coat, 0.92), pattern="fur")])
    body = BoneSpec(
        "body",
        origin=(0.0, 15.0, 0.0),
        cubes=[CubeSpec("torso", (-6.0, 11.5, -8.5), (6.0, 20.5, 8.5), (0, 0), coat, pattern="fur")],
        children=[neck, tail],
    )
    legs = [
        BoneSpec("right_front_leg", origin=(3.5, 12.0, -5.5), cubes=[CubeSpec("leg_rf", (1.5, 0.0, -7.5), (5.5, 12.2, -3.5), (0, 0), shade(coat, 0.88), pattern="hoof")]),
        BoneSpec("left_front_leg", origin=(-3.5, 12.0, -5.5), cubes=[CubeSpec("leg_lf", (-5.5, 0.0, -7.5), (-1.5, 12.2, -3.5), (0, 0), shade(coat, 0.88), pattern="hoof")]),
        BoneSpec("right_hind_leg", origin=(3.5, 12.0, 5.5), cubes=[CubeSpec("leg_rh", (1.5, 0.0, 3.5), (5.5, 12.2, 7.5), (0, 0), shade(coat, 0.88), pattern="hoof")]),
        BoneSpec("left_hind_leg", origin=(-3.5, 12.0, 5.5), cubes=[CubeSpec("leg_lh", (-5.5, 0.0, 3.5), (-1.5, 12.2, 7.5), (0, 0), shade(coat, 0.88), pattern="hoof")]),
    ]
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[body, *legs])]


def make_trader_llama_gear_bones(
    blanket: RGBA = (42, 88, 152, 255),
    trim: RGBA = (232, 192, 76, 255),
    bag: RGBA = (138, 90, 54, 255),
    lantern_glow: RGBA = (255, 210, 108, 255),
    baby: bool = False,
    frost: bool = False,
) -> list[BoneSpec]:
    blanket_pat = "fur" if frost else "woven"
    if baby:
        saddlebags = BoneSpec(
            "saddlebags",
            origin=(0.0, 8.0, 0.0),
            cubes=[CubeSpec("blanket", (-3.8, 6.4, -3.4), (3.8, 11.4, 3.4), (0, 0), blanket, accent=trim, pattern=blanket_pat)],
            children=[
                BoneSpec("right_bag", origin=(3.8, 9.0, 0.0), cubes=[CubeSpec("bag_r", (3.6, 6.2, -2.4), (5.4, 9.6, 2.4), (0, 0), bag, accent=trim, pattern="leather")]),
                BoneSpec("left_bag", origin=(-3.8, 9.0, 0.0), cubes=[CubeSpec("bag_l", (-5.4, 6.2, -2.4), (-3.6, 9.6, 2.4), (0, 0), bag, accent=trim, pattern="leather")]),
            ],
        )
        # Matching miniature woven neck scarf + noseband aligned to baby llama neck/head pivots
        baby_head_gear = BoneSpec(
            "head",
            origin=(0.0, 14.5, -4.5),
            cubes=[CubeSpec("halter_band", (-1.8, 14.3, -8.1), (1.8, 15.2, -6.9), (0, 0), trim, accent=blanket, pattern="woven")],
        )
        baby_neck_gear = BoneSpec(
            "neck",
            origin=(0.0, 9.5, -3.5),
            cubes=[
                CubeSpec("neck_collar", (-2.25, 10.6, -5.75), (2.25, 12.2, -2.25), (0, 0), blanket, accent=trim, pattern=blanket_pat),
                CubeSpec("chest_tassel", (-0.8, 9.0, -6.05), (0.8, 11.0, -5.4), (0, 0), trim, accent=blanket, pattern="woven"),
            ],
            children=[baby_head_gear],
        )
        return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 8.0, 0.0), children=[saddlebags, baby_neck_gear])])]

    # Adult lantern with iron hook cleanly attached to saddlebag bracket arm
    lantern = BoneSpec(
        "lantern",
        origin=(7.8, 14.2, -5.0),
        children=[
            BoneSpec(
                "lantern_cap",
                origin=(7.8, 14.2, -5.0),
                cubes=[
                    CubeSpec("hook", (7.4, 14.0, -5.4), (8.2, 15.2, -4.6), (0, 0), (74, 74, 82, 255), pattern="metal"),
                    CubeSpec("cap", (6.8, 13.4, -6.0), (8.8, 14.2, -4.0), (0, 0), (74, 74, 82, 255), pattern="metal"),
                    CubeSpec("base", (6.8, 10.6, -6.0), (8.8, 11.4, -4.0), (0, 0), (74, 74, 82, 255), pattern="metal"),
                ],
            ),
            BoneSpec(
                "emissive_lantern",
                origin=(7.8, 12.4, -5.0),
                emissive=True,
                cubes=[CubeSpec("core", (7.1, 11.4, -5.7), (8.5, 13.4, -4.3), (0, 0), (0, 0, 0, 0), emissive_color=lantern_glow)],
            ),
        ],
    )

    saddlebags = BoneSpec(
        "saddlebags",
        origin=(0.0, 15.0, 0.0),
        cubes=[
            CubeSpec("blanket", (-6.4, 12.2, -6.8), (6.4, 21.0, 6.8), (0, 0), blanket, accent=trim, pattern=blanket_pat),
            CubeSpec("rolled_rug", (-5.4, 21.0, 3.0), (5.4, 23.8, 6.2), (0, 0), (192, 66, 58, 255) if not frost else (196, 236, 250, 255), accent=trim, pattern="woven"),
            CubeSpec("lantern_arm", (6.0, 14.8, -5.5), (8.4, 15.6, -4.5), (0, 0), (84, 84, 92, 255), pattern="metal"),
        ],
        children=[
            BoneSpec("right_bag", origin=(6.4, 17.5, 0.0), cubes=[CubeSpec("bag_r", (6.2, 10.5, -4.6), (9.6, 18.2, 4.6), (0, 0), bag, accent=trim, pattern="leather")]),
            BoneSpec("left_bag", origin=(-6.4, 17.5, 0.0), cubes=[CubeSpec("bag_l", (-9.6, 10.5, -4.6), (-6.2, 18.2, 4.6), (0, 0), bag, accent=trim, pattern="leather")]),
            lantern,
        ],
    )

    # Woven trader neck mantle + dangling gold chest tassel + decorative muzzle halter (tracks animated neck/head!)
    head_gear = BoneSpec(
        "head",
        origin=(0.0, 25.0, -7.5),
        cubes=[
            CubeSpec("halter_band", (-2.65, 25.0, -13.1), (2.65, 26.2, -11.4), (0, 0), trim, accent=blanket, pattern="woven"),
            CubeSpec("halter_crown", (-4.25, 28.4, -9.8), (4.25, 29.4, -7.0), (0, 0), blanket, accent=trim, pattern="woven"),
        ],
    )
    neck_gear = BoneSpec(
        "neck",
        origin=(0.0, 17.0, -6.5),
        cubes=[
            CubeSpec("neck_collar", (-3.55, 18.2, -9.85), (3.55, 20.6, -4.15), (0, 0), blanket, accent=trim, pattern=blanket_pat),
            CubeSpec("chest_tassel", (-1.4, 15.2, -10.25), (1.4, 18.6, -9.4), (0, 0), trim, accent=blanket, pattern="woven"),
        ],
        children=[head_gear],
    )
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 15.0, 0.0), children=[saddlebags, neck_gear])])]


# ---------------------------------------------------------------------------
# 6. IRON GOLEM (Forged Plate Seams, Pauldrons, Stepped Moss Vines & Emissive Eyes)
# ---------------------------------------------------------------------------

def make_iron_golem_bones(
    iron: RGBA = (206, 200, 192, 255),
    dark_iron: RGBA = (150, 146, 142, 255),
    vine: RGBA = (78, 134, 62, 255),
    eye_glow: RGBA = (255, 122, 58, 255),
) -> list[BoneSpec]:
    head_children = [
        BoneSpec("nose", origin=(0.0, 35.0, -6.0), cubes=[CubeSpec("nose", (-1.2, 31.8, -8.2), (1.2, 36.0, -5.8), (0, 0), shade(iron, 0.90), pattern="metal")]),
        BoneSpec("right_eyelid", origin=(2.0, 37.2, -6.10), cubes=[CubeSpec("eyelid_r", (0.8, 35.6, -6.26), (3.2, 37.2, -6.04), (0, 0), dark_iron, pattern="eyelid")]),
        BoneSpec("left_eyelid", origin=(-2.0, 37.2, -6.10), cubes=[CubeSpec("eyelid_l", (-3.2, 35.6, -6.26), (-0.8, 37.2, -6.04), (0, 0), dark_iron, pattern="eyelid")]),
        BoneSpec("right_pupil", origin=(2.0, 36.4, -6.06), cubes=[CubeSpec("pupil_r", (1.4, 35.9, -6.18), (2.6, 36.9, -6.02), (0, 0), (198, 62, 46, 255), pattern="pupil")]),
        BoneSpec("left_pupil", origin=(-2.0, 36.4, -6.06), cubes=[CubeSpec("pupil_l", (-2.6, 35.9, -6.18), (-1.4, 36.9, -6.02), (0, 0), (198, 62, 46, 255), pattern="pupil")]),
        BoneSpec("right_eyebrow", origin=(2.0, 37.8, -6.25), cubes=[CubeSpec("brow_r", (0.4, 37.2, -6.9), (3.8, 38.6, -5.9), (0, 0), dark_iron, pattern="metal")]),
        BoneSpec("left_eyebrow", origin=(-2.0, 37.8, -6.25), cubes=[CubeSpec("brow_l", (-3.8, 37.2, -6.9), (-0.4, 38.6, -5.9), (0, 0), dark_iron, pattern="metal")]),
        BoneSpec(
            "emissive_eyes",
            origin=(0.0, 36.4, -6.12),
            emissive=True,
            cubes=[
                CubeSpec("emissive_eye_r", (1.2, 35.9, -6.24), (2.8, 36.9, -6.05), (0, 0), (0, 0, 0, 0), emissive_color=eye_glow),
                CubeSpec("emissive_eye_l", (-2.8, 35.9, -6.24), (-1.2, 36.9, -6.05), (0, 0), (0, 0, 0, 0), emissive_color=eye_glow),
            ],
        ),
    ]

    head = BoneSpec(
        "head",
        origin=(0.0, 31.0, -2.0),
        cubes=[CubeSpec("head", (-4.0, 31.0, -6.0), (4.0, 41.0, 2.0), (0, 0), iron, accent=vine, pattern="face_golem")],
        children=head_children,
    )

    body = BoneSpec(
        "body",
        origin=(0.0, 16.0, 0.0),
        cubes=[
            CubeSpec("chest", (-9.0, 20.0, -6.0), (9.0, 32.0, 5.0), (0, 0), iron, pattern="golem_plate"),
            CubeSpec("waist", (-4.8, 15.0, -3.5), (4.8, 20.0, 3.0), (0, 0), dark_iron, pattern="metal"),
            CubeSpec("collar_guard", (-6.2, 31.6, 2.0), (6.2, 34.6, 5.4), (0, 0), dark_iron, pattern="metal"),
            CubeSpec("pauldron_r", (7.8, 27.6, -5.8), (13.4, 33.2, 4.8), (0, 0), dark_iron, pattern="metal"),
            CubeSpec("pauldron_l", (-13.4, 27.6, -5.8), (-7.8, 33.2, 4.8), (0, 0), dark_iron, pattern="metal"),
            CubeSpec("vine_chest_a", (-8.6, 28.4, -6.4), (-5.2, 31.6, -5.8), (0, 0), vine, accent=shade(vine, 1.24), pattern="leaf"),
            CubeSpec("vine_chest_b", (-6.6, 25.0, -6.4), (-3.8, 29.0, -5.8), (0, 0), shade(vine, 0.92), accent=shade(vine, 1.20), pattern="leaf"),
            CubeSpec("vine_chest_c", (-5.0, 21.8, -6.35), (-2.8, 25.4, -5.85), (0, 0), shade(vine, 0.86), accent=shade(vine, 1.16), pattern="leaf"),
            CubeSpec("vine_shoulder", (4.8, 28.4, 4.7), (8.6, 32.0, 5.5), (0, 0), vine, accent=shade(vine, 1.24), pattern="leaf"),
        ],
    )

    right_arm = BoneSpec(
        "right_arm",
        origin=(11.0, 30.0, 0.0),
        cubes=[
            CubeSpec("arm_r", (9.0, 3.0, -3.0), (13.0, 31.0, 3.0), (0, 0), iron, pattern="golem_plate"),
            CubeSpec("gauntlet_r", (8.6, 3.0, -3.4), (13.4, 11.2, 3.4), (0, 0), dark_iron, pattern="metal"),
        ],
    )
    left_arm = BoneSpec(
        "left_arm",
        origin=(-11.0, 30.0, 0.0),
        cubes=[
            CubeSpec("arm_l", (-13.0, 3.0, -3.0), (-9.0, 31.0, 3.0), (0, 0), iron, pattern="golem_plate"),
            CubeSpec("gauntlet_l", (-13.4, 3.0, -3.4), (-8.6, 11.2, 3.4), (0, 0), dark_iron, pattern="metal"),
        ],
    )

    upper_body = BoneSpec("upper_body", origin=(0.0, 16.0, 0.0), children=[body, head, right_arm, left_arm])
    right_leg = BoneSpec("right_leg", origin=(4.5, 16.0, 0.0), cubes=[CubeSpec("leg_r", (1.5, 0.0, -2.5), (7.5, 16.0, 2.5), (0, 0), iron, pattern="golem_plate")])
    left_leg = BoneSpec("left_leg", origin=(-4.5, 16.0, 0.0), cubes=[CubeSpec("leg_l", (-7.5, 0.0, -2.5), (-1.5, 16.0, 2.5), (0, 0), iron, pattern="golem_plate")])
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[upper_body, right_leg, left_leg])]


def make_crackiness_overlay(tex_w: int, tex_h: int, cubes: list[CubeSpec], severity: int) -> Image.Image:
    """Generates a crisp branching fissure crackiness overlay aligned to iron_golem UVs."""
    img = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    crack_core = (22, 20, 24, 245)
    crack_rim = (118, 112, 108, 190)

    for idx, c in enumerate(cubes):
        if c.emissive_color is not None or c.name.startswith(("eyelid", "pupil", "brow", "vine")):
            continue
        u, v = c.uv
        dx = max(1, int(math.ceil(abs(c.to[0] - c.frm[0]))))
        dy = max(1, int(math.ceil(abs(c.to[1] - c.frm[1]))))
        dz = max(1, int(math.ceil(abs(c.to[2] - c.frm[2]))))
        if dx < 4 or dy < 4:
            continue
        # Paint cracks on front, back, left & right faces
        faces = [
            (u + dz, v + dz, dx, dy),
            (u + dz + dx + dz, v + dz, dx, dy),
            (u, v + dz, dz, dy),
            (u + dz + dx, v + dz, dz, dy),
        ]
        for f_idx, (fx0, fy0, fw, fh) in enumerate(faces):
            if fw < 3 or fh < 4:
                continue
            num_branches = severity + (1 if fw >= 8 else 0)
            for k in range(num_branches):
                sx = fx0 + 1 + ((idx * 5 + f_idx * 3 + k * 7) % max(1, fw - 2))
                sy = fy0 + 1 + ((idx * 3 + f_idx * 5 + k * 4) % max(1, fh - 3))
                mx = max(fx0, min(fx0 + fw - 1, sx + (2 if (k + idx) % 2 == 0 else -2)))
                my = min(fy0 + fh - 2, sy + 2 + (k % 3))
                ex = max(fx0, min(fx0 + fw - 1, mx + (1 if k % 2 == 0 else -2)))
                ey = min(fy0 + fh - 1, my + 2 + ((idx + k) % 3))
                pts = [(sx, sy), (mx, my), (ex, ey)]
                rim_pts = [(min(fx0 + fw - 1, x + 1), y) for x, y in pts]
                draw.line(rim_pts, fill=crack_rim, width=1)
                draw.line(pts, fill=crack_core, width=1)
                if severity >= 3:
                    # Secondary fork branch for high damage
                    bx = max(fx0, min(fx0 + fw - 1, mx + (-2 if k % 2 == 0 else 2)))
                    by = min(fy0 + fh - 1, my + 2)
                    draw.line([(mx, my), (bx, by)], fill=crack_core, width=1)
    return img


# ---------------------------------------------------------------------------
# 7. V2 MOBS: WITCH, PILLAGER, VINDICATOR, EVOKER, SNOW GOLEM
# ---------------------------------------------------------------------------

def make_witch_bones() -> list[BoneSpec]:
    skin: RGBA = (182, 168, 152, 255)
    robe: RGBA = (58, 36, 78, 255)
    trim: RGBA = (116, 174, 86, 255)
    gold: RGBA = (224, 186, 76, 255)
    hat_col: RGBA = (38, 32, 46, 255)

    nose = BoneSpec(
        "nose",
        origin=(0.0, 26.0, -4.0),
        cubes=[
            CubeSpec("nose", (-1.0, 23.0, -6.0), (1.0, 27.0, -4.0), (0, 0), shade(skin, 0.94), pattern="nose"),
            CubeSpec("wart", (0.2, 24.4, -6.5), (1.2, 25.4, -5.7), (0, 0), (112, 142, 76, 255)),
        ],
    )
    hat = BoneSpec(
        "hat",
        origin=(0.0, 32.0, 0.0),
        cubes=[
            CubeSpec("hat_brim", (-6.2, 31.8, -6.2), (6.2, 33.2, 6.2), (0, 0), hat_col, accent=trim, pattern="woven"),
            CubeSpec("hat_base", (-4.2, 33.2, -4.2), (4.2, 36.8, 4.2), (0, 0), shade(hat_col, 1.06), accent=trim, pattern="stripe"),
            CubeSpec("hat_buckle", (-1.4, 33.4, -4.55), (1.4, 35.4, -4.0), (0, 0), gold, pattern="metal"),
            CubeSpec("hat_mid", (-2.8, 36.4, -2.5), (2.8, 40.4, 3.1), (0, 0), hat_col, rotation=(14.0, 0.0, -8.0), origin=(0.0, 36.4, 0.3)),
            CubeSpec("hat_tip", (-1.5, 39.6, -0.8), (1.5, 43.2, 2.2), (0, 0), shade(hat_col, 0.92), rotation=(34.0, 0.0, -16.0), origin=(0.0, 39.6, 0.8)),
        ],
    )
    head = BoneSpec(
        "head",
        origin=(0.0, 24.0, 0.0),
        cubes=[CubeSpec("head", (-4.0, 24.0, -4.0), (4.0, 34.0, 4.0), (0, 0), skin, pattern="face_witch")],
        children=[
            nose,
            hat,
            BoneSpec("right_eyelid", origin=(2.0, 29.0, -4.08), cubes=[CubeSpec("eyelid_r", (1.0, 27.0, -4.22), (3.0, 29.0, -4.02), (0, 0), shade(skin, 0.88), pattern="eyelid")]),
            BoneSpec("left_eyelid", origin=(-2.0, 29.0, -4.08), cubes=[CubeSpec("eyelid_l", (-3.0, 27.0, -4.22), (-1.0, 29.0, -4.02), (0, 0), shade(skin, 0.88), pattern="eyelid")]),
            BoneSpec("right_pupil", origin=(2.0, 28.0, -4.05), cubes=[CubeSpec("pupil_r", (1.5, 27.3, -4.16), (2.5, 28.7, -4.01), (0, 0), (146, 54, 178, 255), pattern="pupil")]),
            BoneSpec("left_pupil", origin=(-2.0, 28.0, -4.05), cubes=[CubeSpec("pupil_l", (-2.5, 27.3, -4.16), (-1.5, 28.7, -4.01), (0, 0), (146, 54, 178, 255), pattern="pupil")]),
            BoneSpec("right_eyebrow", origin=(2.0, 29.5, -4.15), cubes=[CubeSpec("brow_r", (0.8, 29.1, -4.45), (3.4, 30.1, -4.0), (0, 0), (46, 38, 48, 255), pattern="brow")]),
            BoneSpec("left_eyebrow", origin=(-2.0, 29.5, -4.15), cubes=[CubeSpec("brow_l", (-3.4, 29.1, -4.45), (-0.8, 30.1, -4.0), (0, 0), (46, 38, 48, 255), pattern="brow")]),
        ],
    )

    cloak = BoneSpec(
        "cloak",
        origin=(0.0, 23.0, 3.1),
        cubes=[CubeSpec("cloak_panel", (-4.5, 5.8, 2.9), (4.5, 23.2, 4.0), (0, 0), shade(robe, 0.82), accent=trim, pattern="woven")],
    )
    potion_pouch = BoneSpec(
        "pouch",
        origin=(4.2, 13.0, 0.0),
        cubes=[
            CubeSpec("vial_cap_1", (4.2, 12.8, -1.8), (5.4, 13.8, -0.6), (0, 0), (156, 118, 72, 255), pattern="wood"),
            CubeSpec("vial_cap_2", (4.2, 12.6, 0.2), (5.4, 13.6, 1.4), (0, 0), (156, 118, 72, 255), pattern="wood"),
        ],
        children=[
            BoneSpec(
                "emissive_potions",
                origin=(4.8, 11.2, 0.0),
                emissive=True,
                cubes=[
                    CubeSpec("vial_green", (4.1, 10.2, -1.9), (5.5, 12.8, -0.5), (0, 0), (0, 0, 0, 0), emissive_color=(112, 248, 122, 255)),
                    CubeSpec("vial_magenta", (4.1, 10.0, 0.1), (5.5, 12.6, 1.5), (0, 0), (0, 0, 0, 0), emissive_color=(232, 102, 255, 255)),
                ],
            )
        ],
    )

    body = BoneSpec(
        "body",
        origin=(0.0, 12.0, 0.0),
        cubes=[
            CubeSpec("torso", (-4.0, 12.0, -3.0), (4.0, 24.0, 3.0), (0, 0), robe, accent=trim, pattern="robe"),
            CubeSpec("robe_hem", (-4.0, 6.0, -3.0), (4.0, 12.0, 3.0), (0, 0), shade(robe, 0.88), accent=trim, inflate=0.25, pattern="robe"),
            CubeSpec("witch_collar", (-4.7, 21.8, -3.4), (4.7, 24.3, 3.6), (0, 0), shade(robe, 0.84), accent=gold, pattern="woven"),
            CubeSpec("potion_belt", (-4.4, 11.8, -3.4), (4.4, 13.6, 3.4), (0, 0), (62, 46, 36, 255), accent=gold, pattern="leather"),
        ],
        children=[cloak, potion_pouch],
    )
    arms = BoneSpec(
        "arms",
        origin=(0.0, 21.0, -1.0),
        rotation=(43.0, 0.0, 0.0),
        cubes=[
            CubeSpec("sleeve_r", (4.0, 14.0, -3.0), (8.0, 22.0, 1.0), (0, 0), robe, accent=trim, pattern="sleeve"),
            CubeSpec("sleeve_l", (-8.0, 14.0, -3.0), (-4.0, 22.0, 1.0), (0, 0), robe, accent=trim, pattern="sleeve"),
            CubeSpec("forearms", (-4.0, 14.0, -3.0), (4.0, 18.0, 1.0), (0, 0), shade(robe, 0.90), accent=trim, pattern="sleeve"),
        ],
    )
    upper_body = BoneSpec("upper_body", origin=(0.0, 12.0, 0.0), children=[body, head, arms])
    right_leg = BoneSpec("right_leg", origin=(2.0, 12.0, 0.0), cubes=[CubeSpec("leg_r", (0.0, 0.0, -2.0), (4.0, 12.0, 2.0), (0, 0), shade(robe, 0.72), pattern="boot")])
    left_leg = BoneSpec("left_leg", origin=(-2.0, 12.0, 0.0), cubes=[CubeSpec("leg_l", (-4.0, 0.0, -2.0), (0.0, 12.0, 2.0), (0, 0), shade(robe, 0.72), pattern="boot")])
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[upper_body, right_leg, left_leg])]


def make_illager_bones(variant: str) -> list[BoneSpec]:
    """Builds clean-room Pillager, Vindicator, Evoker, or Illusioner with BOTH crossed arms and dual open arms."""
    skin: RGBA = (146, 152, 150, 255)
    brow: RGBA = (44, 48, 52, 255)

    if variant == "pillager":
        robe = (106, 46, 52, 255)
        trim = (84, 88, 96, 255)
        eye = (66, 134, 146, 255)
    elif variant == "vindicator":
        robe = (54, 68, 80, 255)
        trim = (112, 138, 150, 255)
        eye = (68, 128, 156, 255)
    elif variant == "illusioner":
        robe = (38, 68, 132, 255)
        trim = (232, 192, 74, 255)
        eye = (82, 186, 236, 255)
    else:  # evoker
        robe = (36, 36, 44, 255)
        trim = (228, 186, 68, 255)
        eye = (54, 158, 96, 255)

    head_cubes = [CubeSpec("head", (-4.0, 24.0, -4.0), (4.0, 34.0, 4.0), (0, 0), skin, pattern="face_illager")]
    if variant == "evoker":
        head_cubes.extend([
            CubeSpec("circlet", (-4.3, 30.8, -4.3), (4.3, 32.3, 4.3), (0, 0), trim, accent=(74, 196, 114, 255), pattern="metal"),
            CubeSpec("circlet_gem", (-0.9, 30.6, -4.65), (0.9, 32.5, -4.15), (0, 0), (54, 188, 102, 255), pattern="metal"),
        ])
    elif variant == "illusioner":
        # Sculpted open arcane sorcerer hood framing the stern Illusioner face
        head_cubes.extend([
            CubeSpec("hood_top", (-4.75, 31.0, -4.3), (4.75, 35.0, 5.0), (0, 0), shade(robe, 0.92), accent=trim, pattern="shaded"),
            CubeSpec("hood_back", (-4.75, 24.4, 2.3), (4.75, 31.2, 5.1), (0, 0), shade(robe, 0.86), accent=trim, pattern="woven"),
            CubeSpec("hood_side_r", (3.85, 24.4, -3.4), (4.85, 31.2, 2.7), (0, 0), shade(robe, 0.90), accent=trim, pattern="shaded"),
            CubeSpec("hood_side_l", (-4.85, 24.4, -3.4), (-3.85, 31.2, 2.7), (0, 0), shade(robe, 0.90), accent=trim, pattern="shaded"),
            CubeSpec("hood_brow", (-4.9, 30.8, -4.85), (4.9, 32.3, -3.5), (0, 0), shade(robe, 0.94), accent=trim, pattern="stripe"),
            CubeSpec("hood_peak", (-2.6, 33.4, 4.4), (2.6, 36.2, 7.6), (0, 0), shade(robe, 0.84), accent=trim, rotation=(-22.0, 0.0, 0.0), origin=(0.0, 34.4, 4.6), pattern="woven"),
        ])

    head = BoneSpec(
        "head",
        origin=(0.0, 24.0, 0.0),
        cubes=head_cubes,
        children=[
            BoneSpec("nose", origin=(0.0, 26.0, -4.0), cubes=[CubeSpec("nose", (-1.0, 23.0, -6.0), (1.0, 27.0, -4.0), (0, 0), shade(skin, 0.94), pattern="nose")]),
            BoneSpec("right_eyelid", origin=(2.0, 29.0, -4.08), cubes=[CubeSpec("eyelid_r", (1.0, 27.0, -4.22), (3.0, 29.0, -4.02), (0, 0), shade(skin, 0.88), pattern="eyelid")]),
            BoneSpec("left_eyelid", origin=(-2.0, 29.0, -4.08), cubes=[CubeSpec("eyelid_l", (-3.0, 27.0, -4.22), (-1.0, 29.0, -4.02), (0, 0), shade(skin, 0.88), pattern="eyelid")]),
            BoneSpec("right_pupil", origin=(2.0, 28.0, -4.05), cubes=[CubeSpec("pupil_r", (1.5, 27.3, -4.16), (2.5, 28.7, -4.01), (0, 0), eye, pattern="pupil")]),
            BoneSpec("left_pupil", origin=(-2.0, 28.0, -4.05), cubes=[CubeSpec("pupil_l", (-2.5, 27.3, -4.16), (-1.5, 28.7, -4.01), (0, 0), eye, pattern="pupil")]),
            BoneSpec("right_eyebrow", origin=(2.0, 29.6, -4.18), cubes=[CubeSpec("brow_r", (0.6, 29.1, -4.55), (3.6, 30.3, -4.0), (0, 0), brow, pattern="brow")]),
            BoneSpec("left_eyebrow", origin=(-2.0, 29.6, -4.18), cubes=[CubeSpec("brow_l", (-3.6, 29.1, -4.55), (-0.6, 30.3, -4.0), (0, 0), brow, pattern="brow")]),
        ],
    )

    body_cubes = [
        CubeSpec("torso", (-4.0, 12.0, -3.0), (4.0, 24.0, 3.0), (0, 0), robe, accent=trim, pattern="robe"),
        CubeSpec("robe_hem", (-4.0, 6.0, -3.0), (4.0, 12.0, 3.0), (0, 0), shade(robe, 0.90), accent=trim, inflate=0.25, pattern="robe"),
    ]
    body_children: list[BoneSpec] = []

    if variant == "pillager":
        body_cubes.extend([
            CubeSpec("raider_pauldron_r", (3.6, 21.0, -3.4), (7.0, 24.4, 3.4), (0, 0), (96, 102, 110, 255), pattern="metal"),
            CubeSpec("raider_pauldron_l", (-7.0, 21.0, -3.4), (-3.6, 24.4, 3.4), (0, 0), (96, 102, 110, 255), pattern="metal"),
            CubeSpec("baldric_belt", (-4.4, 12.0, -3.4), (4.4, 14.0, 3.4), (0, 0), (74, 52, 38, 255), accent=(182, 186, 194, 255), pattern="leather"),
            CubeSpec("raider_collar", (-4.6, 22.0, -3.3), (4.6, 24.4, 3.7), (0, 0), (62, 66, 74, 255), accent=(148, 60, 64, 255), pattern="woven"),
        ])
        body_children.append(
            BoneSpec(
                "backpack",
                origin=(0.0, 18.0, 4.2),
                cubes=[
                    CubeSpec("bolt_quiver", (-2.2, 12.6, 3.0), (2.2, 22.4, 5.8), (0, 0), (94, 64, 42, 255), accent=(180, 184, 192, 255), rotation=(0.0, 0.0, -20.0), origin=(0.0, 17.5, 4.4), pattern="leather"),
                    CubeSpec("bolt_1", (-1.1, 22.2, 3.6), (-0.2, 24.8, 4.5), (0, 0), (196, 200, 206, 255), rotation=(0.0, 0.0, -20.0), origin=(0.0, 17.5, 4.4), pattern="metal"),
                    CubeSpec("bolt_2", (0.3, 22.2, 4.1), (1.2, 25.0, 5.0), (0, 0), (196, 200, 206, 255), rotation=(0.0, 0.0, -20.0), origin=(0.0, 17.5, 4.4), pattern="metal"),
                ],
            )
        )
    elif variant == "vindicator":
        body_cubes.extend([
            CubeSpec("coat_collar", (-4.8, 21.8, -3.4), (4.8, 24.8, 3.8), (0, 0), (44, 56, 68, 255), accent=(156, 50, 54, 255), pattern="woven"),
            CubeSpec("shoulder_r", (3.8, 21.4, -3.3), (6.6, 24.4, 3.3), (0, 0), (84, 92, 102, 255), pattern="metal"),
            CubeSpec("shoulder_l", (-6.6, 21.4, -3.3), (-3.8, 24.4, 3.3), (0, 0), (84, 92, 102, 255), pattern="metal"),
            CubeSpec("war_belt", (-4.4, 11.8, -3.45), (4.4, 13.8, 3.45), (0, 0), (72, 48, 36, 255), accent=(196, 168, 86, 255), pattern="leather"),
        ])
        body_children.extend([
            BoneSpec("cloak", origin=(0.0, 22.8, 3.1), cubes=[CubeSpec("coat_tails", (-4.5, 5.4, 2.9), (4.5, 23.0, 3.9), (0, 0), (46, 58, 70, 255), accent=(118, 144, 156, 255), pattern="woven")]),
            BoneSpec("pouch", origin=(-4.2, 13.0, 0.0), cubes=[CubeSpec("hip_satchel", (-5.4, 9.6, -1.5), (-3.8, 13.4, 1.5), (0, 0), (86, 58, 40, 255), accent=(178, 184, 192, 255), pattern="leather")]),
        ])
    elif variant == "illusioner":
        body_cubes.extend([
            CubeSpec("arcane_cowl", (-5.0, 21.6, -3.5), (5.0, 24.4, 3.8), (0, 0), shade(robe, 0.88), accent=trim, pattern="woven"),
            CubeSpec("sapphire_stole", (-2.5, 8.8, -3.45), (2.5, 23.6, -2.95), (0, 0), (52, 92, 164, 255), accent=trim, pattern="woven"),
        ])
        body_children.extend([
            BoneSpec("cloak", origin=(0.0, 23.0, 3.2), cubes=[CubeSpec("illusioner_cloak", (-4.7, 5.2, 3.0), (4.7, 23.2, 4.1), (0, 0), shade(robe, 0.84), accent=trim, pattern="woven")]),
            BoneSpec(
                "backpack",
                origin=(0.0, 18.0, 4.5),
                cubes=[
                    CubeSpec("bow_quiver", (-2.0, 12.6, 3.6), (2.0, 22.0, 6.2), (0, 0), (88, 60, 44, 255), accent=trim, rotation=(0.0, 0.0, -22.0), origin=(0.0, 17.5, 4.9), pattern="leather"),
                    CubeSpec("fletch_1", (-1.1, 21.8, 4.1), (-0.2, 24.8, 5.0), (0, 0), (218, 242, 255, 255), accent=(72, 172, 244, 255), rotation=(0.0, 0.0, -22.0), origin=(0.0, 17.5, 4.9), pattern="stripe"),
                    CubeSpec("fletch_2", (0.2, 21.8, 4.6), (1.1, 25.0, 5.5), (0, 0), (218, 242, 255, 255), accent=(232, 192, 74, 255), rotation=(0.0, 0.0, -22.0), origin=(0.0, 17.5, 4.9), pattern="stripe"),
                ],
            ),
            BoneSpec(
                "emissive_runes",
                origin=(0.0, 21.8, -3.65),
                emissive=True,
                cubes=[
                    CubeSpec("rune_chest", (-1.1, 20.8, -4.0), (1.1, 22.8, -3.35), (0, 0), (0, 0, 0, 0), emissive_color=(110, 228, 255, 255)),
                    CubeSpec("rune_hem", (-1.0, 10.2, -3.85), (1.0, 11.8, -3.3), (0, 0), (0, 0, 0, 0), emissive_color=(110, 228, 255, 255)),
                ],
            ),
        ])
    else:  # evoker
        body_cubes.extend([
            CubeSpec("sorcerer_collar_back", (-5.0, 22.4, 2.0), (5.0, 28.4, 4.2), (0, 0), (34, 34, 44, 255), accent=trim, pattern="woven"),
            CubeSpec("sorcerer_collar_r", (3.9, 22.4, -2.0), (5.1, 26.6, 2.8), (0, 0), (34, 34, 44, 255), accent=trim, pattern="woven"),
            CubeSpec("sorcerer_collar_l", (-5.1, 22.4, -2.0), (-3.9, 26.6, 2.8), (0, 0), (34, 34, 44, 255), accent=trim, pattern="woven"),
            CubeSpec("gold_stole", (-2.6, 8.6, -3.45), (2.6, 23.8, -2.95), (0, 0), (44, 42, 54, 255), accent=trim, pattern="woven"),
        ])
        body_children.extend([
            BoneSpec("cloak", origin=(0.0, 23.0, 3.2), cubes=[CubeSpec("evoker_cloak", (-4.7, 5.2, 3.0), (4.7, 23.2, 4.1), (0, 0), (32, 32, 42, 255), accent=trim, pattern="woven")]),
            BoneSpec(
                "emissive_runes",
                origin=(0.0, 21.8, -3.65),
                emissive=True,
                cubes=[
                    CubeSpec("rune_chest", (-1.1, 20.8, -4.0), (1.1, 22.8, -3.35), (0, 0), (0, 0, 0, 0), emissive_color=(102, 252, 168, 255)),
                    CubeSpec("rune_hem", (-1.0, 10.2, -3.85), (1.0, 11.8, -3.3), (0, 0), (0, 0, 0, 0), emissive_color=(244, 214, 96, 255)),
                ],
            ),
        ])

    body = BoneSpec("body", origin=(0.0, 12.0, 0.0), cubes=body_cubes, children=body_children)

    arms_crossed = BoneSpec(
        "arms",
        origin=(0.0, 21.0, -1.0),
        rotation=(43.0, 0.0, 0.0),
        cubes=[
            CubeSpec("sleeve_r", (4.0, 14.0, -3.0), (8.0, 22.0, 1.0), (0, 0), robe, accent=trim, pattern="sleeve"),
            CubeSpec("sleeve_l", (-8.0, 14.0, -3.0), (-4.0, 22.0, 1.0), (0, 0), robe, accent=trim, pattern="sleeve"),
            CubeSpec("forearms", (-4.0, 14.0, -3.0), (4.0, 18.0, 1.0), (0, 0), shade(robe, 0.90), accent=trim, pattern="sleeve"),
        ],
    )
    right_arm_children: list[BoneSpec] = []
    left_arm_children: list[BoneSpec] = []
    if variant in ("evoker", "illusioner"):
        cuff_col = (110, 228, 255, 255) if variant == "illusioner" else (102, 252, 168, 255)
        right_arm_children.append(
            BoneSpec("emissive_cuff_r", origin=(6.0, 13.5, 0.0), emissive=True, cubes=[CubeSpec("cuff_glow_r", (3.85, 13.0, -2.15), (8.15, 14.6, 2.15), (0, 0), (0, 0, 0, 0), emissive_color=cuff_col)])
        )
        left_arm_children.append(
            BoneSpec("emissive_cuff_l", origin=(-6.0, 13.5, 0.0), emissive=True, cubes=[CubeSpec("cuff_glow_l", (-8.15, 13.0, -2.15), (-3.85, 14.6, 2.15), (0, 0), (0, 0, 0, 0), emissive_color=cuff_col)])
        )

    right_arm = BoneSpec(
        "right_arm",
        origin=(5.0, 22.0, 0.0),
        cubes=[CubeSpec("arm_r", (4.0, 12.0, -2.0), (8.0, 24.0, 2.0), (0, 0), robe, accent=trim, pattern="sleeve")],
        children=right_arm_children,
    )
    left_arm = BoneSpec(
        "left_arm",
        origin=(-5.0, 22.0, 0.0),
        cubes=[CubeSpec("arm_l", (-8.0, 12.0, -2.0), (-4.0, 24.0, 2.0), (0, 0), robe, accent=trim, pattern="sleeve")],
        children=left_arm_children,
    )

    upper_body = BoneSpec("upper_body", origin=(0.0, 12.0, 0.0), children=[body, head, arms_crossed, right_arm, left_arm])
    right_leg = BoneSpec("right_leg", origin=(2.0, 12.0, 0.0), cubes=[CubeSpec("leg_r", (0.0, 0.0, -2.0), (4.0, 12.0, 2.0), (0, 0), shade(robe, 0.74), pattern="boot")])
    left_leg = BoneSpec("left_leg", origin=(-2.0, 12.0, 0.0), cubes=[CubeSpec("leg_l", (-4.0, 0.0, -2.0), (0.0, 12.0, 2.0), (0, 0), shade(robe, 0.74), pattern="boot")])
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[upper_body, right_leg, left_leg])]


def make_snow_golem_bones(
    snow_col: RGBA = (238, 244, 250, 255),
    scarf_col: RGBA = (196, 52, 52, 255),
    scarf_trim: RGBA = (244, 238, 224, 255),
    pumpkin_col: RGBA = (218, 124, 34, 255),
    pumpkin_glow: RGBA = (255, 206, 86, 255),
) -> list[BoneSpec]:
    twig: RGBA = (112, 76, 46, 255)
    coal: RGBA = (44, 42, 48, 255)

    pumpkin_head = BoneSpec(
        "pumpkin_head",
        origin=(0.0, 21.0, 0.0),
        cubes=[
            CubeSpec("pumpkin_shell", (-5.0, 20.6, -5.0), (5.0, 30.6, 5.0), (0, 0), pumpkin_col, pattern="pumpkin"),
            CubeSpec("pumpkin_stem", (-1.0, 30.4, -1.0), (1.0, 32.8, 1.0), (0, 0), (74, 118, 52, 255), rotation=(-14.0, 0.0, 12.0), origin=(0.0, 30.4, 0.0), pattern="leaf"),
        ],
        children=[
            BoneSpec(
                "emissive_pumpkin",
                origin=(0.0, 25.6, -5.06),
                emissive=True,
                cubes=[
                    CubeSpec("jack_eye_r", (1.2, 26.0, -5.18), (3.0, 27.6, -4.96), (0, 0), (0, 0, 0, 0), emissive_color=pumpkin_glow),
                    CubeSpec("jack_eye_l", (-3.0, 26.0, -5.18), (-1.2, 27.6, -4.96), (0, 0), (0, 0, 0, 0), emissive_color=pumpkin_glow),
                    CubeSpec("jack_mouth", (-2.6, 22.8, -5.18), (2.6, 24.2, -4.96), (0, 0), (0, 0, 0, 0), emissive_color=pumpkin_glow),
                ],
            )
        ],
    )

    head = BoneSpec(
        "head",
        origin=(0.0, 21.0, 0.0),
        cubes=[CubeSpec("snow_head", (-4.0, 21.0, -4.0), (4.0, 29.0, 4.0), (0, 0), snow_col, pattern="face_snowman")],
        children=[
            BoneSpec("nose", origin=(0.0, 24.8, -4.0), cubes=[CubeSpec("carrot_nose", (-0.8, 24.0, -6.8), (0.8, 25.6, -4.0), (0, 0), (236, 124, 34, 255), accent=(196, 86, 20, 255), pattern="stripe")]),
            BoneSpec("right_eyelid", origin=(1.9, 26.8, -4.08), cubes=[CubeSpec("eyelid_r", (1.1, 25.4, -4.22), (2.7, 26.8, -4.02), (0, 0), shade(snow_col, 0.94), pattern="eyelid")]),
            BoneSpec("left_eyelid", origin=(-1.9, 26.8, -4.08), cubes=[CubeSpec("eyelid_l", (-2.7, 25.4, -4.22), (-1.1, 26.8, -4.02), (0, 0), shade(snow_col, 0.94), pattern="eyelid")]),
            BoneSpec("right_pupil", origin=(1.9, 26.1, -4.05), cubes=[CubeSpec("pupil_r", (1.3, 25.5, -4.16), (2.5, 26.7, -4.01), (0, 0), coal, pattern="pupil")]),
            BoneSpec("left_pupil", origin=(-1.9, 26.1, -4.05), cubes=[CubeSpec("pupil_l", (-2.5, 25.5, -4.16), (-1.3, 26.7, -4.01), (0, 0), coal, pattern="pupil")]),
            BoneSpec("right_eyebrow", origin=(1.9, 27.3, -4.14), cubes=[CubeSpec("brow_r", (1.0, 27.0, -4.38), (2.9, 27.7, -4.0), (0, 0), twig, pattern="wood")]),
            BoneSpec("left_eyebrow", origin=(-1.9, 27.3, -4.14), cubes=[CubeSpec("brow_l", (-2.9, 27.0, -4.38), (-1.0, 27.7, -4.0), (0, 0), twig, pattern="wood")]),
            pumpkin_head,
        ],
    )

    scarf = BoneSpec(
        "scarf",
        origin=(0.0, 20.6, 0.0),
        cubes=[
            CubeSpec("scarf_wrap", (-5.3, 19.4, -5.3), (5.3, 21.6, 5.3), (0, 0), scarf_col, accent=scarf_trim, pattern="woven"),
        ],
        children=[
            BoneSpec(
                "scarf_tail",
                origin=(2.4, 20.0, -5.3),
                cubes=[CubeSpec("scarf_end", (1.2, 13.6, -6.1), (3.6, 20.2, -5.0), (0, 0), scarf_col, accent=scarf_trim, rotation=(-8.0, 0.0, 6.0), origin=(2.4, 20.0, -5.4), pattern="woven")],
            )
        ],
    )

    right_arm = BoneSpec(
        "right_arm",
        origin=(5.0, 19.0, 0.0),
        rotation=(0.0, 0.0, -24.0),
        cubes=[
            CubeSpec("twig_r", (4.8, 18.1, -0.9), (15.0, 19.8, 0.9), (0, 0), twig, accent=shade(twig, 0.78), pattern="wood"),
            CubeSpec("twig_fork_r", (10.8, 19.0, -0.6), (14.4, 20.1, 0.6), (0, 0), shade(twig, 1.08), rotation=(0.0, 0.0, 32.0), origin=(11.0, 19.2, 0.0), pattern="wood"),
        ],
    )
    left_arm = BoneSpec(
        "left_arm",
        origin=(-5.0, 19.0, 0.0),
        rotation=(0.0, 0.0, 24.0),
        cubes=[
            CubeSpec("twig_l", (-15.0, 18.1, -0.9), (-4.8, 19.8, 0.9), (0, 0), twig, accent=shade(twig, 0.78), pattern="wood"),
            CubeSpec("twig_fork_l", (-14.4, 19.0, -0.6), (-10.8, 20.1, 0.6), (0, 0), shade(twig, 1.08), rotation=(0.0, 0.0, -32.0), origin=(-11.0, 19.2, 0.0), pattern="wood"),
        ],
    )

    upper_body = BoneSpec(
        "upper_body",
        origin=(0.0, 11.5, 0.0),
        cubes=[
            CubeSpec("snow_chest", (-5.0, 11.0, -5.0), (5.0, 21.0, 5.0), (0, 0), snow_col, pattern="snow"),
            CubeSpec("coal_btn_1", (-0.8, 17.0, -5.5), (0.8, 18.6, -4.8), (0, 0), coal, pattern="metal"),
            CubeSpec("coal_btn_2", (-0.8, 14.4, -5.5), (0.8, 16.0, -4.8), (0, 0), coal, pattern="metal"),
            CubeSpec("coal_btn_3", (-0.8, 11.8, -5.5), (0.8, 13.4, -4.8), (0, 0), coal, pattern="metal"),
        ],
        children=[head, scarf, right_arm, left_arm],
    )
    lower_body = BoneSpec(
        "lower_body",
        origin=(0.0, 0.0, 0.0),
        cubes=[CubeSpec("snow_base", (-6.0, 0.0, -6.0), (6.0, 12.0, 6.0), (0, 0), shade(snow_col, 0.96), pattern="snow")],
        children=[upper_body],
    )
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[lower_body])]


# ---------------------------------------------------------------------------
# 8. V3 MOBS: RAVAGER, VEX, ALLAY (+ ILLUSIONER ABOVE)
# ---------------------------------------------------------------------------

def make_ravager_bones(
    hide: RGBA = (98, 98, 102, 255),
    armor: RGBA = (68, 72, 78, 255),
    saddle_col: RGBA = (128, 42, 46, 255),
    brass: RGBA = (214, 174, 72, 255),
    horn_col: RGBA = (212, 202, 178, 255),
    eye_glow: RGBA = (255, 132, 54, 255),
) -> list[BoneSpec]:
    mouth = BoneSpec(
        "mouth",
        origin=(0.0, 19.5, -20.0),
        cubes=[
            CubeSpec("jaw", (-7.6, 15.2, -31.2), (7.6, 19.8, -18.0), (0, 0), shade(hide, 0.84), pattern="metal"),
            CubeSpec("tusk_r", (4.6, 19.2, -31.8), (6.8, 23.0, -29.6), (0, 0), horn_col, accent=armor, rotation=(-14.0, 0.0, -8.0), origin=(5.7, 19.4, -30.7), pattern="horn"),
            CubeSpec("tusk_l", (-6.8, 19.2, -31.8), (-4.6, 23.0, -29.6), (0, 0), horn_col, accent=armor, rotation=(-14.0, 0.0, 8.0), origin=(-5.7, 19.4, -30.7), pattern="horn"),
        ],
    )

    head = BoneSpec(
        "head",
        origin=(0.0, 24.0, -19.0),
        cubes=[
            CubeSpec("skull", (-8.0, 19.4, -31.0), (8.0, 33.4, -17.0), (0, 0), hide, pattern="face_ravager"),
            CubeSpec("helm_crown", (-8.4, 29.2, -31.5), (8.4, 34.0, -16.6), (0, 0), armor, pattern="metal"),
            CubeSpec("helm_brow", (-8.6, 27.6, -32.0), (8.6, 29.6, -29.4), (0, 0), shade(armor, 0.90), pattern="metal"),
            CubeSpec("nose", (-2.2, 18.2, -34.4), (2.2, 24.2, -30.6), (0, 0), shade(hide, 0.92), pattern="nose"),
            CubeSpec("nose_ring", (-2.7, 16.4, -34.8), (2.7, 18.4, -33.2), (0, 0), brass, pattern="metal"),
        ],
        children=[
            mouth,
            BoneSpec(
                "horn_right",
                origin=(8.2, 28.4, -23.5),
                rotation=(46.0, 0.0, -14.0),
                cubes=[
                    CubeSpec("horn_r_base", (7.6, 27.2, -25.4), (11.2, 35.4, -21.6), (0, 0), horn_col, accent=armor, pattern="horn"),
                    CubeSpec("horn_r_tip", (8.1, 34.8, -24.8), (10.7, 39.8, -22.2), (0, 0), shade(horn_col, 0.86), accent=armor, rotation=(-26.0, 0.0, 8.0), origin=(9.4, 35.0, -23.5), pattern="horn"),
                ],
            ),
            BoneSpec(
                "horn_left",
                origin=(-8.2, 28.4, -23.5),
                rotation=(46.0, 0.0, 14.0),
                cubes=[
                    CubeSpec("horn_l_base", (-11.2, 27.2, -25.4), (-7.6, 35.4, -21.6), (0, 0), horn_col, accent=armor, pattern="horn"),
                    CubeSpec("horn_l_tip", (-10.7, 34.8, -24.8), (-8.1, 39.8, -22.2), (0, 0), shade(horn_col, 0.86), accent=armor, rotation=(-26.0, 0.0, -8.0), origin=(-9.4, 35.0, -23.5), pattern="horn"),
                ],
            ),
            BoneSpec("right_eyelid", origin=(4.6, 27.4, -31.10), cubes=[CubeSpec("eyelid_r", (3.0, 25.4, -31.28), (6.2, 27.4, -31.02), (0, 0), armor, pattern="eyelid")]),
            BoneSpec("left_eyelid", origin=(-4.6, 27.4, -31.10), cubes=[CubeSpec("eyelid_l", (-6.2, 25.4, -31.28), (-3.0, 27.4, -31.02), (0, 0), armor, pattern="eyelid")]),
            BoneSpec("right_pupil", origin=(4.6, 26.4, -31.06), cubes=[CubeSpec("pupil_r", (3.8, 25.7, -31.20), (5.4, 27.1, -31.01), (0, 0), (196, 58, 38, 255), pattern="pupil")]),
            BoneSpec("left_pupil", origin=(-4.6, 26.4, -31.06), cubes=[CubeSpec("pupil_l", (-5.4, 25.7, -31.20), (-3.8, 27.1, -31.01), (0, 0), (196, 58, 38, 255), pattern="pupil")]),
            BoneSpec("right_eyebrow", origin=(4.6, 28.0, -31.28), cubes=[CubeSpec("brow_r", (2.6, 27.4, -32.2), (6.8, 29.0, -30.9), (0, 0), armor, pattern="metal")]),
            BoneSpec("left_eyebrow", origin=(-4.6, 28.0, -31.28), cubes=[CubeSpec("brow_l", (-6.8, 27.4, -32.2), (-2.6, 29.0, -30.9), (0, 0), armor, pattern="metal")]),
            BoneSpec(
                "emissive_eyes",
                origin=(0.0, 26.4, -31.12),
                emissive=True,
                cubes=[
                    CubeSpec("emissive_eye_r", (3.6, 25.7, -31.24), (5.6, 27.1, -31.05), (0, 0), (0, 0, 0, 0), emissive_color=eye_glow),
                    CubeSpec("emissive_eye_l", (-5.6, 25.7, -31.24), (-3.6, 27.1, -31.05), (0, 0), (0, 0, 0, 0), emissive_color=eye_glow),
                ],
            ),
        ],
    )

    neck = BoneSpec(
        "neck",
        origin=(0.0, 24.0, -12.0),
        cubes=[
            CubeSpec("neck_col", (-5.5, 20.0, -21.0), (5.5, 29.2, -11.0), (0, 0), shade(hide, 0.90), pattern="golem_plate"),
            CubeSpec("neck_collar", (-6.2, 20.8, -16.4), (6.2, 29.8, -12.2), (0, 0), armor, accent=brass, pattern="metal"),
        ],
        children=[head],
    )

    tail = BoneSpec("tail", origin=(0.0, 22.0, 14.0), cubes=[CubeSpec("tail_stub", (-1.8, 17.0, 13.5), (1.8, 23.0, 17.5), (0, 0), shade(hide, 0.84), pattern="fur")])

    body = BoneSpec(
        "body",
        origin=(0.0, 18.0, 0.0),
        cubes=[
            CubeSpec("torso_front", (-9.0, 17.0, -14.0), (9.0, 32.0, 2.0), (0, 0), hide, pattern="golem_plate"),
            CubeSpec("torso_back", (-7.5, 16.0, 2.0), (7.5, 29.0, 14.0), (0, 0), shade(hide, 0.92), accent=armor, pattern="leather"),
            CubeSpec("saddle", (-9.4, 29.6, -11.0), (9.4, 33.4, 3.0), (0, 0), saddle_col, accent=brass, pattern="woven"),
            CubeSpec("pauldron_r", (8.2, 22.4, -12.6), (11.2, 31.4, -1.6), (0, 0), armor, pattern="metal"),
            CubeSpec("pauldron_l", (-11.2, 22.4, -12.6), (-8.2, 31.4, -1.6), (0, 0), armor, pattern="metal"),
        ],
        children=[neck, tail],
    )

    legs = [
        BoneSpec(
            "right_front_leg",
            origin=(6.5, 18.0, -8.5),
            cubes=[
                CubeSpec("leg_rf", (3.5, 0.0, -11.5), (9.5, 18.5, -5.5), (0, 0), hide, pattern="hoof"),
                CubeSpec("greave_rf", (3.1, 4.0, -11.9), (9.9, 12.2, -5.1), (0, 0), armor, pattern="metal"),
            ],
        ),
        BoneSpec(
            "left_front_leg",
            origin=(-6.5, 18.0, -8.5),
            cubes=[
                CubeSpec("leg_lf", (-9.5, 0.0, -11.5), (-3.5, 18.5, -5.5), (0, 0), hide, pattern="hoof"),
                CubeSpec("greave_lf", (-9.9, 4.0, -11.9), (-3.1, 12.2, -5.1), (0, 0), armor, pattern="metal"),
            ],
        ),
        BoneSpec(
            "right_hind_leg",
            origin=(5.5, 17.0, 8.5),
            cubes=[
                CubeSpec("leg_rh", (2.5, 0.0, 5.5), (8.5, 17.5, 11.5), (0, 0), shade(hide, 0.94), pattern="hoof"),
                CubeSpec("greave_rh", (2.1, 3.8, 5.1), (8.9, 11.0, 11.9), (0, 0), armor, pattern="metal"),
            ],
        ),
        BoneSpec(
            "left_hind_leg",
            origin=(-5.5, 17.0, 8.5),
            cubes=[
                CubeSpec("leg_lh", (-8.5, 0.0, 5.5), (-2.5, 17.5, 11.5), (0, 0), shade(hide, 0.94), pattern="hoof"),
                CubeSpec("greave_lh", (-8.9, 3.8, 5.1), (-2.1, 11.0, 11.9), (0, 0), armor, pattern="metal"),
            ],
        ),
    ]
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[body, *legs])]


def make_vex_bones(
    skin: RGBA = (124, 138, 152, 255),
    tunic: RGBA = (66, 78, 96, 255),
    wing_col: RGBA = (138, 158, 178, 255),
    eye_col: RGBA = (118, 224, 248, 255),
) -> list[BoneSpec]:
    head = BoneSpec(
        "head",
        origin=(0.0, 9.5, 0.0),
        cubes=[CubeSpec("head", (-2.8, 9.5, -2.8), (2.8, 15.1, 2.8), (0, 0), skin, pattern="face_vex")],
        children=[
            BoneSpec("right_eyelid", origin=(1.4, 13.0, -2.88), cubes=[CubeSpec("eyelid_r", (0.6, 11.4, -3.02), (2.2, 13.0, -2.82), (0, 0), shade(skin, 0.86), pattern="eyelid")]),
            BoneSpec("left_eyelid", origin=(-1.4, 13.0, -2.88), cubes=[CubeSpec("eyelid_l", (-2.2, 11.4, -3.02), (-0.6, 13.0, -2.82), (0, 0), shade(skin, 0.86), pattern="eyelid")]),
            BoneSpec("right_pupil", origin=(1.4, 12.2, -2.85), cubes=[CubeSpec("pupil_r", (0.9, 11.6, -2.96), (1.9, 12.8, -2.81), (0, 0), eye_col, pattern="pupil")]),
            BoneSpec("left_pupil", origin=(-1.4, 12.2, -2.85), cubes=[CubeSpec("pupil_l", (-1.9, 11.6, -2.96), (-0.9, 12.8, -2.81), (0, 0), eye_col, pattern="pupil")]),
            BoneSpec("right_eyebrow", origin=(1.4, 13.5, -2.94), cubes=[CubeSpec("brow_r", (0.4, 13.2, -3.18), (2.5, 13.9, -2.82), (0, 0), (42, 48, 58, 255), pattern="brow")]),
            BoneSpec("left_eyebrow", origin=(-1.4, 13.5, -2.94), cubes=[CubeSpec("brow_l", (-2.5, 13.2, -3.18), (-0.4, 13.9, -2.82), (0, 0), (42, 48, 58, 255), pattern="brow")]),
            BoneSpec(
                "emissive_eyes",
                origin=(0.0, 12.2, -2.90),
                emissive=True,
                cubes=[
                    CubeSpec("emissive_eye_r", (0.8, 11.6, -3.00), (2.0, 12.8, -2.84), (0, 0), (0, 0, 0, 0), emissive_color=eye_col),
                    CubeSpec("emissive_eye_l", (-2.0, 11.6, -3.00), (-0.8, 12.8, -2.84), (0, 0), (0, 0, 0, 0), emissive_color=eye_col),
                ],
            ),
        ],
    )

    right_wing = BoneSpec(
        "right_wing",
        origin=(1.0, 8.8, 1.5),
        rotation=(0.0, -28.0, 10.0),
        cubes=[
            CubeSpec("wing_r", (1.0, 6.8, 1.4), (8.6, 10.6, 2.0), (0, 0), wing_col, accent=eye_col, pattern="wing"),
            CubeSpec("wing_r_low", (1.0, 4.4, 1.45), (6.0, 7.0, 1.95), (0, 0), shade(wing_col, 0.86), accent=eye_col, pattern="wing"),
        ],
    )
    left_wing = BoneSpec(
        "left_wing",
        origin=(-1.0, 8.8, 1.5),
        rotation=(0.0, 28.0, -10.0),
        cubes=[
            CubeSpec("wing_l", (-8.6, 6.8, 1.4), (-1.0, 10.6, 2.0), (0, 0), wing_col, accent=eye_col, pattern="wing"),
            CubeSpec("wing_l_low", (-6.0, 4.4, 1.45), (-1.0, 7.0, 1.95), (0, 0), shade(wing_col, 0.86), accent=eye_col, pattern="wing"),
        ],
    )
    right_arm = BoneSpec("right_arm", origin=(2.4, 9.0, 0.0), cubes=[CubeSpec("arm_r", (2.0, 4.6, -0.8), (3.6, 9.4, 0.8), (0, 0), skin, accent=tunic, pattern="sleeve")])
    left_arm = BoneSpec("left_arm", origin=(-2.4, 9.0, 0.0), cubes=[CubeSpec("arm_l", (-3.6, 4.6, -0.8), (-2.0, 9.4, 0.8), (0, 0), skin, accent=tunic, pattern="sleeve")])

    body = BoneSpec(
        "body",
        origin=(0.0, 6.0, 0.0),
        cubes=[
            CubeSpec("torso", (-2.2, 4.6, -1.5), (2.2, 9.6, 1.5), (0, 0), tunic, accent=wing_col, pattern="woven"),
            CubeSpec("spirit_tail", (-1.8, 2.0, -1.15), (1.8, 5.0, 1.15), (0, 0), shade(tunic, 0.84), accent=shade(tunic, 0.64), rotation=(14.0, 0.0, 0.0), origin=(0.0, 4.8, 0.0), pattern="stripe"),
        ],
        children=[head, right_arm, left_arm, right_wing, left_wing],
    )
    return [BoneSpec("root", origin=(0.0, 4.0, 0.0), children=[body])]


def make_allay_bones(
    aqua: RGBA = (94, 214, 242, 255),
    deep_aqua: RGBA = (52, 162, 214, 255),
    glow: RGBA = (176, 248, 255, 255),
) -> list[BoneSpec]:
    head = BoneSpec(
        "head",
        origin=(0.0, 9.2, 0.0),
        cubes=[
            CubeSpec("head", (-2.8, 9.2, -2.8), (2.8, 14.8, 2.8), (0, 0), aqua, pattern="face_allay"),
            CubeSpec("hair_crest", (-3.0, 14.2, -2.6), (3.0, 15.6, 3.0), (0, 0), shade(aqua, 1.08), accent=glow, pattern="woven"),
            CubeSpec("hair_wisp", (-1.5, 11.4, 2.6), (1.5, 15.0, 4.4), (0, 0), deep_aqua, accent=glow, rotation=(-18.0, 0.0, 0.0), origin=(0.0, 14.4, 2.8), pattern="wing"),
        ],
        children=[
            BoneSpec("right_eyelid", origin=(1.4, 12.7, -2.88), cubes=[CubeSpec("eyelid_r", (0.6, 11.1, -3.02), (2.2, 12.7, -2.82), (0, 0), shade(aqua, 0.90), pattern="eyelid")]),
            BoneSpec("left_eyelid", origin=(-1.4, 12.7, -2.88), cubes=[CubeSpec("eyelid_l", (-2.2, 11.1, -3.02), (-0.6, 12.7, -2.82), (0, 0), shade(aqua, 0.90), pattern="eyelid")]),
            BoneSpec("right_pupil", origin=(1.4, 11.9, -2.85), cubes=[CubeSpec("pupil_r", (0.9, 11.2, -2.96), (1.9, 12.6, -2.81), (0, 0), (24, 96, 148, 255), pattern="pupil")]),
            BoneSpec("left_pupil", origin=(-1.4, 11.9, -2.85), cubes=[CubeSpec("pupil_l", (-1.9, 11.2, -2.96), (-0.9, 12.6, -2.81), (0, 0), (24, 96, 148, 255), pattern="pupil")]),
            BoneSpec("right_eyebrow", origin=(1.4, 13.2, -2.92), cubes=[CubeSpec("brow_r", (0.6, 13.0, -3.10), (2.2, 13.5, -2.82), (0, 0), deep_aqua, pattern="brow")]),
            BoneSpec("left_eyebrow", origin=(-1.4, 13.2, -2.92), cubes=[CubeSpec("brow_l", (-2.2, 13.0, -3.10), (-0.6, 13.5, -2.82), (0, 0), deep_aqua, pattern="brow")]),
            BoneSpec(
                "emissive_eyes",
                origin=(0.0, 11.9, -2.90),
                emissive=True,
                cubes=[
                    CubeSpec("emissive_eye_r", (0.9, 11.4, -3.00), (1.9, 12.5, -2.84), (0, 0), (0, 0, 0, 0), emissive_color=glow),
                    CubeSpec("emissive_eye_l", (-1.9, 11.4, -3.00), (-0.9, 12.5, -2.84), (0, 0), (0, 0, 0, 0), emissive_color=glow),
                ],
            ),
        ],
    )

    right_wing = BoneSpec(
        "right_wing",
        origin=(1.0, 8.6, 1.4),
        rotation=(0.0, -26.0, 12.0),
        cubes=[
            CubeSpec("wing_r", (1.0, 6.8, 1.3), (8.8, 10.6, 1.9), (0, 0), aqua, accent=glow, pattern="wing"),
            CubeSpec("wing_r_low", (1.0, 4.4, 1.35), (6.2, 7.0, 1.85), (0, 0), deep_aqua, accent=glow, pattern="wing"),
        ],
        children=[
            BoneSpec("emissive_wing_r", origin=(4.8, 9.8, 1.6), emissive=True, cubes=[CubeSpec("wing_glow_r", (2.0, 9.6, 1.25), (8.6, 10.5, 1.95), (0, 0), (0, 0, 0, 0), emissive_color=glow)]),
        ],
    )
    left_wing = BoneSpec(
        "left_wing",
        origin=(-1.0, 8.6, 1.4),
        rotation=(0.0, 26.0, -12.0),
        cubes=[
            CubeSpec("wing_l", (-8.8, 6.8, 1.3), (-1.0, 10.6, 1.9), (0, 0), aqua, accent=glow, pattern="wing"),
            CubeSpec("wing_l_low", (-6.2, 4.4, 1.35), (-1.0, 7.0, 1.85), (0, 0), deep_aqua, accent=glow, pattern="wing"),
        ],
        children=[
            BoneSpec("emissive_wing_l", origin=(-4.8, 9.8, 1.6), emissive=True, cubes=[CubeSpec("wing_glow_l", (-8.6, 9.6, 1.25), (-2.0, 10.5, 1.95), (0, 0), (0, 0, 0, 0), emissive_color=glow)]),
        ],
    )
    right_arm = BoneSpec("right_arm", origin=(2.2, 8.8, 0.0), cubes=[CubeSpec("arm_r", (1.8, 4.8, -0.7), (3.3, 9.1, 0.7), (0, 0), aqua, accent=glow, pattern="sleeve")])
    left_arm = BoneSpec("left_arm", origin=(-2.2, 8.8, 0.0), cubes=[CubeSpec("arm_l", (-3.3, 4.8, -0.7), (-1.8, 9.1, 0.7), (0, 0), aqua, accent=glow, pattern="sleeve")])

    body = BoneSpec(
        "body",
        origin=(0.0, 6.0, 0.0),
        cubes=[
            CubeSpec("torso", (-2.0, 4.6, -1.4), (2.0, 9.3, 1.4), (0, 0), deep_aqua, accent=glow, pattern="woven"),
            CubeSpec("spirit_tail", (-1.6, 2.2, -1.1), (1.6, 4.9, 1.1), (0, 0), shade(deep_aqua, 0.88), accent=glow, rotation=(12.0, 0.0, 0.0), origin=(0.0, 4.7, 0.0), pattern="stripe"),
        ],
        children=[
            head,
            right_arm,
            left_arm,
            right_wing,
            left_wing,
            BoneSpec("emissive_core", origin=(0.0, 7.0, -1.45), emissive=True, cubes=[CubeSpec("heart_gem", (-0.8, 6.2, -1.65), (0.8, 7.8, -1.25), (0, 0), (0, 0, 0, 0), emissive_color=glow)]),
        ],
    )
    return [BoneSpec("root", origin=(0.0, 4.0, 0.0), children=[body])]


# ---------------------------------------------------------------------------
# 8c. V4 MOBS: COPPER GOLEM, VILLAGE CAT (ADULT/BABY + COLLAR/BELL), REGULAR LLAMA
# ---------------------------------------------------------------------------

def make_copper_golem_bones(
    copper: RGBA = (206, 118, 76, 255),
    patina: RGBA = (146, 86, 56, 255),
    trim: RGBA = (164, 96, 62, 255),
    eye_glow: RGBA = (255, 224, 112, 255),
) -> list[BoneSpec]:
    antenna = BoneSpec(
        "antenna",
        origin=(0.0, 16.0, 0.0),
        cubes=[
            CubeSpec("rod_collar", (-1.6, 15.8, -1.6), (1.6, 16.8, 1.6), (0, 0), trim, accent=patina, pattern="metal"),
            CubeSpec("rod_shaft", (-1.0, 16.6, -1.0), (1.0, 20.0, 1.0), (0, 0), shade(copper, 0.96), accent=patina, pattern="copper_plate"),
            CubeSpec("rod_finial", (-2.0, 20.0, -2.0), (2.0, 24.0, 2.0), (0, 0), shade(copper, 1.06), accent=patina, pattern="copper_plate"),
        ],
        children=[
            BoneSpec(
                "emissive_antenna",
                origin=(0.0, 22.0, 0.0),
                emissive=True,
                cubes=[
                    CubeSpec("finial_glow_f", (-1.1, 21.1, -2.18), (1.1, 22.9, -1.96), (0, 0), (0, 0, 0, 0), emissive_color=eye_glow),
                    CubeSpec("finial_glow_b", (-1.1, 21.1, 1.96), (1.1, 22.9, 2.18), (0, 0), (0, 0, 0, 0), emissive_color=eye_glow),
                    CubeSpec("finial_glow_top", (-1.0, 23.95, -1.0), (1.0, 24.22, 1.0), (0, 0), (0, 0, 0, 0), emissive_color=eye_glow),
                ],
            )
        ],
    )

    head_children = [
        antenna,
        BoneSpec("nose", origin=(0.0, 12.8, -5.0), cubes=[CubeSpec("nose_block", (-1.0, 10.0, -6.2), (1.0, 13.0, -4.8), (0, 0), shade(copper, 0.94), accent=patina, pattern="copper_plate")]),
        BoneSpec("right_eyelid", origin=(2.0, 14.1, -5.08), cubes=[CubeSpec("eyelid_r", (1.0, 12.6, -5.24), (3.0, 14.1, -5.02), (0, 0), trim, pattern="eyelid")]),
        BoneSpec("left_eyelid", origin=(-2.0, 14.1, -5.08), cubes=[CubeSpec("eyelid_l", (-3.0, 12.6, -5.24), (-1.0, 14.1, -5.02), (0, 0), trim, pattern="eyelid")]),
        BoneSpec("right_pupil", origin=(2.0, 13.3, -5.05), cubes=[CubeSpec("pupil_r", (1.35, 12.8, -5.18), (2.65, 13.8, -5.01), (0, 0), eye_glow, pattern="pupil")]),
        BoneSpec("left_pupil", origin=(-2.0, 13.3, -5.05), cubes=[CubeSpec("pupil_l", (-2.65, 12.8, -5.18), (-1.35, 13.8, -5.01), (0, 0), eye_glow, pattern="pupil")]),
        BoneSpec("right_eyebrow", origin=(2.0, 14.5, -5.22), cubes=[CubeSpec("brow_r", (0.7, 14.1, -5.58), (3.4, 14.9, -5.02), (0, 0), trim, pattern="metal")]),
        BoneSpec("left_eyebrow", origin=(-2.0, 14.5, -5.22), cubes=[CubeSpec("brow_l", (-3.4, 14.1, -5.58), (-0.7, 14.9, -5.02), (0, 0), trim, pattern="metal")]),
        BoneSpec(
            "emissive_eyes",
            origin=(0.0, 13.3, -5.10),
            emissive=True,
            cubes=[
                CubeSpec("emissive_eye_r", (1.2, 12.8, -5.22), (2.8, 13.8, -5.04), (0, 0), (0, 0, 0, 0), emissive_color=eye_glow),
                CubeSpec("emissive_eye_l", (-2.8, 12.8, -5.22), (-1.2, 13.8, -5.04), (0, 0), (0, 0, 0, 0), emissive_color=eye_glow),
            ],
        ),
    ]

    head = BoneSpec(
        "head",
        origin=(0.0, 11.0, 0.0),
        cubes=[
            CubeSpec("head_box", (-4.0, 11.0, -5.0), (4.0, 16.0, 5.0), (0, 0), copper, accent=patina, pattern="face_copper_golem"),
            CubeSpec("visor_brow", (-4.35, 14.5, -5.45), (4.35, 16.25, -3.4), (0, 0), shade(copper, 0.90), accent=patina, pattern="copper_plate"),
            CubeSpec("ear_bolt_r", (3.9, 12.6, -1.2), (4.7, 14.4, 1.2), (0, 0), trim, pattern="metal"),
            CubeSpec("ear_bolt_l", (-4.7, 12.6, -1.2), (-3.9, 14.4, 1.2), (0, 0), trim, pattern="metal"),
        ],
        children=head_children,
    )

    gear_back = BoneSpec(
        "gear_back",
        origin=(0.0, 8.2, 3.65),
        cubes=[
            CubeSpec("gear_hub", (-1.0, 7.2, 3.3), (1.0, 9.2, 4.1), (0, 0), trim, pattern="metal"),
            CubeSpec("gear_bar_h", (-2.3, 7.7, 3.65), (2.3, 8.7, 4.25), (0, 0), shade(trim, 1.12), pattern="metal"),
            CubeSpec("gear_bar_v", (-0.5, 5.9, 3.65), (0.5, 10.5, 4.25), (0, 0), shade(trim, 1.12), pattern="metal"),
        ],
    )

    right_arm = BoneSpec(
        "right_arm",
        origin=(4.5, 10.5, 0.0),
        cubes=[
            CubeSpec("pauldron_r", (3.6, 8.8, -2.4), (7.4, 11.6, 2.4), (0, 0), trim, accent=patina, pattern="copper_plate"),
            CubeSpec("arm_r", (4.0, 2.0, -2.0), (7.0, 11.0, 2.0), (0, 0), copper, accent=patina, pattern="copper_plate"),
            CubeSpec("cuff_r", (3.8, 2.2, -2.25), (7.2, 4.2, 2.25), (0, 0), trim, pattern="metal"),
        ],
    )
    left_arm = BoneSpec(
        "left_arm",
        origin=(-4.5, 10.5, 0.0),
        cubes=[
            CubeSpec("pauldron_l", (-7.4, 8.8, -2.4), (-3.6, 11.6, 2.4), (0, 0), trim, accent=patina, pattern="copper_plate"),
            CubeSpec("arm_l", (-7.0, 2.0, -2.0), (-4.0, 11.0, 2.0), (0, 0), copper, accent=patina, pattern="copper_plate"),
            CubeSpec("cuff_l", (-7.2, 2.2, -2.25), (-3.8, 4.2, 2.25), (0, 0), trim, pattern="metal"),
        ],
    )

    body = BoneSpec(
        "body",
        origin=(0.0, 5.0, 0.0),
        cubes=[
            CubeSpec("chassis", (-4.0, 5.0, -3.0), (4.0, 11.0, 3.0), (0, 0), copper, accent=patina, pattern="copper_plate"),
            CubeSpec("chest_plate", (-3.0, 6.1, -3.45), (3.0, 10.1, -2.8), (0, 0), shade(copper, 0.92), accent=patina, pattern="copper_plate"),
            CubeSpec("back_vent", (-2.6, 6.2, 2.8), (2.6, 10.0, 3.5), (0, 0), trim, accent=patina, pattern="metal"),
        ],
        children=[head, right_arm, left_arm, gear_back],
    )

    right_leg = BoneSpec(
        "right_leg",
        origin=(2.0, 5.0, 0.0),
        cubes=[
            CubeSpec("leg_r", (0.1, 0.0, -2.0), (4.0, 5.0, 2.0), (0, 0), copper, accent=patina, pattern="copper_plate"),
            CubeSpec("boot_toe_r", (0.3, 0.0, -2.5), (3.8, 1.8, -1.8), (0, 0), trim, pattern="metal"),
        ],
    )
    left_leg = BoneSpec(
        "left_leg",
        origin=(-2.0, 5.0, 0.0),
        cubes=[
            CubeSpec("leg_l", (-4.0, 0.0, -2.0), (-0.1, 5.0, 2.0), (0, 0), copper, accent=patina, pattern="copper_plate"),
            CubeSpec("boot_toe_l", (-3.8, 0.0, -2.5), (-0.3, 1.8, -1.8), (0, 0), trim, pattern="metal"),
        ],
    )
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[body, right_leg, left_leg])]


def make_cat_bones(
    coat: RGBA = (176, 126, 78, 255),
    stripe: RGBA = (106, 70, 42, 255),
    chest: RGBA = (234, 224, 208, 255),
    eye: RGBA = (82, 186, 88, 255),
    nose: RGBA = (218, 146, 146, 255),
    baby: bool = False,
) -> list[BoneSpec]:
    if baby:
        # Adorable chubby village kitten (big head, perky ears, stubby paws, bouncy 2-segment tail)
        head_children = [
            BoneSpec("ear_right", origin=(1.55, 9.6, -6.2), cubes=[CubeSpec("ear_r", (0.8, 9.5, -7.1), (2.4, 11.7, -5.5), (0, 0), shade(coat, 0.94), accent=nose, pattern="cat_ear")]),
            BoneSpec("ear_left", origin=(-1.55, 9.6, -6.2), cubes=[CubeSpec("ear_l", (-2.4, 9.5, -7.1), (-0.8, 11.7, -5.5), (0, 0), shade(coat, 0.94), accent=nose, pattern="cat_ear")]),
            BoneSpec("right_eyelid", origin=(1.4, 8.5, -9.26), cubes=[CubeSpec("eyelid_r", (0.55, 7.25, -9.40), (2.25, 8.5, -9.21), (0, 0), shade(coat, 0.92), pattern="eyelid")]),
            BoneSpec("left_eyelid", origin=(-1.4, 8.5, -9.26), cubes=[CubeSpec("eyelid_l", (-2.25, 7.25, -9.40), (-0.55, 8.5, -9.21), (0, 0), shade(coat, 0.92), pattern="eyelid")]),
            BoneSpec("right_pupil", origin=(1.4, 7.85, -9.24), cubes=[CubeSpec("pupil_r", (1.0, 7.3, -9.35), (1.8, 8.4, -9.20), (0, 0), eye, pattern="pupil")]),
            BoneSpec("left_pupil", origin=(-1.4, 7.85, -9.24), cubes=[CubeSpec("pupil_l", (-1.8, 7.3, -9.35), (-1.0, 8.4, -9.20), (0, 0), eye, pattern="pupil")]),
            BoneSpec(
                "emissive_eyes",
                origin=(0.0, 7.85, -9.28),
                emissive=True,
                cubes=[
                    CubeSpec("emissive_eye_r", (0.8, 7.35, -9.38), (2.0, 8.35, -9.22), (0, 0), (0, 0, 0, 0), emissive_color=(142, 244, 255, 255)),
                    CubeSpec("emissive_eye_l", (-2.0, 7.35, -9.38), (-0.8, 8.35, -9.22), (0, 0), (0, 0, 0, 0), emissive_color=(142, 244, 255, 255)),
                ],
            ),
        ]
        head = BoneSpec(
            "head",
            origin=(0.0, 7.2, -4.6),
            cubes=[
                CubeSpec("skull", (-2.6, 5.4, -9.2), (2.6, 9.8, -4.2), (0, 0), coat, accent=stripe, pattern="face_cat"),
                CubeSpec("muzzle", (-1.35, 5.4, -10.4), (1.35, 7.1, -8.9), (0, 0), chest, accent=nose, pattern="cat_muzzle"),
            ],
            children=head_children,
        )
        tail_tip = BoneSpec("tail_tip", origin=(0.0, 6.8, 8.4), cubes=[CubeSpec("tail_2", (-0.55, 6.25, 8.2), (0.55, 7.35, 12.2), (0, 0), stripe, accent=chest, pattern="cat_fur")])
        tail_base = BoneSpec("tail_base", origin=(0.0, 6.8, 4.4), cubes=[CubeSpec("tail_1", (-0.6, 6.2, 4.2), (0.6, 7.4, 8.6), (0, 0), coat, accent=stripe, pattern="cat_fur")], children=[tail_tip])
        body = BoneSpec(
            "body",
            origin=(0.0, 5.8, 0.0),
            cubes=[
                CubeSpec("torso", (-2.1, 3.8, -4.5), (2.1, 7.6, 4.5), (0, 0), coat, accent=stripe, pattern="cat_fur"),
                CubeSpec("chest_fluff", (-1.8, 3.7, -5.2), (1.8, 7.0, -4.0), (0, 0), chest, accent=coat, pattern="fur"),
            ],
            children=[head, tail_base],
        )
        legs = [
            BoneSpec("right_front_leg", origin=(1.2, 4.2, -3.0), cubes=[CubeSpec("leg_rf", (0.35, 0.0, -3.85), (2.05, 4.6, -2.15), (0, 0), coat, accent=chest, pattern="cat_paw")]),
            BoneSpec("left_front_leg", origin=(-1.2, 4.2, -3.0), cubes=[CubeSpec("leg_lf", (-2.05, 0.0, -3.85), (-0.35, 4.6, -2.15), (0, 0), coat, accent=chest, pattern="cat_paw")]),
            BoneSpec("right_hind_leg", origin=(1.2, 4.0, 3.1), cubes=[CubeSpec("leg_rh", (0.35, 0.0, 2.25), (2.05, 4.4, 3.95), (0, 0), coat, accent=chest, pattern="cat_paw")]),
            BoneSpec("left_hind_leg", origin=(-1.2, 4.0, 3.1), cubes=[CubeSpec("leg_lh", (-2.05, 0.0, 2.25), (-0.35, 4.4, 3.95), (0, 0), coat, accent=chest, pattern="cat_paw")]),
        ]
        return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[body, *legs])]

    # Adult Village Cat (sleek feline proportions matching vanilla 0.8x scaled footprint cleanly)
    head_children = [
        BoneSpec("ear_right", origin=(1.6, 11.8, -9.2), cubes=[CubeSpec("ear_r", (0.8, 11.6, -10.2), (2.5, 13.8, -8.4), (0, 0), shade(coat, 0.94), accent=nose, pattern="cat_ear")]),
        BoneSpec("ear_left", origin=(-1.6, 11.8, -9.2), cubes=[CubeSpec("ear_l", (-2.5, 11.6, -10.2), (-0.8, 13.8, -8.4), (0, 0), shade(coat, 0.94), accent=nose, pattern="cat_ear")]),
        BoneSpec("right_eyelid", origin=(1.4, 10.6, -12.26), cubes=[CubeSpec("eyelid_r", (0.55, 9.35, -12.40), (2.25, 10.6, -12.21), (0, 0), shade(coat, 0.92), pattern="eyelid")]),
        BoneSpec("left_eyelid", origin=(-1.4, 10.6, -12.26), cubes=[CubeSpec("eyelid_l", (-2.25, 9.35, -12.40), (-0.55, 10.6, -12.21), (0, 0), shade(coat, 0.92), pattern="eyelid")]),
        BoneSpec("right_pupil", origin=(1.4, 9.95, -12.24), cubes=[CubeSpec("pupil_r", (1.05, 9.4, -12.35), (1.75, 10.45, -12.20), (0, 0), eye, pattern="pupil")]),
        BoneSpec("left_pupil", origin=(-1.4, 9.95, -12.24), cubes=[CubeSpec("pupil_l", (-1.75, 9.4, -12.35), (-1.05, 10.45, -12.20), (0, 0), eye, pattern="pupil")]),
        BoneSpec(
            "emissive_eyes",
            origin=(0.0, 9.95, -12.28),
            emissive=True,
            cubes=[
                CubeSpec("emissive_eye_r", (0.8, 9.45, -12.38), (2.0, 10.45, -12.22), (0, 0), (0, 0, 0, 0), emissive_color=(142, 244, 255, 255)),
                CubeSpec("emissive_eye_l", (-2.0, 9.45, -12.38), (-0.8, 10.45, -12.22), (0, 0), (0, 0, 0, 0), emissive_color=(142, 244, 255, 255)),
            ],
        ),
    ]
    head = BoneSpec(
        "head",
        origin=(0.0, 9.8, -7.4),
        cubes=[
            CubeSpec("skull", (-2.6, 7.6, -12.2), (2.6, 12.0, -7.0), (0, 0), coat, accent=stripe, pattern="face_cat"),
            CubeSpec("cheek_r", (2.0, 7.7, -11.6), (3.1, 9.6, -9.2), (0, 0), shade(coat, 1.03), accent=chest, pattern="fur"),
            CubeSpec("cheek_l", (-3.1, 7.7, -11.6), (-2.0, 9.6, -9.2), (0, 0), shade(coat, 1.03), accent=chest, pattern="fur"),
            CubeSpec("muzzle", (-1.5, 7.6, -13.6), (1.5, 9.5, -11.8), (0, 0), chest, accent=nose, pattern="cat_muzzle"),
        ],
        children=head_children,
    )
    tail_tip = BoneSpec("tail_tip", origin=(0.0, 10.2, 14.2), cubes=[CubeSpec("tail_2", (-0.65, 9.55, 14.0), (0.65, 10.85, 20.6), (0, 0), stripe, accent=chest, pattern="cat_fur")])
    tail_base = BoneSpec("tail_base", origin=(0.0, 10.2, 7.5), cubes=[CubeSpec("tail_1", (-0.7, 9.5, 7.2), (0.7, 10.9, 14.4), (0, 0), coat, accent=stripe, pattern="cat_fur")], children=[tail_tip])
    body = BoneSpec(
        "body",
        origin=(0.0, 9.0, 0.0),
        cubes=[
            CubeSpec("torso", (-2.4, 6.2, -7.2), (2.4, 11.4, 7.6), (0, 0), coat, accent=stripe, pattern="cat_fur"),
            CubeSpec("chest_fluff", (-2.1, 6.0, -8.1), (2.1, 10.6, -6.6), (0, 0), chest, accent=coat, pattern="fur"),
        ],
        children=[head, tail_base],
    )
    legs = [
        BoneSpec("right_front_leg", origin=(1.35, 7.0, -4.8), cubes=[CubeSpec("leg_rf", (0.35, 0.0, -5.8), (2.35, 7.6, -3.8), (0, 0), coat, accent=chest, pattern="cat_paw")]),
        BoneSpec("left_front_leg", origin=(-1.35, 7.0, -4.8), cubes=[CubeSpec("leg_lf", (-2.35, 0.0, -5.8), (-0.35, 7.6, -3.8), (0, 0), coat, accent=chest, pattern="cat_paw")]),
        BoneSpec("right_hind_leg", origin=(1.35, 6.8, 5.2), cubes=[CubeSpec("leg_rh", (0.35, 0.0, 4.2), (2.35, 7.2, 6.2), (0, 0), coat, accent=chest, pattern="cat_paw")]),
        BoneSpec("left_hind_leg", origin=(-1.35, 6.8, 5.2), cubes=[CubeSpec("leg_lh", (-2.35, 0.0, 4.2), (-0.35, 7.2, 6.2), (0, 0), coat, accent=chest, pattern="cat_paw")]),
    ]
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[body, *legs])]


def make_cat_collar_bones(baby: bool = False) -> list[BoneSpec]:
    """Dye-tintable leather village cat collar snugly hugging the cat's neck."""
    white_leather: RGBA = (242, 242, 242, 255)
    stitch: RGBA = (212, 212, 212, 255)
    if baby:
        collar = BoneSpec(
            "collar",
            origin=(0.0, 5.8, -4.5),
            cubes=[CubeSpec("collar_band", (-2.25, 4.1, -5.25), (2.25, 7.1, -4.15), (0, 0), white_leather, accent=stitch, pattern="leather")],
        )
        return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 5.8, 0.0), children=[collar])])]
    collar = BoneSpec(
        "collar",
        origin=(0.0, 9.0, -7.2),
        cubes=[CubeSpec("collar_band", (-2.55, 6.4, -8.15), (2.55, 10.6, -6.95), (0, 0), white_leather, accent=stitch, pattern="leather")],
    )
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 9.0, 0.0), children=[collar])])]


def make_cat_bell_bones(baby: bool = False) -> list[BoneSpec]:
    """Untinted gleaming golden village bell hanging from the cat collar."""
    gold: RGBA = (246, 206, 74, 255)
    if baby:
        bell = BoneSpec(
            "bell",
            origin=(0.0, 4.5, -5.35),
            cubes=[CubeSpec("gold_bell", (-0.65, 3.3, -5.95), (0.65, 4.6, -4.75), (0, 0), gold, pattern="metal")],
        )
        return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 5.8, 0.0), children=[bell])])]
    bell = BoneSpec(
        "bell",
        origin=(0.0, 6.9, -8.25),
        cubes=[CubeSpec("gold_bell", (-0.75, 5.5, -8.95), (0.75, 7.0, -7.55), (0, 0), gold, pattern="metal")],
    )
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 9.0, 0.0), children=[bell])])]


def make_llama_carpet_bones(baby: bool = False) -> list[BoneSpec]:
    """Dye-tintable woven wool carpet blanket & matching neck band for Regular Llamas."""
    wool: RGBA = (246, 246, 246, 255)
    trim: RGBA = (206, 206, 206, 255)
    if baby:
        saddlebags = BoneSpec(
            "saddlebags",
            origin=(0.0, 8.0, 0.0),
            cubes=[CubeSpec("carpet_drape", (-3.75, 6.8, -3.3), (3.75, 11.3, 3.3), (0, 0), wool, accent=trim, pattern="carpet_weave")],
        )
        neck_gear = BoneSpec(
            "neck",
            origin=(0.0, 9.5, -3.5),
            cubes=[CubeSpec("neck_band", (-2.2, 10.6, -5.7), (2.2, 12.1, -2.3), (0, 0), wool, accent=trim, pattern="carpet_weave")],
        )
        return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 8.0, 0.0), children=[saddlebags, neck_gear])])]

    saddlebags = BoneSpec(
        "saddlebags",
        origin=(0.0, 15.0, 0.0),
        cubes=[CubeSpec("carpet_drape", (-6.35, 13.0, -6.6), (6.35, 20.9, 6.6), (0, 0), wool, accent=trim, pattern="carpet_weave")],
    )
    neck_gear = BoneSpec(
        "neck",
        origin=(0.0, 17.0, -6.5),
        cubes=[
            CubeSpec("neck_band", (-3.5, 18.2, -9.8), (3.5, 20.3, -4.2), (0, 0), wool, accent=trim, pattern="carpet_weave"),
            CubeSpec("chest_tassel", (-1.2, 15.8, -10.15), (1.2, 18.4, -9.45), (0, 0), wool, accent=trim, pattern="carpet_weave"),
        ],
    )
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 15.0, 0.0), children=[saddlebags, neck_gear])])]


def make_llama_chest_bones() -> list[BoneSpec]:
    """Sculpted oak-and-iron caravan storage chests strapped to Regular Llama flanks."""
    oak: RGBA = (176, 132, 78, 255)
    brass: RGBA = (232, 196, 86, 255)
    leather: RGBA = (92, 62, 42, 255)
    saddlebags = BoneSpec(
        "saddlebags",
        origin=(0.0, 15.0, 0.0),
        cubes=[CubeSpec("chest_strap", (-6.45, 15.6, -4.4), (6.45, 21.1, 4.4), (0, 0), leather, accent=brass, pattern="leather")],
        children=[
            BoneSpec("right_bag", origin=(6.4, 17.5, 0.0), cubes=[CubeSpec("chest_r", (6.1, 11.2, -4.2), (9.3, 18.4, 4.2), (0, 0), oak, accent=brass, pattern="wood_chest")]),
            BoneSpec("left_bag", origin=(-6.4, 17.5, 0.0), cubes=[CubeSpec("chest_l", (-9.3, 11.2, -4.2), (-6.1, 18.4, 4.2), (0, 0), oak, accent=brass, pattern="wood_chest")]),
        ],
    )
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 15.0, 0.0), children=[saddlebags])])]


def generate_mod_icon() -> None:
    """Renders a crisp handcrafted pixel-art emblem icon (128x128 upscaled from 32x32 pixel grid)."""
    small = Image.new("RGBA", (32, 32), (24, 38, 56, 255))
    px = small.load()

    def rect(x0: int, y0: int, x1: int, y1: int, col: RGBA) -> None:
        for yy in range(y0, y1):
            for xx in range(x0, x1):
                if 0 <= xx < 32 and 0 <= yy < 32:
                    px[xx, yy] = col

    # Subtle radial dusk-sky gradient inside gold-framed badge
    for yy in range(2, 30):
        for xx in range(2, 30):
            dist = math.hypot(xx - 15.5, yy - 13.5) / 18.0
            px[xx, yy] = blend((48, 80, 110, 255), (24, 40, 58, 255), min(1.0, dist))

    # Beveled gold border
    for i in range(1, 31):
        px[i, 1] = (244, 208, 102, 255)
        px[1, i] = (232, 192, 86, 255)
        px[i, 30] = (176, 134, 48, 255)
        px[30, i] = (188, 146, 56, 255)
    for cx, cy in ((1, 1), (30, 1), (1, 30), (30, 30)):
        px[cx, cy] = (255, 232, 144, 255)

    # Farmer straw sunhat with woven dither + crimson hatband
    for yy in range(8, 11):
        for xx in range(5, 27):
            px[xx, yy] = (236, 204, 116, 255) if (xx + yy) % 2 == 0 else (214, 178, 92, 255)
    rect(5, 11, 27, 12, (176, 138, 66, 255))
    for yy in range(5, 8):
        for xx in range(9, 23):
            px[xx, yy] = (242, 212, 126, 255) if (xx + yy) % 2 == 0 else (222, 186, 98, 255)
    rect(9, 8, 23, 9, (192, 54, 48, 255))

    # Villager face with warm shading & cheek blush
    rect(10, 12, 22, 23, (206, 154, 118, 255))
    rect(10, 12, 22, 13, (176, 124, 92, 255))
    rect(10, 22, 22, 23, (182, 130, 98, 255))
    rect(11, 19, 13, 21, (216, 140, 116, 255))
    rect(19, 19, 21, 21, (216, 140, 116, 255))

    # Expressive arched eyebrows
    rect(11, 14, 15, 15, (92, 58, 38, 255))
    rect(17, 14, 21, 15, (92, 58, 38, 255))
    # Eyes + bright emerald pupils with glint
    rect(11, 16, 15, 18, (246, 244, 238, 255))
    rect(17, 16, 21, 18, (246, 244, 238, 255))
    rect(13, 16, 15, 18, (44, 156, 86, 255))
    rect(17, 16, 19, 18, (44, 156, 86, 255))
    px[13, 16] = (176, 248, 202, 255)
    px[17, 16] = (176, 248, 202, 255)
    # Sculpted nose
    rect(15, 17, 17, 22, (192, 138, 104, 255))
    rect(15, 17, 16, 21, (214, 164, 128, 255))
    rect(15, 21, 17, 22, (164, 112, 82, 255))

    # Royal blue trader shoulders + gleaming emerald diamond clasp
    rect(7, 23, 25, 30, (52, 102, 152, 255))
    rect(7, 23, 25, 24, (226, 186, 74, 255))
    for dy_i, half_w in ((24, 1), (25, 2), (26, 3), (27, 2), (28, 1)):
        for xx in range(16 - half_w, 16 + half_w):
            px[xx, dy_i] = (64, 226, 134, 255) if xx >= 16 else (126, 250, 176, 255)

    icon = small.resize((128, 128), Image.Resampling.NEAREST)
    RES_ICON.parent.mkdir(parents=True, exist_ok=True)
    icon.save(RES_ICON, format="PNG")


def generate_all() -> tuple[int, int]:
    bb_count = 0
    tex_count = 0

    # --- 1. Adult & Baby Villagers + 8 Biome Palettes (including ice_caves!) ---
    v_adult_bones = make_villager_adult_bones()
    v_adult_cubes = auto_pack_uvs(v_adult_bones, 128, 64)
    save_bbmodel("villager/adult.bbmodel", build_bbmodel_dict("villager_adult", 128, 64, v_adult_bones, {"mob": "villager", "age": "adult"}))
    bb_count += 1

    v_baby_bones = make_villager_baby_bones()
    v_baby_cubes = auto_pack_uvs(v_baby_bones, 64, 64)
    save_bbmodel("villager/baby.bbmodel", build_bbmodel_dict("villager_baby", 64, 64, v_baby_bones, {"mob": "villager", "age": "baby"}))
    bb_count += 1

    villager_biomes = {
        "plains": ((138, 94, 62, 255), (192, 148, 94, 255)),
        "desert": ((218, 178, 112, 255), (56, 148, 140, 255)),
        "jungle": ((136, 106, 62, 255), (74, 148, 66, 255)),
        "savanna": ((182, 86, 50, 255), (230, 182, 72, 255)),
        "snow": ((82, 124, 162, 255), (236, 242, 248, 255)),
        "swamp": ((96, 80, 116, 255), (84, 134, 70, 255)),
        "taiga": ((106, 76, 54, 255), (176, 56, 50, 255)),
        "ice_caves": ((58, 114, 160, 255), (180, 234, 250, 255)),
    }

    save_png("villager/villager_base.png", render_texture(128, 64, v_adult_cubes))
    save_png("villager/villager_baby.png", render_texture(64, 64, v_baby_cubes))
    tex_count += 2

    for bname, (robe, trim) in villager_biomes.items():
        ov = {
            "torso": robe,
            "robe_hem": shade(robe, 0.92),
            "sleeve_r": robe,
            "sleeve_l": robe,
            "forearms": shade(robe, 0.90),
            "leg_r": shade(robe, 0.78),
            "leg_l": shade(robe, 0.78),
        }
        ac = {k: trim for k in ov}
        save_png(f"villager/biome/{bname}.png", render_texture(128, 64, v_adult_cubes, ov, ac))
        save_png(f"villager/biome/{bname}_baby.png", render_texture(64, 64, v_baby_cubes, ov, ac))
        tex_count += 2

    # --- 2. All 13 Villager Profession 3D gear models + Nitwit green slouch coat ---
    for prof_name, (bones, has_emissive, tex_w) in build_profession_models().items():
        cubes = auto_pack_uvs(bones, tex_w, 64)
        save_bbmodel(
            f"villager/profession/{prof_name}.bbmodel",
            build_bbmodel_dict(f"villager_profession_{prof_name}", tex_w, 64, bones, {"mob": "villager", "profession": prof_name}),
        )
        bb_count += 1
        save_png(f"villager/profession/{prof_name}.png", render_texture(tex_w, 64, cubes))
        tex_count += 1
        if has_emissive:
            save_png(f"villager/profession/{prof_name}_emissive.png", render_texture(tex_w, 64, cubes, emissive_only=True))
            tex_count += 1

    # --- 3. Villager Biome 3D gear models (ice_caves, snow, desert, swamp, taiga, jungle, savanna) ---
    for bgear_name, (bones, has_emissive, tex_w) in build_biome_gear_models().items():
        cubes = auto_pack_uvs(bones, tex_w, 64)
        save_bbmodel(
            f"villager/biome/{bgear_name}.bbmodel",
            build_bbmodel_dict(f"villager_biome_{bgear_name}", tex_w, 64, bones, {"mob": "villager", "biome": bgear_name}),
        )
        bb_count += 1
        save_png(f"villager/biome/{bgear_name}_gear.png", render_texture(tex_w, 64, cubes))
        tex_count += 1
        if has_emissive:
            save_png(f"villager/biome/{bgear_name}_gear_emissive.png", render_texture(tex_w, 64, cubes, emissive_only=True))
            tex_count += 1

    # --- 3b. Villager Profession Level Badges (Levels 1-5: Stone, Iron, Gold, Emerald, Diamond) ---
    lvl_bones = make_level_badge_bones()
    lvl_cubes = auto_pack_uvs(lvl_bones, 64, 64)
    save_bbmodel(
        "villager/level_badge.bbmodel",
        build_bbmodel_dict("villager_level_badge", 64, 64, lvl_bones, {"mob": "villager", "slot": "level_badge"}),
    )
    bb_count += 1
    for slug, metal_col, gem_glow in [
        ("level_1_stone", (134, 136, 140, 255), None),
        ("level_2_iron", (206, 212, 220, 255), None),
        ("level_3_gold", (240, 198, 66, 255), None),
        ("level_4_emerald", (70, 200, 108, 255), (84, 248, 134, 255)),
        ("level_5_diamond", (90, 216, 236, 255), (112, 248, 255, 255)),
    ]:
        ov = {"buckle_frame": metal_col, "hip_badge": metal_col}
        save_png(f"villager/level/{slug}.png", render_texture(64, 64, lvl_cubes, ov))
        tex_count += 1
        if gem_glow is not None:
            for c in lvl_cubes:
                if c.emissive_color is not None:
                    c.emissive_color = gem_glow
            save_png(f"villager/level/{slug}_emissive.png", render_texture(64, 64, lvl_cubes, emissive_only=True))
            tex_count += 1

    # --- 4. Zombie Villager adult & baby + emissive eyes + biome palettes ---
    z_skin = (102, 148, 90, 255)
    z_robe = (94, 82, 66, 255)
    z_trim = (122, 114, 86, 255)
    z_adult_bones = make_villager_adult_bones(skin=z_skin, robe=z_robe, trim=z_trim, eye_color=(176, 52, 46, 255), brow_color=(60, 86, 52, 255), zombie=True)
    z_adult_cubes = auto_pack_uvs(z_adult_bones, 128, 64)
    save_bbmodel("zombie_villager/adult.bbmodel", build_bbmodel_dict("zombie_villager_adult", 128, 64, z_adult_bones, {"mob": "zombie_villager", "age": "adult"}))
    bb_count += 1

    z_baby_bones = make_villager_baby_bones(skin=z_skin, robe=z_robe, trim=z_trim, eye_color=(176, 52, 46, 255), brow_color=(60, 86, 52, 255), zombie=True)
    z_baby_cubes = auto_pack_uvs(z_baby_bones, 64, 64)
    save_bbmodel("zombie_villager/baby.bbmodel", build_bbmodel_dict("zombie_villager_baby", 64, 64, z_baby_bones, {"mob": "zombie_villager", "age": "baby"}))
    bb_count += 1

    save_png("zombie_villager/zombie_villager_base.png", render_texture(128, 64, z_adult_cubes))
    save_png("zombie_villager/zombie_villager_baby.png", render_texture(64, 64, z_baby_cubes))
    save_png("zombie_villager/zombie_villager_emissive.png", render_texture(128, 64, z_adult_cubes, emissive_only=True))
    save_png("zombie_villager/zombie_villager_baby_emissive.png", render_texture(64, 64, z_baby_cubes, emissive_only=True))
    tex_count += 4

    for bname, (robe, trim) in villager_biomes.items():
        tattered_robe = blend(robe, (82, 92, 74, 255), 0.35)
        tattered_trim = blend(trim, (108, 118, 96, 255), 0.35)
        ov = {
            "torso": tattered_robe,
            "robe_hem": shade(tattered_robe, 0.88),
            "arm_r": tattered_robe,
            "arm_l": tattered_robe,
            "leg_r": shade(tattered_robe, 0.76),
            "leg_l": shade(tattered_robe, 0.76),
        }
        ac = {k: tattered_trim for k in ov}
        save_png(f"zombie_villager/biome/{bname}.png", render_texture(128, 64, z_adult_cubes, ov, ac))
        save_png(f"zombie_villager/biome/{bname}_baby.png", render_texture(64, 64, z_baby_cubes, ov, ac))
        tex_count += 2

    # --- 5. Wandering Trader (default + 6 biome palettes + sculpted ice_caves variant) ---
    wt_def_bones = make_wandering_trader_bones()
    wt_def_cubes = auto_pack_uvs(wt_def_bones, 128, 128)
    save_bbmodel("wandering_trader/default.bbmodel", build_bbmodel_dict("wandering_trader_default", 128, 128, wt_def_bones, {"mob": "wandering_trader", "variant": "default"}))
    bb_count += 1
    save_png("wandering_trader/default.png", render_texture(128, 128, wt_def_cubes))
    save_png("wandering_trader/default_emissive.png", render_texture(128, 128, wt_def_cubes, emissive_only=True))
    tex_count += 2

    for wt_var, (robe, trim) in [
        ("desert", ((184, 136, 72, 255), (52, 148, 148, 255))),
        ("snow", ((66, 108, 154, 255), (236, 242, 248, 255))),
        ("taiga", ((92, 74, 58, 255), (180, 62, 54, 255))),
        ("swamp", ((84, 74, 102, 255), (86, 140, 72, 255))),
        ("jungle", ((72, 118, 64, 255), (222, 178, 66, 255))),
        ("savanna", ((172, 86, 52, 255), (234, 188, 74, 255))),
    ]:
        ov = {
            "torso": robe,
            "robe_hem": shade(robe, 0.90),
            "sleeve_r": robe,
            "sleeve_l": robe,
            "forearms": shade(robe, 0.90),
            "leg_r": shade(robe, 0.78),
            "leg_l": shade(robe, 0.78),
            "hood_top": shade(robe, 0.94),
            "hood_drape": shade(robe, 0.88),
            "hood_side_r": shade(robe, 0.92),
            "hood_side_l": shade(robe, 0.92),
            "hood_brow_trim": shade(robe, 0.94),
            "hood_cheek_r": shade(robe, 0.94),
            "hood_cheek_l": shade(robe, 0.94),
            "hood_collar": shade(robe, 0.90),
            "cloak_panel": shade(robe, 0.88),
        }
        ac = {k: trim for k in ov}
        save_png(f"wandering_trader/{wt_var}.png", render_texture(128, 128, wt_def_cubes, ov, ac))
        tex_count += 1

    wt_ice_bones = make_wandering_trader_bones(
        robe=(54, 112, 158, 255),
        trim=(208, 240, 254, 255),
        pack=(90, 108, 128, 255),
        lantern_glow=(124, 244, 255, 255),
        fur_trim=True,
    )
    wt_ice_cubes = auto_pack_uvs(wt_ice_bones, 128, 128)
    save_bbmodel("wandering_trader/ice_caves.bbmodel", build_bbmodel_dict("wandering_trader_ice_caves", 128, 128, wt_ice_bones, {"mob": "wandering_trader", "variant": "ice_caves"}))
    bb_count += 1
    save_png("wandering_trader/ice_caves.png", render_texture(128, 128, wt_ice_cubes))
    save_png("wandering_trader/ice_caves_emissive.png", render_texture(128, 128, wt_ice_cubes, emissive_only=True))
    tex_count += 2

    # --- 6. Adult & Baby Trader Llamas + 3D Saddlebags, Halter & Neck Collar (incl. ice_caves!) ---
    ll_adult_bones = make_trader_llama_bones(baby=False)
    ll_adult_cubes = auto_pack_uvs(ll_adult_bones, 128, 64)
    save_bbmodel("trader_llama/adult.bbmodel", build_bbmodel_dict("trader_llama_adult", 128, 64, ll_adult_bones, {"mob": "trader_llama", "age": "adult"}))
    bb_count += 1

    ll_baby_bones = make_trader_llama_bones(baby=True)
    ll_baby_cubes = auto_pack_uvs(ll_baby_bones, 64, 64)
    save_bbmodel("trader_llama/baby.bbmodel", build_bbmodel_dict("trader_llama_baby", 64, 64, ll_baby_bones, {"mob": "trader_llama", "age": "baby"}))
    bb_count += 1

    save_png("trader_llama/trader_llama_base.png", render_texture(128, 64, ll_adult_cubes))
    save_png("trader_llama/trader_llama_baby.png", render_texture(64, 64, ll_baby_cubes))
    tex_count += 2
    for coat_name, coat_col in [
        ("creamy", (228, 210, 176, 255)),
        ("white", (240, 238, 234, 255)),
        ("brown", (154, 108, 74, 255)),
        ("gray", (166, 168, 174, 255)),
    ]:
        ov_a = {c.name: coat_col for c in ll_adult_cubes if c.name not in ("pupil_r", "pupil_l", "brow_r", "brow_l")}
        save_png(f"trader_llama/coat_{coat_name}.png", render_texture(128, 64, ll_adult_cubes, ov_a))
        ov_b = {c.name: coat_col for c in ll_baby_cubes if c.name not in ("pupil_r", "pupil_l", "brow_r", "brow_l")}
        save_png(f"trader_llama/coat_{coat_name}_baby.png", render_texture(64, 64, ll_baby_cubes, ov_b))
        tex_count += 2

    ice_coat = (214, 236, 248, 255)
    ov_ice_a = {c.name: ice_coat for c in ll_adult_cubes if c.name not in ("pupil_r", "pupil_l", "brow_r", "brow_l")}
    save_png("trader_llama/biome/ice_caves.png", render_texture(128, 64, ll_adult_cubes, ov_ice_a))
    ov_ice_b = {c.name: ice_coat for c in ll_baby_cubes if c.name not in ("pupil_r", "pupil_l", "brow_r", "brow_l")}
    save_png("trader_llama/biome/ice_caves_baby.png", render_texture(64, 64, ll_baby_cubes, ov_ice_b))
    tex_count += 2

    lg_adult_bones = make_trader_llama_gear_bones(baby=False, frost=False)
    lg_adult_cubes = auto_pack_uvs(lg_adult_bones, 128, 128)
    save_bbmodel("trader_llama/gear_adult.bbmodel", build_bbmodel_dict("trader_llama_gear_adult", 128, 128, lg_adult_bones, {"mob": "trader_llama", "slot": "gear_adult"}))
    bb_count += 1
    save_png("trader_llama/gear_default.png", render_texture(128, 128, lg_adult_cubes))
    save_png("trader_llama/gear_default_emissive.png", render_texture(128, 128, lg_adult_cubes, emissive_only=True))
    tex_count += 2

    llama_gear_biomes = [
        ("desert", ((194, 142, 74, 255), (54, 154, 152, 255))),
        ("snow", ((78, 122, 166, 255), (236, 242, 248, 255))),
        ("taiga", ((104, 76, 56, 255), (180, 62, 54, 255))),
        ("swamp", ((88, 78, 106, 255), (88, 140, 74, 255))),
        ("jungle", ((74, 120, 64, 255), (226, 182, 70, 255))),
        ("savanna", ((176, 88, 54, 255), (234, 190, 74, 255))),
    ]
    for gvar, (bl, tr) in llama_gear_biomes:
        ov_lg = {"blanket": bl, "neck_collar": bl, "halter_crown": bl, "chest_tassel": tr, "halter_band": tr}
        ac_lg = {"blanket": tr, "bag_r": tr, "bag_l": tr, "neck_collar": tr, "halter_crown": tr, "chest_tassel": bl, "halter_band": bl}
        save_png(f"trader_llama/gear_{gvar}.png", render_texture(128, 128, lg_adult_cubes, ov_lg, ac_lg))
        tex_count += 1

    lg_baby_bones = make_trader_llama_gear_bones(baby=True, frost=False)
    lg_baby_cubes = auto_pack_uvs(lg_baby_bones, 128, 64)
    save_bbmodel("trader_llama/gear_baby.bbmodel", build_bbmodel_dict("trader_llama_gear_baby", 128, 64, lg_baby_bones, {"mob": "trader_llama", "slot": "gear_baby"}))
    bb_count += 1
    save_png("trader_llama/gear_baby_default.png", render_texture(128, 64, lg_baby_cubes))
    ice_bl, ice_tr = (60, 118, 164, 255), (206, 242, 254, 255)
    save_png(
        "trader_llama/gear_baby_ice_caves.png",
        render_texture(
            128,
            64,
            lg_baby_cubes,
            {"blanket": ice_bl, "neck_collar": ice_bl, "chest_tassel": ice_tr, "halter_band": ice_tr, "bag_r": (96, 116, 138, 255), "bag_l": (96, 116, 138, 255)},
            {"blanket": ice_tr, "neck_collar": ice_tr, "chest_tassel": ice_bl, "halter_band": ice_bl, "bag_r": ice_tr, "bag_l": ice_tr},
        ),
    )
    tex_count += 2
    for gvar, (bl, tr) in llama_gear_biomes:
        ov_bg = {"blanket": bl, "neck_collar": bl, "chest_tassel": tr, "halter_band": tr}
        ac_bg = {"blanket": tr, "bag_r": tr, "bag_l": tr, "neck_collar": tr, "chest_tassel": bl, "halter_band": bl}
        save_png(f"trader_llama/gear_baby_{gvar}.png", render_texture(128, 64, lg_baby_cubes, ov_bg, ac_bg))
        tex_count += 1

    lg_ice_bones = make_trader_llama_gear_bones(
        blanket=(60, 118, 164, 255),
        trim=(206, 242, 254, 255),
        bag=(94, 114, 138, 255),
        lantern_glow=(124, 244, 255, 255),
        baby=False,
        frost=True,
    )
    lg_ice_cubes = auto_pack_uvs(lg_ice_bones, 128, 128)
    save_bbmodel("trader_llama/gear_ice_caves.bbmodel", build_bbmodel_dict("trader_llama_gear_ice_caves", 128, 128, lg_ice_bones, {"mob": "trader_llama", "slot": "gear_ice_caves"}))
    bb_count += 1
    save_png("trader_llama/gear_ice_caves.png", render_texture(128, 128, lg_ice_cubes))
    save_png("trader_llama/gear_ice_caves_emissive.png", render_texture(128, 128, lg_ice_cubes, emissive_only=True))
    tex_count += 2

    # --- 7. Iron Golem (Forged Plates, Pauldrons, Moss Vines, Crackiness, Biome Finishes) ---
    ig_bones = make_iron_golem_bones()
    ig_cubes = auto_pack_uvs(ig_bones, 128, 128)
    save_bbmodel("iron_golem/default.bbmodel", build_bbmodel_dict("iron_golem_default", 128, 128, ig_bones, {"mob": "iron_golem"}))
    bb_count += 1

    save_png("iron_golem/iron_golem.png", render_texture(128, 128, ig_cubes))
    save_png("iron_golem/iron_golem_emissive.png", render_texture(128, 128, ig_cubes, emissive_only=True))
    tex_count += 2

    golem_biomes = {
        "ice_caves": ((184, 210, 226, 255), (138, 224, 250, 255), (124, 246, 255, 255)),
        "desert": ((216, 198, 166, 255), (146, 138, 76, 255), None),
        "snow": ((206, 216, 224, 255), (136, 180, 188, 255), None),
        "jungle": ((188, 186, 170, 255), (60, 152, 56, 255), None),
        "swamp": ((166, 168, 156, 255), (70, 112, 52, 255), None),
        "taiga": ((186, 188, 186, 255), (64, 108, 60, 255), None),
    }
    for gb_name, (metal, vine_col, eye_override) in golem_biomes.items():
        ig_ov = {
            "chest": metal,
            "head": shade(metal, 1.02),
            "arm_r": shade(metal, 0.98),
            "arm_l": shade(metal, 0.98),
            "leg_r": shade(metal, 0.96),
            "leg_l": shade(metal, 0.96),
            "vine_chest_a": vine_col,
            "vine_chest_b": shade(vine_col, 0.92),
            "vine_chest_c": shade(vine_col, 0.86),
            "vine_shoulder": vine_col,
        }
        ig_ac = {
            "head": vine_col,
            "vine_chest_a": shade(vine_col, 1.20),
            "vine_chest_b": shade(vine_col, 1.16),
            "vine_chest_c": shade(vine_col, 1.12),
            "vine_shoulder": shade(vine_col, 1.20),
        }
        save_png(f"iron_golem/biome/{gb_name}.png", render_texture(128, 128, ig_cubes, ig_ov, ig_ac))
        tex_count += 1
        if eye_override is not None:
            for c in ig_cubes:
                if c.emissive_color is not None:
                    c.emissive_color = eye_override
            save_png(f"iron_golem/biome/{gb_name}_emissive.png", render_texture(128, 128, ig_cubes, emissive_only=True))
            tex_count += 1

    for sev, cname in [(1, "low"), (2, "medium"), (4, "high")]:
        save_png(f"iron_golem/crackiness_{cname}.png", make_crackiness_overlay(128, 128, ig_cubes, sev))
        tex_count += 1

    # --- 8. V2 Mobs: Witch, Pillager, Vindicator, Evoker, Snow Golem (+ Biome Raid Patrol Outfits!) ---
    witch_bones = make_witch_bones()
    witch_cubes = auto_pack_uvs(witch_bones, 128, 128)
    save_bbmodel("witch/default.bbmodel", build_bbmodel_dict("witch_default", 128, 128, witch_bones, {"mob": "witch"}))
    bb_count += 1
    save_png("witch/default.png", render_texture(128, 128, witch_cubes))
    save_png("witch/default_emissive.png", render_texture(128, 128, witch_cubes, emissive_only=True))
    tex_count += 2

    witch_biomes: list[tuple[str, RGBA, RGBA, RGBA, tuple[RGBA, RGBA] | None]] = [
        ("snow", (66, 78, 112, 255), (228, 238, 248, 255), (48, 56, 78, 255), ((148, 246, 212, 255), (192, 168, 255, 255))),
        ("ice_caves", (48, 86, 134, 255), (194, 238, 255, 255), (42, 66, 98, 255), ((116, 248, 255, 255), (186, 152, 255, 255))),
        ("swamp", (52, 64, 52, 255), (96, 148, 72, 255), (42, 46, 38, 255), None),
    ]
    for wb_name, w_robe, w_trim, w_hat, w_vials in witch_biomes:
        w_ov = {
            "torso": w_robe,
            "robe_hem": shade(w_robe, 0.88),
            "witch_collar": shade(w_robe, 0.84),
            "cloak_panel": shade(w_robe, 0.82),
            "sleeve_r": w_robe,
            "sleeve_l": w_robe,
            "forearms": shade(w_robe, 0.90),
            "leg_r": shade(w_robe, 0.72),
            "leg_l": shade(w_robe, 0.72),
            "hat_brim": w_hat,
            "hat_base": shade(w_hat, 1.06),
            "hat_mid": w_hat,
            "hat_tip": shade(w_hat, 0.92),
        }
        w_ac = {
            "torso": w_trim,
            "robe_hem": w_trim,
            "cloak_panel": w_trim,
            "sleeve_r": w_trim,
            "sleeve_l": w_trim,
            "forearms": w_trim,
            "hat_brim": w_trim,
            "hat_base": w_trim,
        }
        save_png(f"witch/biome/{wb_name}.png", render_texture(128, 128, witch_cubes, w_ov, w_ac))
        tex_count += 1
        if w_vials is not None:
            for c in witch_cubes:
                if c.name == "vial_green":
                    c.emissive_color = w_vials[0]
                elif c.name == "vial_magenta":
                    c.emissive_color = w_vials[1]
            save_png(f"witch/biome/{wb_name}_emissive.png", render_texture(128, 128, witch_cubes, emissive_only=True))
            tex_count += 1

    illager_biome_palettes: dict[str, list[tuple[str, RGBA, RGBA, RGBA, RGBA | None]]] = {
        "pillager": [
            ("snow", (84, 108, 134, 255), (232, 240, 248, 255), (146, 158, 172, 255), None),
            ("ice_caves", (52, 98, 144, 255), (192, 236, 252, 255), (132, 178, 206, 255), None),
            ("desert", (166, 118, 68, 255), (176, 56, 52, 255), (186, 152, 92, 255), None),
        ],
        "vindicator": [
            ("snow", (66, 88, 112, 255), (230, 238, 248, 255), (148, 160, 172, 255), None),
            ("ice_caves", (44, 82, 124, 255), (188, 234, 252, 255), (126, 170, 200, 255), None),
            ("desert", (148, 116, 76, 255), (174, 62, 54, 255), (168, 132, 82, 255), None),
        ],
        "evoker": [
            ("snow", (42, 54, 78, 255), (218, 232, 246, 255), (206, 224, 242, 255), (128, 248, 214, 255)),
            ("ice_caves", (34, 66, 108, 255), (188, 236, 255, 255), (172, 228, 252, 255), (110, 242, 255, 255)),
            ("desert", (54, 42, 38, 255), (238, 188, 66, 255), (238, 188, 66, 255), (255, 206, 86, 255)),
        ],
    }

    for illager_id, has_em in [("pillager", False), ("vindicator", False), ("evoker", True), ("illusioner", True)]:
        il_bones = make_illager_bones(illager_id)
        il_cubes = auto_pack_uvs(il_bones, 128, 128)
        save_bbmodel(f"{illager_id}/default.bbmodel", build_bbmodel_dict(f"{illager_id}_default", 128, 128, il_bones, {"mob": illager_id}))
        bb_count += 1
        save_png(f"{illager_id}/default.png", render_texture(128, 128, il_cubes))
        tex_count += 1
        if has_em:
            save_png(f"{illager_id}/default_emissive.png", render_texture(128, 128, il_cubes, emissive_only=True))
            tex_count += 1
        for ib_name, i_robe, i_trim, i_metal, i_glow in illager_biome_palettes.get(illager_id, []):
            i_ov = {
                "torso": i_robe,
                "robe_hem": shade(i_robe, 0.90),
                "sleeve_r": i_robe,
                "sleeve_l": i_robe,
                "forearms": shade(i_robe, 0.90),
                "arm_r": i_robe,
                "arm_l": i_robe,
                "leg_r": shade(i_robe, 0.72),
                "leg_l": shade(i_robe, 0.72),
                "raider_collar": shade(i_robe, 0.84),
                "raider_pauldron_r": i_metal,
                "raider_pauldron_l": i_metal,
                "coat_collar": shade(i_robe, 0.84),
                "coat_tails": shade(i_robe, 0.86),
                "shoulder_r": i_metal,
                "shoulder_l": i_metal,
                "sorcerer_collar_back": shade(i_robe, 0.86),
                "sorcerer_collar_r": shade(i_robe, 0.86),
                "sorcerer_collar_l": shade(i_robe, 0.86),
                "gold_stole": shade(i_robe, 1.08),
                "evoker_cloak": shade(i_robe, 0.84),
                "circlet": i_metal,
            }
            i_ac = {
                "torso": i_trim,
                "robe_hem": i_trim,
                "sleeve_r": i_trim,
                "sleeve_l": i_trim,
                "forearms": i_trim,
                "arm_r": i_trim,
                "arm_l": i_trim,
                "raider_collar": i_trim,
                "coat_collar": i_trim,
                "coat_tails": i_trim,
                "sorcerer_collar_back": i_trim,
                "sorcerer_collar_r": i_trim,
                "sorcerer_collar_l": i_trim,
                "gold_stole": i_trim,
                "evoker_cloak": i_trim,
            }
            save_png(f"{illager_id}/biome/{ib_name}.png", render_texture(128, 128, il_cubes, i_ov, i_ac))
            tex_count += 1
            if i_glow is not None:
                for c in il_cubes:
                    if c.emissive_color is not None:
                        c.emissive_color = i_glow
                save_png(f"{illager_id}/biome/{ib_name}_emissive.png", render_texture(128, 128, il_cubes, emissive_only=True))
                tex_count += 1

    sg_bones = make_snow_golem_bones()
    sg_cubes = auto_pack_uvs(sg_bones, 128, 128)
    save_bbmodel("snow_golem/default.bbmodel", build_bbmodel_dict("snow_golem_default", 128, 128, sg_bones, {"mob": "snow_golem"}))
    bb_count += 1
    save_png("snow_golem/default.png", render_texture(128, 128, sg_cubes))
    save_png("snow_golem/default_emissive.png", render_texture(128, 128, sg_cubes, emissive_only=True))
    tex_count += 2

    # Ice Caves frosted Snow Golem variant (icy blue scarf + glacial blue-tinted carved pumpkin + cyan glow)
    sg_ice_ov = {
        "snow_base": (222, 240, 252, 255),
        "snow_chest": (228, 244, 254, 255),
        "snow_head": (232, 246, 255, 255),
        "scarf_wrap": (56, 124, 174, 255),
        "scarf_end": (56, 124, 174, 255),
        "pumpkin_shell": (96, 168, 214, 255),
        "pumpkin_stem": (148, 224, 248, 255),
    }
    sg_ice_ac = {
        "scarf_wrap": (214, 244, 255, 255),
        "scarf_end": (214, 244, 255, 255),
    }
    save_png("snow_golem/biome/ice_caves.png", render_texture(128, 128, sg_cubes, sg_ice_ov, sg_ice_ac))
    for c in sg_cubes:
        if c.emissive_color is not None:
            c.emissive_color = (122, 246, 255, 255)
    save_png("snow_golem/biome/ice_caves_emissive.png", render_texture(128, 128, sg_cubes, emissive_only=True))
    tex_count += 2

    # --- 8b. V3 Raid & Spirit Mobs: Ravager, Vex, Allay (+ Illusioner above) ---
    rav_bones = make_ravager_bones()
    rav_cubes = auto_pack_uvs(rav_bones, 256, 128)
    save_bbmodel("ravager/default.bbmodel", build_bbmodel_dict("ravager_default", 256, 128, rav_bones, {"mob": "ravager"}))
    bb_count += 1
    save_png("ravager/default.png", render_texture(256, 128, rav_cubes))
    save_png("ravager/default_emissive.png", render_texture(256, 128, rav_cubes, emissive_only=True))
    tex_count += 2

    rav_ice_ov = {
        "torso_front": (122, 146, 166, 255),
        "torso_back": (112, 136, 156, 255),
        "skull": (124, 148, 168, 255),
        "neck_col": (114, 138, 158, 255),
        "jaw": (106, 128, 148, 255),
        "saddle": (54, 114, 162, 255),
        "helm_crown": (88, 118, 142, 255),
        "helm_brow": (80, 108, 134, 255),
        "pauldron_r": (88, 118, 142, 255),
        "pauldron_l": (88, 118, 142, 255),
        "leg_rf": (116, 140, 160, 255),
        "leg_lf": (116, 140, 160, 255),
        "leg_rh": (112, 136, 156, 255),
        "leg_lh": (112, 136, 156, 255),
    }
    rav_ice_ac = {"saddle": (204, 240, 254, 255)}
    save_png("ravager/biome/ice_caves.png", render_texture(256, 128, rav_cubes, rav_ice_ov, rav_ice_ac))
    for c in rav_cubes:
        if c.emissive_color is not None:
            c.emissive_color = (122, 246, 255, 255)
    save_png("ravager/biome/ice_caves_emissive.png", render_texture(256, 128, rav_cubes, emissive_only=True))
    tex_count += 2

    vex_bones = make_vex_bones()
    vex_cubes = auto_pack_uvs(vex_bones, 64, 64)
    save_bbmodel("vex/default.bbmodel", build_bbmodel_dict("vex_default", 64, 64, vex_bones, {"mob": "vex"}))
    bb_count += 1
    save_png("vex/default.png", render_texture(64, 64, vex_cubes))
    save_png("vex/default_emissive.png", render_texture(64, 64, vex_cubes, emissive_only=True))
    tex_count += 2

    vex_chg_ov = {
        "head": (152, 118, 122, 255),
        "torso": (108, 44, 52, 255),
        "spirit_tail": (92, 36, 44, 255),
        "wing_r": (176, 86, 92, 255),
        "wing_r_low": (148, 66, 74, 255),
        "wing_l": (176, 86, 92, 255),
        "wing_l_low": (148, 66, 74, 255),
        "pupil_r": (246, 62, 54, 255),
        "pupil_l": (246, 62, 54, 255),
    }
    vex_chg_ac = {
        "wing_r": (255, 92, 76, 255),
        "wing_r_low": (232, 74, 64, 255),
        "wing_l": (255, 92, 76, 255),
        "wing_l_low": (232, 74, 64, 255),
        "spirit_tail": (68, 26, 32, 255),
    }
    save_png("vex/charging.png", render_texture(64, 64, vex_cubes, vex_chg_ov, vex_chg_ac))
    for c in vex_cubes:
        if c.emissive_color is not None:
            c.emissive_color = (255, 76, 62, 255)
    save_png("vex/charging_emissive.png", render_texture(64, 64, vex_cubes, emissive_only=True))
    tex_count += 2

    allay_bones = make_allay_bones()
    allay_cubes = auto_pack_uvs(allay_bones, 64, 64)
    save_bbmodel("allay/default.bbmodel", build_bbmodel_dict("allay_default", 64, 64, allay_bones, {"mob": "allay"}))
    bb_count += 1
    save_png("allay/default.png", render_texture(64, 64, allay_cubes))
    save_png("allay/default_emissive.png", render_texture(64, 64, allay_cubes, emissive_only=True))
    tex_count += 2

    # --- 8c. V4 Mobs: Copper Golem (4 oxidation stages), Village Cat (12 coats + collar/bell), Regular Llama ---
    cg_bones = make_copper_golem_bones()
    cg_cubes = auto_pack_uvs(cg_bones, 128, 64)
    save_bbmodel("copper_golem/default.bbmodel", build_bbmodel_dict("copper_golem_default", 128, 64, cg_bones, {"mob": "copper_golem"}))
    bb_count += 1
    copper_stages = [
        ("unaffected", (206, 118, 76, 255), (146, 86, 56, 255), (164, 96, 62, 255), (255, 224, 112, 255)),
        ("exposed", (166, 126, 102, 255), (104, 146, 128, 255), (132, 104, 88, 255), (174, 236, 178, 255)),
        ("weathered", (108, 156, 128, 255), (146, 112, 86, 255), (84, 128, 108, 255), (124, 246, 212, 255)),
        ("oxidized", (82, 166, 142, 255), (60, 126, 114, 255), (62, 134, 116, 255), (112, 252, 236, 255)),
    ]
    for stage_name, cop, pat_col, trim_col, glow_col in copper_stages:
        cg_ov = {
            "chassis": cop,
            "chest_plate": shade(cop, 0.92),
            "head_box": cop,
            "visor_brow": shade(cop, 0.90),
            "nose_block": shade(cop, 0.94),
            "rod_shaft": shade(cop, 0.96),
            "rod_finial": shade(cop, 1.06),
            "arm_r": cop,
            "arm_l": cop,
            "leg_r": cop,
            "leg_l": cop,
            "pauldron_r": trim_col,
            "pauldron_l": trim_col,
            "cuff_r": trim_col,
            "cuff_l": trim_col,
            "boot_toe_r": trim_col,
            "boot_toe_l": trim_col,
            "rod_collar": trim_col,
            "ear_bolt_r": trim_col,
            "ear_bolt_l": trim_col,
            "back_vent": trim_col,
            "gear_hub": trim_col,
            "gear_bar_h": shade(trim_col, 1.12),
            "gear_bar_v": shade(trim_col, 1.12),
            "eyelid_r": trim_col,
            "eyelid_l": trim_col,
            "brow_r": trim_col,
            "brow_l": trim_col,
            "pupil_r": glow_col,
            "pupil_l": glow_col,
        }
        cg_ac = {k: pat_col for k in ("chassis", "chest_plate", "head_box", "visor_brow", "nose_block", "rod_shaft", "rod_finial", "arm_r", "arm_l", "leg_r", "leg_l", "pauldron_r", "pauldron_l", "rod_collar", "back_vent")}
        save_png(f"copper_golem/{stage_name}.png", render_texture(128, 64, cg_cubes, cg_ov, cg_ac))
        for c in cg_cubes:
            if c.emissive_color is not None:
                c.emissive_color = glow_col
        save_png(f"copper_golem/{stage_name}_emissive.png", render_texture(128, 64, cg_cubes, emissive_only=True))
        tex_count += 2

    # Village Cat (Adult & Baby + Modular 3D Dyeable Collar & Golden Bell)
    cat_adult_bones = make_cat_bones(baby=False)
    cat_adult_cubes = auto_pack_uvs(cat_adult_bones, 128, 64)
    save_bbmodel("cat/adult.bbmodel", build_bbmodel_dict("cat_adult", 128, 64, cat_adult_bones, {"mob": "cat", "age": "adult"}))
    bb_count += 1

    cat_baby_bones = make_cat_bones(baby=True)
    cat_baby_cubes = auto_pack_uvs(cat_baby_bones, 64, 64)
    save_bbmodel("cat/baby.bbmodel", build_bbmodel_dict("cat_baby", 64, 64, cat_baby_bones, {"mob": "cat", "age": "baby"}))
    bb_count += 1

    cat_collar_a_bones = make_cat_collar_bones(baby=False)
    cat_collar_a_cubes = auto_pack_uvs(cat_collar_a_bones, 64, 64)
    save_bbmodel("cat/collar_adult.bbmodel", build_bbmodel_dict("cat_collar_adult", 64, 64, cat_collar_a_bones, {"mob": "cat", "slot": "collar_adult"}))
    save_png("cat/collar.png", render_texture(64, 64, cat_collar_a_cubes))
    bb_count += 1
    tex_count += 1

    cat_collar_b_bones = make_cat_collar_bones(baby=True)
    cat_collar_b_cubes = auto_pack_uvs(cat_collar_b_bones, 64, 64)
    save_bbmodel("cat/collar_baby.bbmodel", build_bbmodel_dict("cat_collar_baby", 64, 64, cat_collar_b_bones, {"mob": "cat", "slot": "collar_baby"}))
    save_png("cat/collar_baby.png", render_texture(64, 64, cat_collar_b_cubes))
    bb_count += 1
    tex_count += 1

    cat_bell_a_bones = make_cat_bell_bones(baby=False)
    cat_bell_a_cubes = auto_pack_uvs(cat_bell_a_bones, 32, 32)
    save_bbmodel("cat/bell_adult.bbmodel", build_bbmodel_dict("cat_bell_adult", 32, 32, cat_bell_a_bones, {"mob": "cat", "slot": "bell_adult"}))
    save_png("cat/bell.png", render_texture(32, 32, cat_bell_a_cubes))
    bb_count += 1
    tex_count += 1

    cat_bell_b_bones = make_cat_bell_bones(baby=True)
    cat_bell_b_cubes = auto_pack_uvs(cat_bell_b_bones, 32, 32)
    save_bbmodel("cat/bell_baby.bbmodel", build_bbmodel_dict("cat_bell_baby", 32, 32, cat_bell_b_bones, {"mob": "cat", "slot": "bell_baby"}))
    save_png("cat/bell_baby.png", render_texture(32, 32, cat_bell_b_cubes))
    bb_count += 1
    tex_count += 1

    # All 11 vanilla Minecraft Cat breeds + Ice Caves frost snow-lynx village cat
    # tuple: (name, coat, stripe_or_points, chest_and_paws, eye_r, eye_l, nose)
    cat_breeds: list[tuple[str, RGBA, RGBA, RGBA, RGBA, RGBA, RGBA]] = [
        ("tabby", (176, 126, 78, 255), (104, 68, 40, 255), (234, 224, 206, 255), (78, 186, 86, 255), (78, 186, 86, 255), (218, 146, 142, 255)),
        ("black", (42, 42, 50, 255), (28, 28, 34, 255), (236, 236, 240, 255), (236, 192, 62, 255), (236, 192, 62, 255), (206, 138, 144, 255)),
        ("red", (214, 126, 56, 255), (162, 78, 32, 255), (242, 226, 198, 255), (106, 192, 82, 255), (106, 192, 82, 255), (224, 150, 144, 255)),
        ("siamese", (222, 206, 184, 255), (76, 58, 48, 255), (84, 64, 52, 255), (86, 174, 242, 255), (86, 174, 242, 255), (96, 74, 64, 255)),
        ("british_shorthair", (148, 156, 166, 255), (118, 126, 138, 255), (186, 192, 200, 255), (224, 166, 62, 255), (224, 166, 62, 255), (114, 118, 128, 255)),
        ("calico", (238, 234, 226, 255), (206, 114, 48, 255), (244, 242, 238, 255), (218, 168, 58, 255), (218, 168, 58, 255), (224, 148, 148, 255)),
        ("persian", (234, 212, 178, 255), (194, 158, 118, 255), (246, 236, 216, 255), (84, 188, 198, 255), (84, 188, 198, 255), (222, 148, 146, 255)),
        ("ragdoll", (236, 232, 226, 255), (122, 108, 98, 255), (244, 242, 238, 255), (84, 166, 238, 255), (84, 166, 238, 255), (146, 122, 114, 255)),
        ("white", (242, 242, 246, 255), (222, 224, 232, 255), (248, 248, 252, 255), (96, 182, 244, 255), (232, 188, 66, 255), (234, 162, 168, 255)),
        ("jellie", (128, 132, 138, 255), (72, 76, 82, 255), (238, 238, 242, 255), (82, 192, 114, 255), (82, 192, 114, 255), (218, 144, 148, 255)),
        ("all_black", (34, 34, 42, 255), (22, 22, 28, 255), (38, 38, 46, 255), (244, 168, 48, 255), (244, 168, 48, 255), (56, 52, 62, 255)),
        ("biome/ice_caves", (222, 238, 248, 255), (128, 174, 206, 255), (244, 250, 255, 255), (108, 226, 252, 255), (108, 226, 252, 255), (168, 206, 228, 255)),
    ]
    for cname, c_coat, c_stripe, c_chest, c_eyer, c_eyel, c_nose in cat_breeds:
        ear_col = c_stripe if cname in ("siamese", "ragdoll", "biome/ice_caves") else shade(c_coat, 0.94)
        tail2_col = (46, 42, 46, 255) if cname == "calico" else c_stripe
        cat_ov = {
            "torso": c_coat,
            "skull": c_coat,
            "cheek_r": shade(c_coat, 1.03),
            "cheek_l": shade(c_coat, 1.03),
            "chest_fluff": c_chest,
            "muzzle": c_stripe if cname == "siamese" else c_chest,
            "ear_r": ear_col,
            "ear_l": ear_col,
            "eyelid_r": shade(c_coat, 0.90),
            "eyelid_l": shade(c_coat, 0.90),
            "pupil_r": c_eyer,
            "pupil_l": c_eyel,
            "tail_1": c_coat,
            "tail_2": tail2_col,
            "leg_rf": c_coat,
            "leg_lf": c_coat,
            "leg_rh": c_coat,
            "leg_lh": c_coat,
        }
        cat_ac = {
            "torso": c_stripe,
            "skull": c_stripe,
            "chest_fluff": c_coat,
            "cheek_r": c_chest,
            "cheek_l": c_chest,
            "muzzle": c_nose,
            "ear_r": c_nose,
            "ear_l": c_nose,
            "tail_1": c_stripe,
            "tail_2": c_chest,
            "leg_rf": c_chest,
            "leg_lf": c_chest,
            "leg_rh": c_chest,
            "leg_lh": c_chest,
        }
        save_png(f"cat/{cname}.png", render_texture(128, 64, cat_adult_cubes, cat_ov, cat_ac))
        save_png(f"cat/{cname}_baby.png", render_texture(64, 64, cat_baby_cubes, cat_ov, cat_ac))
        tex_count += 2
    save_png("cat/biome/ice_caves_emissive.png", render_texture(128, 64, cat_adult_cubes, emissive_only=True))
    save_png("cat/biome/ice_caves_baby_emissive.png", render_texture(64, 64, cat_baby_cubes, emissive_only=True))
    tex_count += 2

    # Regular Llama modular woven carpet blankets (dye-tintable) & oak caravan storage chests
    l_carp_a_bones = make_llama_carpet_bones(baby=False)
    l_carp_a_cubes = auto_pack_uvs(l_carp_a_bones, 128, 64)
    save_bbmodel("llama/carpet_adult.bbmodel", build_bbmodel_dict("llama_carpet_adult", 128, 64, l_carp_a_bones, {"mob": "llama", "slot": "carpet_adult"}))
    save_png("llama/carpet_adult.png", render_texture(128, 64, l_carp_a_cubes))
    bb_count += 1
    tex_count += 1

    l_carp_b_bones = make_llama_carpet_bones(baby=True)
    l_carp_b_cubes = auto_pack_uvs(l_carp_b_bones, 64, 64)
    save_bbmodel("llama/carpet_baby.bbmodel", build_bbmodel_dict("llama_carpet_baby", 64, 64, l_carp_b_bones, {"mob": "llama", "slot": "carpet_baby"}))
    save_png("llama/carpet_baby.png", render_texture(64, 64, l_carp_b_cubes))
    bb_count += 1
    tex_count += 1

    l_chest_bones = make_llama_chest_bones()
    l_chest_cubes = auto_pack_uvs(l_chest_bones, 128, 64)
    save_bbmodel("llama/chest_adult.bbmodel", build_bbmodel_dict("llama_chest_adult", 128, 64, l_chest_bones, {"mob": "llama", "slot": "chest_adult"}))
    save_png("llama/chest_adult.png", render_texture(128, 64, l_chest_cubes))
    bb_count += 1
    tex_count += 1

    # --- 9. Clean-room Mod Icon ---
    generate_mod_icon()
    tex_count += 1

    return bb_count, tex_count


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate clean-room VillagePeople .bbmodel files and pixel-art textures.")
    parser.add_argument("--export", action="store_true", help="Also run tools/bbmodel_export.py after generating .bbmodel sources")
    args = parser.parse_args()

    bb_count, tex_count = generate_all()
    print(f"Generated {bb_count} clean-room .bbmodel files under {ART_MODELS}")
    print(f"Generated {tex_count} UV-aligned clean-room textures under {RES_TEX} (+ icon.png)")

    if args.export:
        import bbmodel_export

        return bbmodel_export.main([str(ART_MODELS), "-o", str(RES_MODELS)])
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
