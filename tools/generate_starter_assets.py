#!/usr/bin/env python3
"""
Clean-room starter asset generator for VillagePeople.

Generates 100% original Blockbench (.bbmodel) source rigs under art_src/models/
(kept outside the shipped .jar so artists can open and iterate directly in Blockbench)
and matching UV-aligned pixel-art starter textures under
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


def stable_uuid(tag: str) -> str:
    return str(uuid_mod.uuid5(uuid_mod.NAMESPACE_URL, f"villagepeople:{tag}"))


def clamp_byte(v: float) -> int:
    return max(0, min(255, int(round(v))))


def shade(rgba: tuple[int, int, int, int], factor: float) -> tuple[int, int, int, int]:
    r, g, b, a = rgba
    return (clamp_byte(r * factor), clamp_byte(g * factor), clamp_byte(b * factor), a)


def blend(c1: tuple[int, int, int, int], c2: tuple[int, int, int, int], t: float) -> tuple[int, int, int, int]:
    return (
        clamp_byte(c1[0] + (c2[0] - c1[0]) * t),
        clamp_byte(c1[1] + (c2[1] - c1[1]) * t),
        clamp_byte(c1[2] + (c2[2] - c1[2]) * t),
        clamp_byte(c1[3] + (c2[3] - c1[3]) * t),
    )


@dataclass
class CubeSpec:
    name: str
    frm: tuple[float, float, float]
    to: tuple[float, float, float]
    uv: tuple[int, int]
    color: tuple[int, int, int, int] = (200, 200, 200, 255)
    accent: tuple[int, int, int, int] | None = None
    inflate: float = 0.0
    rotation: tuple[float, float, float] = (0.0, 0.0, 0.0)
    origin: tuple[float, float, float] | None = None
    mirror: bool = False
    pattern: str = "shaded"  # shaded, face_villager, face_baby, face_zombie, face_llama, face_golem, stripe, metal, fur, emissive
    emissive_color: tuple[int, int, int, int] | None = None


@dataclass
class BoneSpec:
    name: str
    origin: tuple[float, float, float]
    rotation: tuple[float, float, float] = (0.0, 0.0, 0.0)
    emissive: bool = False
    cubes: list[CubeSpec] = field(default_factory=list)
    children: list["BoneSpec"] = field(default_factory=list)


class ShelfPacker:
    """Simple deterministic shelf UV packer ensuring zero UV overlap inside texture bounds."""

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
    override_color: tuple[int, int, int, int] | None = None,
    override_accent: tuple[int, int, int, int] | None = None,
    emissive_only: bool = False,
) -> None:
    if emissive_only and cube.emissive_color is None:
        return
    base = cube.emissive_color if emissive_only else (override_color or cube.color)
    if base is None:
        return
    accent = override_accent if override_accent is not None else (cube.accent or shade(base, 0.82))

    u, v = cube.uv
    dx = max(1, int(math.ceil(abs(cube.to[0] - cube.frm[0]))))
    dy = max(1, int(math.ceil(abs(cube.to[1] - cube.frm[1]))))
    dz = max(1, int(math.ceil(abs(cube.to[2] - cube.frm[2]))))

    # Also support Minecraft's floor() UV stride for sub-pixel thin detail cards
    fdx = int(math.floor(abs(cube.to[0] - cube.frm[0])))
    fdy = int(math.floor(abs(cube.to[1] - cube.frm[1])))
    fdz = int(math.floor(abs(cube.to[2] - cube.frm[2])))

    px = img.load()
    w_img, h_img = img.size

    def put(x: int, y: int, col: tuple[int, int, int, int]) -> None:
        if 0 <= x < w_img and 0 <= y < h_img:
            px[x, y] = col

    def fill_rect(x0: int, y0: int, rw: int, rh: int, col: tuple[int, int, int, int], noise_mod: bool = True) -> None:
        for yy in range(rh):
            for xx in range(rw):
                c = col
                if noise_mod and not emissive_only:
                    h = ((x0 + xx) * 37 + (y0 + yy) * 73) & 7
                    if h == 0:
                        c = shade(col, 1.05)
                    elif h == 5:
                        c = shade(col, 0.94)
                put(x0 + xx, y0 + yy, c)

    # Fill entire bounding box first (guarantees zero transparent seams on sub-pixel cubes)
    total_w = 2 * dz + 2 * dx
    total_h = dz + dy
    fill_rect(u, v, total_w, total_h, base, noise_mod=not emissive_only)

    if emissive_only:
        return

    # Minecraft standard box-UV face shading
    # Top (+Y_bb)
    fill_rect(u + fdz, v, dx, dz, shade(base, 1.08))
    # Bottom (-Y_bb)
    fill_rect(u + fdz + max(1, fdx), v, dx, dz, shade(base, 0.78))
    # Right (-X_mc)
    fill_rect(u, v + fdz, dz, dy, shade(base, 0.94))
    # Front (-Z_mc)
    fx0, fy0 = u + fdz, v + fdz
    fill_rect(fx0, fy0, dx, dy, base)
    # Left (+X_mc)
    fill_rect(u + fdz + max(1, fdx), v + fdz, dz, dy, shade(base, 0.92))
    # Back (+Z_mc)
    fill_rect(u + fdz + max(1, fdx) + fdz, v + fdz, dx, dy, shade(base, 0.88))

    # Pattern accents on front/sides
    if cube.pattern == "stripe" and dy >= 3:
        # Horizontal trim band along bottom edge + belt stripe
        fill_rect(u, v + fdz + dy - 2, total_w, 2, accent)
        if dy >= 8:
            fill_rect(u, v + fdz + dy // 2, total_w, 1, accent)
    elif cube.pattern == "metal":
        # Subtle forged border & corner rivets
        for rx, ry in [(fx0, fy0), (fx0 + dx - 1, fy0), (fx0, fy0 + dy - 1), (fx0 + dx - 1, fy0 + dy - 1)]:
            put(rx, ry, shade(base, 1.20))
        if dy >= 4:
            fill_rect(fx0, fy0 + dy - 1, dx, 1, shade(base, 0.75), noise_mod=False)
    elif cube.pattern == "fur":
        # Frosted fluffy edge flecks
        for xx in range(total_w):
            if xx % 2 == 0:
                put(u + xx, v + fdz + dy - 1, accent)
            else:
                put(u + xx, v + fdz + max(0, dy - 2), shade(accent, 0.92))
    elif cube.pattern in ("face_villager", "face_baby", "face_zombie"):
        # Paint clean eye sclera sockets right behind the animated pupils/eyelids!
        sclera = (242, 240, 234, 255) if cube.pattern != "face_zombie" else (196, 206, 178, 255)
        eye_y = fy0 + (5 if cube.pattern == "face_villager" else (4 if cube.pattern == "face_baby" else 5))
        # Eye sockets at x = 1..2 (right eye) and x = 5..6 (left eye) on 8px wide head
        if dx >= 8 and dy >= 8:
            fill_rect(fx0 + 1, eye_y, 2, 2, sclera, noise_mod=False)
            fill_rect(fx0 + 5, eye_y, 2, 2, sclera, noise_mod=False)
            # Subtle mouth shadow beneath nose
            put(fx0 + 3, min(fy0 + dy - 1, eye_y + 3), shade(base, 0.78))
            put(fx0 + 4, min(fy0 + dy - 1, eye_y + 3), shade(base, 0.78))
            # Cheek warmth
            cheek = blend(base, (218, 128, 114, 255), 0.16) if cube.pattern != "face_zombie" else shade(base, 0.86)
            put(fx0 + 1, min(fy0 + dy - 1, eye_y + 2), cheek)
            put(fx0 + 6, min(fy0 + dy - 1, eye_y + 2), cheek)
    elif cube.pattern == "face_llama":
        if dx >= 4 and dy >= 4:
            sclera = (245, 242, 236, 255)
            put(fx0 + 1, fy0 + 2, sclera)
            put(fx0 + dx - 2, fy0 + 2, sclera)
    elif cube.pattern == "face_golem":
        if dx >= 8 and dy >= 8:
            socket = (52, 46, 44, 255)
            fill_rect(fx0 + 1, fy0 + 5, 2, 1, socket, noise_mod=False)
            fill_rect(fx0 + 5, fy0 + 5, 2, 1, socket, noise_mod=False)
            # Subtle vine trace on forehead corner
            put(fx0 + 6, fy0 + 1, (82, 128, 66, 255))
            put(fx0 + 7, fy0 + 2, (74, 118, 58, 255))


def render_texture(
    tex_w: int,
    tex_h: int,
    cubes: list[CubeSpec],
    palette_overrides: dict[str, tuple[int, int, int, int]] | None = None,
    accent_overrides: dict[str, tuple[int, int, int, int]] | None = None,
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
    skin=(198, 146, 114, 255),
    robe=(134, 90, 58, 255),
    trim=(176, 132, 86, 255),
    eye_color=(48, 122, 74, 255),
    brow_color=(98, 64, 42, 255),
    zombie: bool = False,
) -> list[BoneSpec]:
    # Head sits at y_bb = 24..34; eyes at y_bb = 27..29 on front face z_bb = -4
    face_pat = "face_zombie" if zombie else "face_villager"
    head_children: list[BoneSpec] = [
        BoneSpec(
            "nose",
            origin=(0.0, 26.0, -4.0),
            cubes=[CubeSpec("nose", (-1.0, 23.0, -6.0), (1.0, 27.0, -4.0), (0, 0), shade(skin, 0.94))],
        ),
        # Eyelids pivot at TOP of eye socket (y_bb = 29.0) so yScale stretches downward
        BoneSpec(
            "right_eyelid",
            origin=(2.0, 29.0, -4.08),
            cubes=[CubeSpec("eyelid_r", (1.0, 27.0, -4.22), (3.0, 29.0, -4.02), (0, 0), shade(skin, 0.88))],
        ),
        BoneSpec(
            "left_eyelid",
            origin=(-2.0, 29.0, -4.08),
            cubes=[CubeSpec("eyelid_l", (-3.0, 27.0, -4.22), (-1.0, 29.0, -4.02), (0, 0), shade(skin, 0.88))],
        ),
        # Pupils sit slightly proud of front face (behind eyelid plane when closed)
        BoneSpec(
            "right_pupil",
            origin=(2.0, 28.0, -4.05),
            cubes=[CubeSpec("pupil_r", (1.5, 27.3, -4.16), (2.5, 28.7, -4.01), (0, 0), eye_color)],
        ),
        BoneSpec(
            "left_pupil",
            origin=(-2.0, 28.0, -4.05),
            cubes=[CubeSpec("pupil_l", (-2.5, 27.3, -4.16), (-1.5, 28.7, -4.01), (0, 0), eye_color)],
        ),
        # Expressive eyebrows
        BoneSpec(
            "right_eyebrow",
            origin=(2.0, 29.5, -4.15),
            cubes=[CubeSpec("brow_r", (0.8, 29.1, -4.45), (3.4, 30.1, -4.0), (0, 0), brow_color)],
        ),
        BoneSpec(
            "left_eyebrow",
            origin=(-2.0, 29.5, -4.15),
            cubes=[CubeSpec("brow_l", (-3.4, 29.1, -4.45), (-0.8, 30.1, -4.0), (0, 0), brow_color)],
        ),
    ]

    if zombie:
        head_children.append(
            BoneSpec(
                "emissive_eyes",
                origin=(0.0, 28.0, -4.10),
                emissive=True,
                cubes=[
                    CubeSpec("emissive_eye_r", (1.3, 27.4, -4.20), (2.7, 28.6, -4.05), (0, 0), (0, 0, 0, 0), emissive_color=(160, 255, 110, 255)),
                    CubeSpec("emissive_eye_l", (-2.7, 27.4, -4.20), (-1.3, 28.6, -4.05), (0, 0), (0, 0, 0, 0), emissive_color=(160, 255, 110, 255)),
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
            CubeSpec("torso", (-4.0, 12.0, -3.0), (4.0, 24.0, 3.0), (0, 0), robe, accent=trim, pattern="stripe"),
            CubeSpec("robe_hem", (-4.0, 6.0, -3.0), (4.0, 12.0, 3.0), (0, 0), shade(robe, 0.92), accent=trim, inflate=0.25, pattern="stripe"),
        ],
    )

    upper_children: list[BoneSpec] = [body, head]
    if zombie:
        upper_children.extend([
            BoneSpec(
                "right_arm",
                origin=(5.0, 22.0, 0.0),
                cubes=[CubeSpec("arm_r", (4.0, 12.0, -2.0), (8.0, 24.0, 2.0), (0, 0), robe, accent=skin, pattern="stripe")],
            ),
            BoneSpec(
                "left_arm",
                origin=(-5.0, 22.0, 0.0),
                cubes=[CubeSpec("arm_l", (-8.0, 12.0, -2.0), (-4.0, 24.0, 2.0), (0, 0), robe, accent=skin, pattern="stripe")],
            ),
        ])
    else:
        upper_children.append(
            BoneSpec(
                "arms",
                origin=(0.0, 21.0, -1.0),
                rotation=(43.0, 0.0, 0.0),
                cubes=[
                    CubeSpec("sleeve_r", (4.0, 14.0, -3.0), (8.0, 22.0, 1.0), (0, 0), robe, accent=trim, pattern="stripe"),
                    CubeSpec("sleeve_l", (-8.0, 14.0, -3.0), (-4.0, 22.0, 1.0), (0, 0), robe, accent=trim, pattern="stripe"),
                    CubeSpec("forearms", (-4.0, 14.0, -3.0), (4.0, 18.0, 1.0), (0, 0), shade(robe, 0.90), accent=trim, pattern="stripe"),
                ],
            )
        )

    upper_body = BoneSpec("upper_body", origin=(0.0, 12.0, 0.0), children=upper_children)
    right_leg = BoneSpec(
        "right_leg",
        origin=(2.0, 12.0, 0.0),
        cubes=[CubeSpec("leg_r", (0.0, 0.0, -2.0), (4.0, 12.0, 2.0), (0, 0), shade(robe, 0.72))],
    )
    left_leg = BoneSpec(
        "left_leg",
        origin=(-2.0, 12.0, 0.0),
        cubes=[CubeSpec("leg_l", (-4.0, 0.0, -2.0), (0.0, 12.0, 2.0), (0, 0), shade(robe, 0.72))],
    )

    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[upper_body, right_leg, left_leg])]


def make_villager_baby_bones(
    skin=(206, 156, 124, 255),
    robe=(142, 102, 72, 255),
    trim=(186, 144, 98, 255),
    eye_color=(56, 134, 86, 255),
    brow_color=(104, 70, 48, 255),
    zombie: bool = False,
) -> list[BoneSpec]:
    # True 26.4.1 1:1 baby scale (16px tall, feet cleanly at y=0)
    face_pat = "face_zombie" if zombie else "face_baby"
    head_children: list[BoneSpec] = [
        BoneSpec(
            "nose",
            origin=(0.0, 10.0, -3.5),
            cubes=[CubeSpec("nose", (-1.0, 8.2, -5.0), (1.0, 10.6, -3.5), (0, 0), shade(skin, 0.94))],
        ),
        BoneSpec(
            "right_eyelid",
            origin=(2.0, 12.0, -3.56),
            cubes=[CubeSpec("eyelid_r", (1.0, 10.2, -3.72), (3.0, 12.0, -3.52), (0, 0), shade(skin, 0.88))],
        ),
        BoneSpec(
            "left_eyelid",
            origin=(-2.0, 12.0, -3.56),
            cubes=[CubeSpec("eyelid_l", (-3.0, 10.2, -3.72), (-1.0, 12.0, -3.52), (0, 0), shade(skin, 0.88))],
        ),
        BoneSpec(
            "right_pupil",
            origin=(2.0, 11.1, -3.54),
            cubes=[CubeSpec("pupil_r", (1.5, 10.5, -3.66), (2.5, 11.7, -3.51), (0, 0), eye_color)],
        ),
        BoneSpec(
            "left_pupil",
            origin=(-2.0, 11.1, -3.54),
            cubes=[CubeSpec("pupil_l", (-2.5, 10.5, -3.66), (-1.5, 11.7, -3.51), (0, 0), eye_color)],
        ),
        # Compact safely clamped baby eyebrows
        BoneSpec(
            "right_eyebrow",
            origin=(2.0, 12.4, -3.62),
            cubes=[CubeSpec("brow_r", (1.0, 12.1, -3.88), (3.1, 12.9, -3.52), (0, 0), brow_color)],
        ),
        BoneSpec(
            "left_eyebrow",
            origin=(-2.0, 12.4, -3.62),
            cubes=[CubeSpec("brow_l", (-3.1, 12.1, -3.88), (-1.0, 12.9, -3.52), (0, 0), brow_color)],
        ),
    ]
    if zombie:
        head_children.append(
            BoneSpec(
                "emissive_eyes",
                origin=(0.0, 11.1, -3.58),
                emissive=True,
                cubes=[
                    CubeSpec("emissive_eye_r", (1.3, 10.6, -3.69), (2.7, 11.6, -3.54), (0, 0), (0, 0, 0, 0), emissive_color=(160, 255, 110, 255)),
                    CubeSpec("emissive_eye_l", (-2.7, 10.6, -3.69), (-1.3, 11.6, -3.54), (0, 0), (0, 0, 0, 0), emissive_color=(160, 255, 110, 255)),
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
        cubes=[CubeSpec("torso", (-2.5, 3.0, -2.0), (2.5, 8.2, 2.0), (0, 0), robe, accent=trim, pattern="stripe")],
    )

    upper_children: list[BoneSpec] = [body, head]
    if zombie:
        upper_children.extend([
            BoneSpec("right_arm", origin=(3.0, 7.5, 0.0), cubes=[CubeSpec("arm_r", (2.5, 3.5, -1.0), (4.5, 8.0, 1.0), (0, 0), robe)]),
            BoneSpec("left_arm", origin=(-3.0, 7.5, 0.0), cubes=[CubeSpec("arm_l", (-4.5, 3.5, -1.0), (-2.5, 8.0, 1.0), (0, 0), robe)]),
        ])
    else:
        upper_children.append(
            BoneSpec(
                "arms",
                origin=(0.0, 6.8, -0.6),
                rotation=(45.0, 0.0, 0.0),
                cubes=[
                    CubeSpec("sleeve_r", (2.4, 4.0, -1.6), (4.2, 7.2, 0.4), (0, 0), robe),
                    CubeSpec("sleeve_l", (-4.2, 4.0, -1.6), (-2.4, 7.2, 0.4), (0, 0), robe),
                    CubeSpec("forearms", (-2.4, 4.0, -1.6), (2.4, 5.8, 0.4), (0, 0), shade(robe, 0.90), accent=trim, pattern="stripe"),
                ],
            )
        )

    upper_body = BoneSpec("upper_body", origin=(0.0, 3.0, 0.0), children=upper_children)
    right_leg = BoneSpec("right_leg", origin=(1.2, 3.0, 0.0), cubes=[CubeSpec("leg_r", (0.2, 0.0, -1.0), (2.2, 3.2, 1.0), (0, 0), shade(robe, 0.72))])
    left_leg = BoneSpec("left_leg", origin=(-1.2, 3.0, 0.0), cubes=[CubeSpec("leg_l", (-2.2, 0.0, -1.0), (-0.2, 3.2, 1.0), (0, 0), shade(robe, 0.72))])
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
# 2. ALL 13 CLEAN-ROOM 3D PROFESSION GEAR SETS
# ---------------------------------------------------------------------------

def build_profession_models() -> dict[str, tuple[list[BoneSpec], bool]]:
    """Returns mapping of profession_id -> (bones, has_emissive)."""
    profs: dict[str, tuple[list[BoneSpec], bool]] = {}

    # 1. Armorer: forged visor helmet + shoulder pauldrons + forge belt
    profs["armorer"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("visor_band", (-4.4, 30.0, -4.4), (4.4, 32.0, 4.4), (0, 0), (108, 114, 122, 255), pattern="metal"),
                CubeSpec("visor_plate", (-4.6, 29.0, -5.2), (4.6, 33.4, -3.8), (0, 0), (138, 146, 156, 255), rotation=(-18.0, 0.0, 0.0), origin=(0.0, 31.5, -4.0), pattern="metal"),
            ],
            body_cubes=[
                CubeSpec("pauldron_r", (3.6, 21.0, -3.6), (7.2, 24.8, 3.6), (0, 0), (118, 124, 134, 255), pattern="metal"),
                CubeSpec("pauldron_l", (-7.2, 21.0, -3.6), (-3.6, 24.8, 3.6), (0, 0), (118, 124, 134, 255), pattern="metal"),
                CubeSpec("forge_belt", (-4.4, 11.8, -3.4), (4.4, 14.0, 3.4), (0, 0), (88, 62, 44, 255), accent=(212, 178, 84, 255), pattern="stripe"),
            ],
        ),
        False,
    )

    # 2. Butcher: crimson headband + crisp apron + hip cleaver sheath
    profs["butcher"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("headband", (-4.3, 30.2, -4.3), (4.3, 32.2, 4.3), (0, 0), (186, 52, 48, 255), accent=(235, 224, 214, 255), pattern="stripe"),
                CubeSpec("knot", (-1.0, 29.5, 4.0), (1.0, 32.0, 5.2), (0, 0), (170, 44, 42, 255)),
            ],
            body_children=[
                BoneSpec("apron", origin=(0.0, 22.0, -3.2), cubes=[CubeSpec("apron_cloth", (-3.8, 8.5, -3.7), (3.8, 22.0, -3.0), (0, 0), (236, 232, 226, 255), accent=(182, 54, 50, 255), pattern="stripe")]),
                BoneSpec("pouch", origin=(4.2, 13.0, 0.0), cubes=[CubeSpec("cleaver_sheath", (4.0, 9.0, -1.4), (5.2, 14.0, 1.4), (0, 0), (102, 72, 48, 255), accent=(185, 192, 198, 255), pattern="metal")]),
            ],
        ),
        False,
    )

    # 3. Cartographer: open brass monocle ring + headband strap + diagonal map tube + leather satchel
    profs["cartographer"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("monocle_strap", (-4.3, 28.8, -4.3), (4.3, 29.8, 4.3), (0, 0), (112, 78, 46, 255)),
                CubeSpec("monocle_top", (0.7, 29.0, -4.9), (3.4, 29.5, -4.1), (0, 0), (222, 182, 74, 255), pattern="metal"),
                CubeSpec("monocle_bot", (0.7, 26.5, -4.9), (3.4, 27.0, -4.1), (0, 0), (222, 182, 74, 255), pattern="metal"),
                CubeSpec("monocle_out", (2.9, 26.8, -4.9), (3.4, 29.2, -4.1), (0, 0), (222, 182, 74, 255), pattern="metal"),
                CubeSpec("monocle_in", (0.7, 26.8, -4.9), (1.2, 29.2, -4.1), (0, 0), (222, 182, 74, 255), pattern="metal"),
            ],
            body_cubes=[
                CubeSpec("map_tube", (-2.6, 13.0, 3.0), (2.6, 23.0, 5.4), (0, 0), (156, 114, 68, 255), accent=(232, 218, 184, 255), rotation=(0.0, 0.0, 24.0), origin=(0.0, 18.0, 4.2), pattern="stripe"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(-4.2, 13.5, 0.0), cubes=[CubeSpec("satchel", (-5.6, 9.5, -2.0), (-3.8, 14.0, 2.0), (0, 0), (132, 92, 54, 255), accent=(214, 182, 88, 255), pattern="stripe")]),
            ],
        ),
        False,
    )

    # 4. Cleric: raised royal collar + embroidered stole + glowing collar clasp rune (above crossed arms!)
    profs["cleric"] = (
        wrap_humanoid_gear(
            body_cubes=[
                CubeSpec("collar_back", (-4.8, 22.8, 2.2), (4.8, 27.6, 4.2), (0, 0), (124, 52, 152, 255), accent=(234, 198, 78, 255), pattern="stripe"),
                CubeSpec("collar_r", (3.8, 22.8, -2.2), (5.0, 26.8, 3.4), (0, 0), (124, 52, 152, 255), accent=(234, 198, 78, 255), pattern="stripe"),
                CubeSpec("collar_l", (-5.0, 22.8, -2.2), (-3.8, 26.8, 3.4), (0, 0), (124, 52, 152, 255), accent=(234, 198, 78, 255), pattern="stripe"),
                CubeSpec("stole", (-2.6, 9.5, -3.5), (2.6, 23.6, -3.0), (0, 0), (138, 58, 168, 255), accent=(238, 202, 82, 255), pattern="stripe"),
            ],
            body_children=[
                BoneSpec(
                    "emissive_rune",
                    origin=(0.0, 22.2, -3.7),
                    emissive=True,
                    cubes=[
                        CubeSpec("rune_clasp", (-1.1, 21.1, -4.1), (1.1, 23.1, -3.4), (0, 0), (0, 0, 0, 0), emissive_color=(232, 130, 255, 255)),
                        CubeSpec("rune_hem", (-1.0, 10.6, -3.9), (1.0, 12.2, -3.3), (0, 0), (0, 0, 0, 0), emissive_color=(218, 110, 255, 255)),
                    ],
                ),
            ],
        ),
        True,
    )

    # 5. Farmer: iconic wide-brimmed straw sunhat + hip seed pouch
    profs["farmer"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("straw_brim", (-7.0, 31.2, -7.0), (7.0, 32.4, 7.0), (0, 0), (218, 188, 108, 255), accent=(182, 148, 74, 255), pattern="stripe"),
                CubeSpec("straw_crown", (-4.5, 32.4, -4.5), (4.5, 35.6, 4.5), (0, 0), (226, 196, 114, 255), accent=(176, 56, 48, 255), pattern="stripe"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(4.2, 13.0, 0.0), cubes=[CubeSpec("seed_pouch", (3.8, 9.5, -1.8), (5.8, 13.5, 1.8), (0, 0), (156, 118, 72, 255), accent=(198, 168, 96, 255), pattern="stripe")]),
            ],
        ),
        False,
    )

    # 6. Fisherman: angled bucket hat with red/white lure + back wicker creel
    profs["fisherman"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("bucket_brim", (-5.6, 31.0, -5.6), (5.6, 32.2, 5.6), (0, 0), (104, 124, 132, 255), pattern="stripe"),
                CubeSpec("bucket_top", (-4.4, 32.2, -4.4), (4.4, 35.0, 4.4), (0, 0), (92, 112, 122, 255), accent=(64, 82, 92, 255), pattern="stripe"),
                CubeSpec("bobber", (4.5, 31.8, -2.5), (5.7, 33.4, -1.3), (0, 0), (218, 62, 54, 255), accent=(242, 240, 236, 255), pattern="stripe"),
            ],
            body_cubes=[
                CubeSpec("creel", (-3.2, 12.5, 3.0), (3.2, 20.5, 6.4), (0, 0), (174, 134, 82, 255), accent=(128, 92, 50, 255), pattern="stripe"),
            ],
        ),
        False,
    )

    # 7. Fletcher: forest ranger cap with feather + back arrow quiver
    profs["fletcher"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("cap", (-4.5, 31.2, -4.6), (4.5, 34.8, 4.6), (0, 0), (104, 126, 76, 255), accent=(148, 108, 62, 255), pattern="stripe"),
                CubeSpec("feather", (4.3, 33.0, -0.8), (5.5, 37.8, 1.2), (0, 0), (236, 224, 198, 255), accent=(196, 68, 58, 255), rotation=(-14.0, 0.0, -18.0), origin=(4.6, 33.0, 0.0), pattern="stripe"),
            ],
            body_cubes=[
                CubeSpec("quiver", (-2.0, 12.5, 3.0), (2.0, 22.5, 6.0), (0, 0), (132, 88, 52, 255), accent=(194, 152, 86, 255), rotation=(0.0, 0.0, -22.0), origin=(0.0, 17.5, 4.5), pattern="stripe"),
                CubeSpec("fletching", (-1.4, 22.2, 3.4), (1.4, 25.0, 5.6), (0, 0), (236, 232, 224, 255), rotation=(0.0, 0.0, -22.0), origin=(0.0, 17.5, 4.5)),
            ],
        ),
        False,
    )

    # 8. Leatherworker: heavy tanned apron + rolled hide pack
    profs["leatherworker"] = (
        wrap_humanoid_gear(
            body_cubes=[
                CubeSpec("hide_roll", (-4.2, 12.5, 3.0), (4.2, 16.5, 6.2), (0, 0), (154, 102, 58, 255), accent=(96, 62, 34, 255), pattern="stripe"),
            ],
            body_children=[
                BoneSpec("apron", origin=(0.0, 22.0, -3.2), cubes=[CubeSpec("leather_apron", (-4.0, 8.0, -3.8), (4.0, 22.2, -3.0), (0, 0), (144, 86, 48, 255), accent=(94, 54, 28, 255), pattern="stripe")]),
                BoneSpec("pouch", origin=(4.2, 13.0, 0.0), cubes=[CubeSpec("tool_pouch", (3.8, 10.0, -1.6), (5.4, 13.8, 1.6), (0, 0), (112, 68, 38, 255), accent=(206, 176, 86, 255), pattern="stripe")]),
            ],
        ),
        False,
    )

    # 9. Librarian: folded book hat + open wire spectacles + quill pouch
    profs["librarian"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("book_cover", (-4.6, 33.4, -4.8), (4.6, 35.8, 4.8), (0, 0), (158, 44, 48, 255), accent=(226, 192, 82, 255), pattern="stripe"),
                CubeSpec("book_pages", (-4.2, 32.8, -4.3), (4.2, 34.4, 4.3), (0, 0), (238, 228, 204, 255)),
                # Open wire spectacle frames leaving eyes clearly visible!
                CubeSpec("spec_bridge", (-0.8, 28.0, -4.75), (0.8, 28.5, -4.2), (0, 0), (212, 178, 86, 255), pattern="metal"),
                CubeSpec("spec_top_r", (0.7, 29.0, -4.75), (3.4, 29.45, -4.2), (0, 0), (212, 178, 86, 255), pattern="metal"),
                CubeSpec("spec_bot_r", (0.7, 26.6, -4.75), (3.4, 27.05, -4.2), (0, 0), (212, 178, 86, 255), pattern="metal"),
                CubeSpec("spec_out_r", (3.0, 26.8, -4.75), (3.45, 29.2, -4.2), (0, 0), (212, 178, 86, 255), pattern="metal"),
                CubeSpec("spec_top_l", (-3.4, 29.0, -4.75), (-0.7, 29.45, -4.2), (0, 0), (212, 178, 86, 255), pattern="metal"),
                CubeSpec("spec_bot_l", (-3.4, 26.6, -4.75), (-0.7, 27.05, -4.2), (0, 0), (212, 178, 86, 255), pattern="metal"),
                CubeSpec("spec_out_l", (-3.45, 26.8, -4.75), (-3.0, 29.2, -4.2), (0, 0), (212, 178, 86, 255), pattern="metal"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(-4.2, 13.0, 0.0), cubes=[CubeSpec("ink_pouch", (-5.4, 10.0, -1.5), (-3.8, 13.6, 1.5), (0, 0), (118, 44, 50, 255), accent=(232, 204, 96, 255), pattern="stripe")]),
            ],
        ),
        False,
    )

    # 10. Mason: stonecutter headband + asymmetric shoulder guard + chisel belt
    profs["mason"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("mason_band", (-4.3, 30.8, -4.3), (4.3, 32.6, 4.3), (0, 0), (132, 128, 124, 255), accent=(92, 88, 84, 255), pattern="metal"),
            ],
            body_cubes=[
                CubeSpec("shoulder_pad", (-6.2, 21.0, -3.4), (-3.6, 24.4, 3.4), (0, 0), (146, 138, 128, 255), pattern="metal"),
                CubeSpec("mason_belt", (-4.4, 11.8, -3.4), (4.4, 14.0, 3.4), (0, 0), (112, 82, 58, 255), accent=(172, 174, 178, 255), pattern="stripe"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(4.2, 13.0, 0.0), cubes=[CubeSpec("chisel_bag", (3.8, 9.6, -1.6), (5.5, 13.8, 1.6), (0, 0), (126, 98, 72, 255), accent=(168, 170, 174, 255), pattern="metal")]),
            ],
        ),
        False,
    )

    # 11. Shepherd: cuffed wool cap + fleece shawl wrap
    profs["shepherd"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("wool_cuff", (-4.6, 30.8, -4.6), (4.6, 32.8, 4.6), (0, 0), (236, 232, 224, 255), accent=(198, 188, 172, 255), pattern="fur"),
                CubeSpec("wool_crown", (-4.2, 32.8, -4.2), (4.2, 35.6, 4.2), (0, 0), (136, 92, 62, 255), pattern="stripe"),
                CubeSpec("pom", (-1.1, 35.4, -1.1), (1.1, 37.4, 1.1), (0, 0), (242, 238, 230, 255), pattern="fur"),
            ],
            body_cubes=[
                CubeSpec("shawl", (-5.0, 20.0, -3.8), (5.0, 24.2, 3.8), (0, 0), (232, 226, 214, 255), accent=(178, 142, 98, 255), pattern="fur"),
            ],
        ),
        False,
    )

    # 12. Toolsmith: brass workshop goggles + heavy smithing apron
    profs["toolsmith"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("goggle_strap", (-4.3, 30.8, -4.3), (4.3, 32.4, 4.3), (0, 0), (88, 66, 48, 255)),
                CubeSpec("goggle_r", (0.6, 30.2, -5.2), (3.6, 33.0, -4.0), (0, 0), (194, 152, 68, 255), accent=(118, 188, 206, 255), pattern="metal"),
                CubeSpec("goggle_l", (-3.6, 30.2, -5.2), (-0.6, 33.0, -4.0), (0, 0), (194, 152, 68, 255), accent=(118, 188, 206, 255), pattern="metal"),
            ],
            body_children=[
                BoneSpec("apron", origin=(0.0, 22.0, -3.2), cubes=[CubeSpec("smith_apron", (-3.9, 8.2, -3.7), (3.9, 22.2, -3.0), (0, 0), (68, 66, 70, 255), accent=(158, 162, 170, 255), pattern="metal")]),
                BoneSpec("pouch", origin=(4.2, 13.0, 0.0), cubes=[CubeSpec("hammer_loop", (3.9, 9.2, -1.4), (5.3, 13.8, 1.4), (0, 0), (118, 86, 54, 255), accent=(152, 158, 166, 255), pattern="metal")]),
            ],
        ),
        False,
    )

    # 13. Weaponsmith: eyepatch strap + riveted pauldron + whetstone pouch
    profs["weaponsmith"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("patch_strap", (-4.3, 28.4, -4.3), (4.3, 29.8, 4.3), (0, 0), (54, 52, 56, 255)),
                CubeSpec("eyepatch", (0.7, 26.8, -4.8), (3.5, 29.4, -4.0), (0, 0), (42, 40, 44, 255), accent=(168, 172, 178, 255), pattern="metal"),
            ],
            body_cubes=[
                CubeSpec("weapon_pauldron", (3.6, 20.6, -3.6), (7.4, 24.8, 3.6), (0, 0), (88, 92, 100, 255), pattern="metal"),
                CubeSpec("chest_strap", (-4.3, 13.0, -3.4), (4.3, 23.6, -2.9), (0, 0), (74, 58, 46, 255), accent=(176, 180, 188, 255), pattern="stripe"),
            ],
            body_children=[
                BoneSpec("pouch", origin=(-4.2, 13.0, 0.0), cubes=[CubeSpec("whetstone_case", (-5.5, 9.4, -1.6), (-3.8, 13.8, 1.6), (0, 0), (96, 98, 104, 255), pattern="metal")]),
            ],
        ),
        False,
    )

    # 14. Nitwit: iconic green slouch coat (folded shoulder collar, full coat tunic, lower skirt, loose hemp sash)
    profs["nitwit"] = (
        wrap_humanoid_gear(
            body_cubes=[
                CubeSpec("nitwit_collar", (-4.7, 21.4, -3.55), (4.7, 24.4, 3.55), (0, 0), (66, 134, 62, 255), accent=(106, 172, 88, 255), pattern="stripe"),
                CubeSpec("nitwit_coat_torso", (-4.4, 13.6, -3.4), (4.4, 21.6, 3.4), (0, 0), (54, 118, 50, 255), accent=(96, 160, 82, 255), pattern="stripe"),
                CubeSpec("nitwit_coat_skirt", (-4.45, 7.2, -3.45), (4.45, 13.6, 3.45), (0, 0), (58, 122, 54, 255), accent=(96, 160, 82, 255), pattern="stripe"),
                CubeSpec("nitwit_sash", (-4.6, 12.6, -3.6), (4.6, 14.2, 3.6), (0, 0), (178, 156, 114, 255), accent=(72, 138, 66, 255), pattern="stripe"),
            ],
        ),
        False,
    )

    return profs


# ---------------------------------------------------------------------------
# 3. VILLAGER BIOME 3D GEAR (including ICE_CAVES!)
# ---------------------------------------------------------------------------

def build_biome_gear_models() -> dict[str, tuple[list[BoneSpec], bool]]:
    models: dict[str, tuple[list[BoneSpec], bool]] = {}

    # Ice Caves adult: open fur-framed glacial parka hood + shoulder mantle + glowing frost crystal clasp!
    models["ice_caves"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("hood_top", (-4.8, 31.2, -4.4), (4.8, 34.9, 4.9), (0, 0), (74, 128, 168, 255), accent=(214, 238, 250, 255), pattern="fur"),
                CubeSpec("hood_back", (-4.8, 24.4, 2.2), (4.8, 31.4, 4.9), (0, 0), (68, 118, 158, 255), accent=(214, 238, 250, 255), pattern="fur"),
                CubeSpec("hood_side_r", (3.8, 24.4, -3.4), (4.9, 31.4, 2.6), (0, 0), (74, 128, 168, 255), pattern="fur"),
                CubeSpec("hood_side_l", (-4.9, 24.4, -3.4), (-3.8, 31.4, 2.6), (0, 0), (74, 128, 168, 255), pattern="fur"),
                # Fluffy white fur framing the face opening (never covering the face!)
                CubeSpec("fur_brow", (-5.0, 31.0, -5.0), (5.0, 33.0, -3.4), (0, 0), (228, 244, 252, 255), accent=(172, 218, 240, 255), pattern="fur"),
                CubeSpec("fur_cheek_r", (3.8, 24.4, -4.9), (5.0, 31.2, -3.3), (0, 0), (228, 244, 252, 255), accent=(172, 218, 240, 255), pattern="fur"),
                CubeSpec("fur_cheek_l", (-5.0, 24.4, -4.9), (-3.8, 31.2, -3.3), (0, 0), (228, 244, 252, 255), accent=(172, 218, 240, 255), pattern="fur"),
            ],
            body_cubes=[
                CubeSpec("glacial_mantle", (-5.2, 19.6, -3.6), (5.2, 24.4, 4.0), (0, 0), (68, 118, 158, 255), accent=(224, 244, 252, 255), pattern="fur"),
            ],
            body_children=[
                BoneSpec(
                    "emissive_frost",
                    origin=(0.0, 22.2, -3.9),
                    emissive=True,
                    cubes=[CubeSpec("frost_crystal", (-1.0, 21.1, -4.3), (1.0, 23.1, -3.5), (0, 0), (0, 0, 0, 0), emissive_color=(122, 242, 255, 255))],
                ),
            ],
        ),
        True,
    )

    # Ice Caves baby: cozy miniature open fur-framed hood + frost crystal pin
    models["ice_caves_baby"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("hood_top", (-4.5, 13.4, -3.9), (4.5, 16.6, 4.2), (0, 0), (74, 128, 168, 255), accent=(222, 242, 252, 255), pattern="fur"),
                CubeSpec("hood_back", (-4.5, 8.2, 1.8), (4.5, 13.6, 4.2), (0, 0), (68, 118, 158, 255), pattern="fur"),
                CubeSpec("fur_brow", (-4.7, 13.2, -4.3), (4.7, 14.6, -3.1), (0, 0), (228, 244, 252, 255), accent=(172, 218, 240, 255), pattern="fur"),
                CubeSpec("fur_cheek_r", (3.7, 8.2, -4.2), (4.7, 13.4, -3.0), (0, 0), (228, 244, 252, 255), pattern="fur"),
                CubeSpec("fur_cheek_l", (-4.7, 8.2, -4.2), (-3.7, 13.4, -3.0), (0, 0), (228, 244, 252, 255), pattern="fur"),
            ],
            body_children=[
                BoneSpec(
                    "emissive_frost",
                    origin=(0.0, 6.8, -2.2),
                    emissive=True,
                    cubes=[CubeSpec("frost_crystal", (-0.7, 6.0, -2.5), (0.7, 7.4, -2.0), (0, 0), (0, 0, 0, 0), emissive_color=(122, 242, 255, 255))],
                ),
            ],
            baby=True,
        ),
        True,
    )

    # Snow adult & baby: fur parka collar & winter hood
    models["snow"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("snow_hood", (-4.7, 30.8, -4.6), (4.7, 34.8, 4.8), (0, 0), (96, 134, 168, 255), accent=(238, 242, 246, 255), pattern="fur"),
            ],
            body_cubes=[
                CubeSpec("parka_collar", (-4.9, 20.6, -3.6), (4.9, 24.2, 3.8), (0, 0), (236, 240, 244, 255), accent=(196, 212, 224, 255), pattern="fur"),
            ],
        ),
        False,
    )
    models["snow_baby"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("snow_hood", (-4.4, 13.6, -3.9), (4.4, 16.5, 4.1), (0, 0), (96, 134, 168, 255), accent=(238, 242, 246, 255), pattern="fur"),
            ],
            baby=True,
        ),
        False,
    )

    # Desert adult & baby: layered sun-cloth headwrap
    models["desert"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("desert_wrap", (-4.6, 30.8, -4.6), (4.6, 34.6, 4.6), (0, 0), (222, 188, 118, 255), accent=(62, 138, 132, 255), pattern="stripe"),
                CubeSpec("wrap_tail", (-3.8, 24.4, 3.6), (3.8, 31.2, 4.9), (0, 0), (214, 178, 108, 255), accent=(62, 138, 132, 255), pattern="stripe"),
            ],
        ),
        False,
    )
    models["desert_baby"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("desert_wrap", (-4.4, 13.6, -3.9), (4.4, 16.4, 4.0), (0, 0), (222, 188, 118, 255), accent=(62, 138, 132, 255), pattern="stripe"),
            ],
            baby=True,
        ),
        False,
    )

    # Swamp adult & baby: iconic floating lily-leaf cap with lotus bud!
    models["swamp"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("lily_pad", (-5.4, 33.4, -5.4), (5.4, 34.6, 5.4), (0, 0), (76, 128, 62, 255), accent=(56, 102, 46, 255), pattern="stripe"),
                CubeSpec("lily_notch", (-1.4, 34.4, -2.0), (1.4, 36.2, 1.0), (0, 0), (222, 132, 178, 255), accent=(242, 198, 218, 255), pattern="stripe"),
            ],
            body_cubes=[
                CubeSpec("moss_shawl", (-4.7, 21.0, -3.5), (4.7, 24.0, 3.7), (0, 0), (78, 114, 62, 255), accent=(106, 86, 124, 255), pattern="fur"),
            ],
        ),
        False,
    )
    models["swamp_baby"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("lily_pad", (-4.8, 15.6, -4.4), (4.8, 16.6, 4.4), (0, 0), (76, 128, 62, 255), accent=(56, 102, 46, 255), pattern="stripe"),
                CubeSpec("lily_bud", (-1.0, 16.5, -1.2), (1.0, 17.9, 1.0), (0, 0), (222, 132, 178, 255)),
            ],
            baby=True,
        ),
        False,
    )

    # Taiga adult: warm fur-trimmed shoulder collar
    models["taiga"] = (
        wrap_humanoid_gear(
            body_cubes=[
                CubeSpec("taiga_fur", (-5.0, 20.6, -3.6), (5.0, 24.2, 3.8), (0, 0), (122, 86, 60, 255), accent=(214, 204, 192, 255), pattern="fur"),
            ],
        ),
        False,
    )

    # Jungle adult: woven leaf headband + diagonal vine sash
    models["jungle"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("leaf_band", (-4.4, 31.0, -4.4), (4.4, 32.8, 4.4), (0, 0), (78, 138, 62, 255), accent=(212, 172, 68, 255), pattern="stripe"),
            ],
            body_cubes=[
                CubeSpec("jungle_sash", (-4.4, 13.0, -3.4), (4.4, 23.2, 3.4), (0, 0), (144, 108, 62, 255), accent=(78, 146, 66, 255), pattern="stripe"),
            ],
        ),
        False,
    )

    # Savanna adult: woven terracotta & gold headband + beaded collar
    models["savanna"] = (
        wrap_humanoid_gear(
            head_cubes=[
                CubeSpec("savanna_band", (-4.4, 31.0, -4.4), (4.4, 33.0, 4.4), (0, 0), (188, 92, 54, 255), accent=(232, 186, 72, 255), pattern="stripe"),
            ],
            body_cubes=[
                CubeSpec("bead_collar", (-4.7, 21.6, -3.5), (4.7, 23.8, 3.6), (0, 0), (226, 178, 68, 255), accent=(182, 74, 48, 255), pattern="stripe"),
            ],
        ),
        False,
    )

    return models


def make_level_badge_bones() -> list[BoneSpec]:
    """Sculpted 3D profession rank belt buckle & hip medallion (Levels 1-5: Stone..Diamond)."""
    return wrap_humanoid_gear(
        body_cubes=[
            CubeSpec("belt_strap", (-4.45, 11.4, -3.45), (4.45, 13.2, 3.45), (0, 0), (84, 62, 44, 255), accent=(138, 104, 68, 255), pattern="stripe"),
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
# 4. WANDERING TRADER (3D Hood + Cloak + Backpack + Emissive Swinging Lantern)
# ---------------------------------------------------------------------------

def make_wandering_trader_bones(
    robe=(42, 86, 146, 255),
    trim=(224, 182, 72, 255),
    pack=(132, 86, 52, 255),
    lantern_glow=(255, 206, 104, 255),
    fur_trim: bool = False,
) -> list[BoneSpec]:
    base = make_villager_adult_bones(
        skin=(198, 148, 118, 255),
        robe=robe,
        trim=trim,
        eye_color=(46, 118, 132, 255),
        brow_color=(88, 58, 40, 255),
        zombie=False,
    )
    upper_body = base[0].children[0]
    body = upper_body.children[0]
    head = upper_body.children[1]

    # Layered 3D traveler hood on head
    head.cubes.extend([
        CubeSpec("hood_top", (-4.7, 30.2, -4.7), (4.7, 35.0, 5.0), (0, 0), shade(robe, 0.92), accent=trim, pattern="fur" if fur_trim else "stripe"),
        CubeSpec("hood_drape", (-4.7, 24.2, 3.2), (4.7, 30.6, 5.1), (0, 0), shade(robe, 0.86), accent=trim, pattern="stripe"),
    ])

    # Flowing cloak trailing from shoulders
    cloak = BoneSpec(
        "cloak",
        origin=(0.0, 23.0, 3.2),
        cubes=[CubeSpec("cloak_panel", (-4.6, 5.5, 3.0), (4.6, 23.2, 4.2), (0, 0), shade(robe, 0.88), accent=trim, pattern="fur" if fur_trim else "stripe")],
    )

    # Large 3D adventurer backpack + bedroll + hanging glowing lantern!
    lantern = BoneSpec(
        "lantern",
        origin=(-4.0, 18.0, 6.2),
        children=[
            BoneSpec(
                "lantern_frame",
                origin=(-4.0, 18.0, 6.2),
                cubes=[
                    CubeSpec("lantern_cap", (-5.4, 16.8, 5.0), (-2.6, 17.8, 7.4), (0, 0), (74, 72, 78, 255), pattern="metal"),
                    CubeSpec("lantern_base", (-5.4, 13.2, 5.0), (-2.6, 14.2, 7.4), (0, 0), (74, 72, 78, 255), pattern="metal"),
                ],
            ),
            BoneSpec(
                "emissive_lantern",
                origin=(-4.0, 15.5, 6.2),
                emissive=True,
                cubes=[CubeSpec("lantern_core", (-5.0, 14.2, 5.4), (-3.0, 16.8, 7.0), (0, 0), (0, 0, 0, 0), emissive_color=lantern_glow)],
            ),
        ],
    )

    backpack = BoneSpec(
        "backpack",
        origin=(0.0, 19.0, 3.6),
        cubes=[
            CubeSpec("pack_body", (-4.0, 12.0, 3.6), (4.0, 22.0, 8.8), (0, 0), pack, accent=trim, pattern="stripe"),
            CubeSpec("bedroll", (-4.8, 22.0, 3.8), (4.8, 25.4, 7.4), (0, 0), (186, 68, 62, 255) if not fur_trim else (196, 232, 246, 255), accent=trim, pattern="fur" if fur_trim else "stripe"),
            CubeSpec("side_pouch", (3.8, 13.0, 4.4), (5.6, 18.4, 8.0), (0, 0), shade(pack, 0.88), accent=trim, pattern="stripe"),
        ],
        children=[lantern],
    )

    body.children.extend([cloak, backpack])
    return base


# ---------------------------------------------------------------------------
# 5. ADULT & BABY TRADER LLAMAS + 3D SADDLEBAGS
# ---------------------------------------------------------------------------

def make_trader_llama_bones(
    coat=(226, 212, 182, 255),
    baby: bool = False,
) -> list[BoneSpec]:
    if baby:
        # Compact 1:1 baby llama (feet at y=0, total height ~19px)
        head_children = [
            BoneSpec("ear_right", origin=(1.6, 17.5, -4.5), cubes=[CubeSpec("ear_r", (0.8, 17.5, -5.2), (2.4, 20.0, -3.8), (0, 0), shade(coat, 0.92))]),
            BoneSpec("ear_left", origin=(-1.6, 17.5, -4.5), cubes=[CubeSpec("ear_l", (-2.4, 17.5, -5.2), (-0.8, 20.0, -3.8), (0, 0), shade(coat, 0.92))]),
            BoneSpec("right_eyelid", origin=(1.5, 16.3, -6.58), cubes=[CubeSpec("eyelid_r", (0.9, 15.2, -6.72), (2.1, 16.3, -6.52), (0, 0), shade(coat, 0.88))]),
            BoneSpec("left_eyelid", origin=(-1.5, 16.3, -6.58), cubes=[CubeSpec("eyelid_l", (-2.1, 15.2, -6.72), (-0.9, 16.3, -6.52), (0, 0), shade(coat, 0.88))]),
            BoneSpec("right_pupil", origin=(1.5, 15.7, -6.55), cubes=[CubeSpec("pupil_r", (1.2, 15.3, -6.66), (1.8, 16.1, -6.51), (0, 0), (42, 34, 28, 255))]),
            BoneSpec("left_pupil", origin=(-1.5, 15.7, -6.55), cubes=[CubeSpec("pupil_l", (-1.8, 15.3, -6.66), (-1.2, 16.1, -6.51), (0, 0), (42, 34, 28, 255))]),
            BoneSpec("right_eyebrow", origin=(1.5, 16.6, -6.60), cubes=[CubeSpec("brow_r", (0.8, 16.4, -6.82), (2.2, 17.0, -6.52), (0, 0), shade(coat, 0.65))]),
            BoneSpec("left_eyebrow", origin=(-1.5, 16.6, -6.60), cubes=[CubeSpec("brow_l", (-2.2, 16.4, -6.82), (-0.8, 17.0, -6.52), (0, 0), shade(coat, 0.65))]),
        ]
        head = BoneSpec(
            "head",
            origin=(0.0, 14.5, -4.5),
            cubes=[
                CubeSpec("skull", (-2.5, 14.0, -6.5), (2.5, 17.8, -2.5), (0, 0), coat, pattern="face_llama"),
                CubeSpec("muzzle", (-1.6, 14.0, -8.5), (1.6, 16.0, -6.5), (0, 0), shade(coat, 0.90)),
            ],
            children=head_children,
        )
        neck = BoneSpec(
            "neck",
            origin=(0.0, 9.5, -3.5),
            cubes=[CubeSpec("neck_col", (-2.0, 9.5, -5.5), (2.0, 14.6, -2.5), (0, 0), coat)],
            children=[head],
        )
        tail = BoneSpec("tail", origin=(0.0, 9.5, 4.5), cubes=[CubeSpec("tail_tuft", (-1.0, 7.5, 4.5), (1.0, 10.0, 6.2), (0, 0), shade(coat, 0.90))])
        body = BoneSpec(
            "body",
            origin=(0.0, 8.0, 0.0),
            cubes=[CubeSpec("torso", (-3.5, 5.8, -4.8), (3.5, 11.0, 4.8), (0, 0), coat, pattern="fur")],
            children=[neck, tail],
        )
        legs = [
            BoneSpec("right_front_leg", origin=(2.0, 6.0, -3.2), cubes=[CubeSpec("leg_rf", (1.0, 0.0, -4.2), (3.0, 6.2, -2.2), (0, 0), shade(coat, 0.85))]),
            BoneSpec("left_front_leg", origin=(-2.0, 6.0, -3.2), cubes=[CubeSpec("leg_lf", (-3.0, 0.0, -4.2), (-1.0, 6.2, -2.2), (0, 0), shade(coat, 0.85))]),
            BoneSpec("right_hind_leg", origin=(2.0, 6.0, 3.2), cubes=[CubeSpec("leg_rh", (1.0, 0.0, 2.2), (3.0, 6.2, 4.2), (0, 0), shade(coat, 0.85))]),
            BoneSpec("left_hind_leg", origin=(-2.0, 6.0, 3.2), cubes=[CubeSpec("leg_lh", (-3.0, 0.0, 2.2), (-1.0, 6.2, 4.2), (0, 0), shade(coat, 0.85))]),
        ]
        return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[body, *legs])]

    # Adult Trader Llama (feet at y=0, total height ~32px)
    head_children = [
        BoneSpec("ear_right", origin=(2.5, 29.5, -7.2), cubes=[CubeSpec("ear_r", (1.2, 29.5, -8.4), (3.6, 33.2, -6.2), (0, 0), shade(coat, 0.92))]),
        BoneSpec("ear_left", origin=(-2.5, 29.5, -7.2), cubes=[CubeSpec("ear_l", (-3.6, 29.5, -8.4), (-1.2, 33.2, -6.2), (0, 0), shade(coat, 0.92))]),
        BoneSpec("right_eyelid", origin=(2.2, 28.0, -10.58), cubes=[CubeSpec("eyelid_r", (1.2, 26.4, -10.74), (3.2, 28.0, -10.52), (0, 0), shade(coat, 0.88))]),
        BoneSpec("left_eyelid", origin=(-2.2, 28.0, -10.58), cubes=[CubeSpec("eyelid_l", (-3.2, 26.4, -10.74), (-1.2, 28.0, -10.52), (0, 0), shade(coat, 0.88))]),
        BoneSpec("right_pupil", origin=(2.2, 27.2, -10.55), cubes=[CubeSpec("pupil_r", (1.7, 26.6, -10.68), (2.7, 27.8, -10.51), (0, 0), (42, 34, 28, 255))]),
        BoneSpec("left_pupil", origin=(-2.2, 27.2, -10.55), cubes=[CubeSpec("pupil_l", (-2.7, 26.6, -10.68), (-1.7, 27.8, -10.51), (0, 0), (42, 34, 28, 255))]),
        BoneSpec("right_eyebrow", origin=(2.2, 28.4, -10.62), cubes=[CubeSpec("brow_r", (1.0, 28.1, -10.88), (3.4, 28.9, -10.52), (0, 0), shade(coat, 0.65))]),
        BoneSpec("left_eyebrow", origin=(-2.2, 28.4, -10.62), cubes=[CubeSpec("brow_l", (-3.4, 28.1, -10.88), (-1.0, 28.9, -10.52), (0, 0), shade(coat, 0.65))]),
    ]
    head = BoneSpec(
        "head",
        origin=(0.0, 25.0, -7.5),
        cubes=[
            CubeSpec("skull", (-4.0, 24.5, -10.5), (4.0, 29.8, -4.5), (0, 0), coat, pattern="face_llama"),
            CubeSpec("muzzle", (-2.4, 24.4, -14.0), (2.4, 27.4, -10.5), (0, 0), shade(coat, 0.90)),
        ],
        children=head_children,
    )
    neck = BoneSpec(
        "neck",
        origin=(0.0, 17.0, -6.5),
        cubes=[CubeSpec("neck_col", (-3.2, 16.5, -9.5), (3.2, 25.2, -4.5), (0, 0), coat, pattern="fur")],
        children=[head],
    )
    tail = BoneSpec("tail", origin=(0.0, 17.5, 8.5), cubes=[CubeSpec("tail_tuft", (-1.5, 13.5, 8.5), (1.5, 18.2, 11.0), (0, 0), shade(coat, 0.90), pattern="fur")])
    body = BoneSpec(
        "body",
        origin=(0.0, 15.0, 0.0),
        cubes=[CubeSpec("torso", (-6.0, 11.5, -8.5), (6.0, 20.5, 8.5), (0, 0), coat, pattern="fur")],
        children=[neck, tail],
    )
    legs = [
        BoneSpec("right_front_leg", origin=(3.5, 12.0, -5.5), cubes=[CubeSpec("leg_rf", (1.5, 0.0, -7.5), (5.5, 12.2, -3.5), (0, 0), shade(coat, 0.84))]),
        BoneSpec("left_front_leg", origin=(-3.5, 12.0, -5.5), cubes=[CubeSpec("leg_lf", (-5.5, 0.0, -7.5), (-1.5, 12.2, -3.5), (0, 0), shade(coat, 0.84))]),
        BoneSpec("right_hind_leg", origin=(3.5, 12.0, 5.5), cubes=[CubeSpec("leg_rh", (1.5, 0.0, 3.5), (5.5, 12.2, 7.5), (0, 0), shade(coat, 0.84))]),
        BoneSpec("left_hind_leg", origin=(-3.5, 12.0, 5.5), cubes=[CubeSpec("leg_lh", (-5.5, 0.0, 3.5), (-1.5, 12.2, 7.5), (0, 0), shade(coat, 0.84))]),
    ]
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[body, *legs])]


def make_trader_llama_gear_bones(
    blanket=(44, 88, 150, 255),
    trim=(228, 188, 76, 255),
    bag=(136, 92, 56, 255),
    lantern_glow=(255, 208, 108, 255),
    baby: bool = False,
    frost: bool = False,
) -> list[BoneSpec]:
    if baby:
        saddlebags = BoneSpec(
            "saddlebags",
            origin=(0.0, 8.0, 0.0),
            cubes=[CubeSpec("blanket", (-3.8, 6.4, -3.4), (3.8, 11.4, 3.4), (0, 0), blanket, accent=trim, pattern="stripe")],
            children=[
                BoneSpec("right_bag", origin=(3.8, 9.0, 0.0), cubes=[CubeSpec("bag_r", (3.6, 6.2, -2.4), (5.4, 9.6, 2.4), (0, 0), bag, accent=trim, pattern="stripe")]),
                BoneSpec("left_bag", origin=(-3.8, 9.0, 0.0), cubes=[CubeSpec("bag_l", (-5.4, 6.2, -2.4), (-3.6, 9.6, 2.4), (0, 0), bag, accent=trim, pattern="stripe")]),
            ],
        )
        return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 8.0, 0.0), children=[saddlebags])])]

    lantern = BoneSpec(
        "lantern",
        origin=(7.8, 14.0, -5.0),
        children=[
            BoneSpec("lantern_cap", origin=(7.8, 14.0, -5.0), cubes=[CubeSpec("cap", (6.8, 13.4, -6.0), (8.8, 14.2, -4.0), (0, 0), (74, 72, 78, 255), pattern="metal")]),
            BoneSpec(
                "emissive_lantern",
                origin=(7.8, 12.2, -5.0),
                emissive=True,
                cubes=[CubeSpec("core", (7.1, 11.2, -5.7), (8.5, 13.4, -4.3), (0, 0), (0, 0, 0, 0), emissive_color=lantern_glow)],
            ),
        ],
    )

    saddlebags = BoneSpec(
        "saddlebags",
        origin=(0.0, 15.0, 0.0),
        cubes=[
            CubeSpec("blanket", (-6.4, 12.2, -6.8), (6.4, 21.0, 6.8), (0, 0), blanket, accent=trim, pattern="fur" if frost else "stripe"),
            CubeSpec("rolled_rug", (-5.4, 21.0, 3.0), (5.4, 23.8, 6.2), (0, 0), (186, 68, 62, 255) if not frost else (196, 234, 248, 255), accent=trim, pattern="stripe"),
        ],
        children=[
            BoneSpec("right_bag", origin=(6.4, 17.5, 0.0), cubes=[CubeSpec("bag_r", (6.2, 10.5, -4.6), (9.6, 18.2, 4.6), (0, 0), bag, accent=trim, pattern="stripe")]),
            BoneSpec("left_bag", origin=(-6.4, 17.5, 0.0), cubes=[CubeSpec("bag_l", (-9.6, 10.5, -4.6), (-6.2, 18.2, 4.6), (0, 0), bag, accent=trim, pattern="stripe")]),
            lantern,
        ],
    )
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[BoneSpec("body", origin=(0.0, 15.0, 0.0), children=[saddlebags])])]


# ---------------------------------------------------------------------------
# 6. IRON GOLEM (3D Pauldrons, Collar, Moss Vines, Animated Face & Emissive Eyes)
# ---------------------------------------------------------------------------

def make_iron_golem_bones(
    iron=(206, 200, 192, 255),
    dark_iron=(152, 148, 144, 255),
    vine=(82, 130, 66, 255),
    eye_glow=(255, 122, 62, 255),
) -> list[BoneSpec]:
    head_children = [
        BoneSpec("nose", origin=(0.0, 35.0, -6.0), cubes=[CubeSpec("nose", (-1.2, 31.8, -8.2), (1.2, 36.0, -5.8), (0, 0), shade(iron, 0.90), pattern="metal")]),
        BoneSpec("right_eyelid", origin=(2.0, 37.2, -6.10), cubes=[CubeSpec("eyelid_r", (0.8, 35.6, -6.26), (3.2, 37.2, -6.04), (0, 0), dark_iron, pattern="metal")]),
        BoneSpec("left_eyelid", origin=(-2.0, 37.2, -6.10), cubes=[CubeSpec("eyelid_l", (-3.2, 35.6, -6.26), (-0.8, 37.2, -6.04), (0, 0), dark_iron, pattern="metal")]),
        BoneSpec("right_pupil", origin=(2.0, 36.4, -6.06), cubes=[CubeSpec("pupil_r", (1.4, 35.9, -6.18), (2.6, 36.9, -6.02), (0, 0), (196, 62, 48, 255))]),
        BoneSpec("left_pupil", origin=(-2.0, 36.4, -6.06), cubes=[CubeSpec("pupil_l", (-2.6, 35.9, -6.18), (-1.4, 36.9, -6.02), (0, 0), (196, 62, 48, 255))]),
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
        cubes=[CubeSpec("head", (-4.0, 31.0, -6.0), (4.0, 41.0, 2.0), (0, 0), iron, pattern="face_golem")],
        children=head_children,
    )

    body = BoneSpec(
        "body",
        origin=(0.0, 16.0, 0.0),
        cubes=[
            CubeSpec("chest", (-9.0, 20.0, -6.0), (9.0, 32.0, 5.0), (0, 0), iron, pattern="metal"),
            CubeSpec("waist", (-4.8, 15.0, -3.5), (4.8, 20.0, 3.0), (0, 0), dark_iron, pattern="metal"),
            # 3D forged shoulder collar & organic stepped moss vine reliefs
            CubeSpec("collar_guard", (-6.0, 31.6, 2.0), (6.0, 34.4, 5.4), (0, 0), dark_iron, pattern="metal"),
            CubeSpec("pauldron_r", (7.8, 27.6, -5.8), (13.4, 33.0, 4.8), (0, 0), dark_iron, pattern="metal"),
            CubeSpec("pauldron_l", (-13.4, 27.6, -5.8), (-7.8, 33.0, 4.8), (0, 0), dark_iron, pattern="metal"),
            CubeSpec("vine_chest_a", (-8.6, 28.4, -6.4), (-5.2, 31.6, -5.8), (0, 0), vine, accent=(108, 158, 82, 255), pattern="fur"),
            CubeSpec("vine_chest_b", (-6.6, 25.0, -6.4), (-3.8, 29.0, -5.8), (0, 0), shade(vine, 0.92), accent=(108, 158, 82, 255), pattern="fur"),
            CubeSpec("vine_chest_c", (-5.0, 21.8, -6.35), (-2.8, 25.4, -5.85), (0, 0), shade(vine, 0.86), accent=(108, 158, 82, 255), pattern="fur"),
            CubeSpec("vine_shoulder", (4.8, 28.4, 4.7), (8.6, 32.0, 5.5), (0, 0), vine, accent=(108, 158, 82, 255), pattern="fur"),
        ],
    )

    right_arm = BoneSpec(
        "right_arm",
        origin=(11.0, 30.0, 0.0),
        cubes=[
            CubeSpec("arm_r", (9.0, 3.0, -3.0), (13.0, 31.0, 3.0), (0, 0), iron, pattern="metal"),
            CubeSpec("gauntlet_r", (8.6, 3.0, -3.4), (13.4, 11.0, 3.4), (0, 0), dark_iron, pattern="metal"),
        ],
    )
    left_arm = BoneSpec(
        "left_arm",
        origin=(-11.0, 30.0, 0.0),
        cubes=[
            CubeSpec("arm_l", (-13.0, 3.0, -3.0), (-9.0, 31.0, 3.0), (0, 0), iron, pattern="metal"),
            CubeSpec("gauntlet_l", (-13.4, 3.0, -3.4), (-8.6, 11.0, 3.4), (0, 0), dark_iron, pattern="metal"),
        ],
    )

    upper_body = BoneSpec("upper_body", origin=(0.0, 16.0, 0.0), children=[body, head, right_arm, left_arm])
    right_leg = BoneSpec("right_leg", origin=(4.5, 16.0, 0.0), cubes=[CubeSpec("leg_r", (1.5, 0.0, -2.5), (7.5, 16.0, 2.5), (0, 0), iron, pattern="metal")])
    left_leg = BoneSpec("left_leg", origin=(-4.5, 16.0, 0.0), cubes=[CubeSpec("leg_l", (-7.5, 0.0, -2.5), (-1.5, 16.0, 2.5), (0, 0), iron, pattern="metal")])
    return [BoneSpec("root", origin=(0.0, 0.0, 0.0), children=[upper_body, right_leg, left_leg])]


def make_crackiness_overlay(tex_w: int, tex_h: int, cubes: list[CubeSpec], severity: int) -> Image.Image:
    """Generates a clean transparent crackiness overlay texture aligned to iron_golem UVs."""
    img = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)
    crack_dark = (34, 30, 30, 220)
    crack_edge = (96, 92, 88, 175)

    for idx, c in enumerate(cubes):
        if c.emissive_color is not None or c.name.startswith(("eyelid", "pupil", "brow", "vine")):
            continue
        u, v = c.uv
        dx = max(1, int(math.ceil(abs(c.to[0] - c.frm[0]))))
        dy = max(1, int(math.ceil(abs(c.to[1] - c.frm[1]))))
        dz = max(1, int(math.ceil(abs(c.to[2] - c.frm[2]))))
        if dx < 4 or dy < 4:
            continue
        fx0, fy0 = u + dz, v + dz
        num_lines = severity * 2
        for k in range(num_lines):
            x1 = fx0 + ((idx * 5 + k * 7) % max(1, dx - 1))
            y1 = fy0 + ((idx * 3 + k * 5) % max(1, dy - 1))
            x2 = min(fx0 + dx - 1, x1 + 2 + (k % 3))
            y2 = min(fy0 + dy - 1, y1 + 3 + ((idx + k) % 4))
            draw.line([(x1 + 1, y1), (x2 + 1, y2)], fill=crack_edge, width=1)
            draw.line([(x1, y1), (x2, y2)], fill=crack_dark, width=1)
    return img


def generate_mod_icon() -> None:
    img = Image.new("RGBA", (128, 128), (28, 44, 62, 255))
    draw = ImageDraw.Draw(img)
    # Warm teal-slate framed emblem with original geometric villager silhouette & emerald diamond
    draw.rectangle([4, 4, 123, 123], fill=(38, 60, 82, 255), outline=(222, 184, 84, 255), width=4)
    # Minimal stylized head + straw hat silhouette
    draw.rectangle([22, 34, 106, 46], fill=(224, 192, 108, 255))
    draw.rectangle([38, 20, 90, 36], fill=(214, 178, 94, 255))
    draw.rectangle([38, 32, 90, 36], fill=(182, 58, 52, 255))
    # Face
    draw.rectangle([40, 46, 88, 92], fill=(204, 152, 118, 255))
    # Friendly eyebrows
    draw.rectangle([46, 54, 60, 59], fill=(96, 62, 40, 255))
    draw.rectangle([68, 54, 82, 59], fill=(96, 62, 40, 255))
    # Eyes + emerald pupils
    draw.rectangle([47, 61, 59, 71], fill=(244, 242, 236, 255))
    draw.rectangle([69, 61, 81, 71], fill=(244, 242, 236, 255))
    draw.rectangle([51, 63, 57, 70], fill=(42, 148, 86, 255))
    draw.rectangle([71, 63, 77, 70], fill=(42, 148, 86, 255))
    # Nose
    draw.rectangle([58, 68, 70, 86], fill=(188, 134, 102, 255))
    # Robe shoulders + emerald clasp
    draw.rectangle([28, 92, 100, 120], fill=(56, 104, 146, 255))
    draw.polygon([(64, 96), (72, 106), (64, 116), (56, 106)], fill=(76, 224, 138, 255))

    RES_ICON.parent.mkdir(parents=True, exist_ok=True)
    img.save(RES_ICON, format="PNG")


def generate_all() -> tuple[int, int]:
    bb_count = 0
    tex_count = 0

    # --- 1. Villager adult & baby + 8 biome palettes (including ice_caves!) ---
    v_adult_bones = make_villager_adult_bones(zombie=False)
    v_adult_cubes = auto_pack_uvs(v_adult_bones, 128, 64)
    save_bbmodel("villager/adult.bbmodel", build_bbmodel_dict("villager_adult", 128, 64, v_adult_bones, {"mob": "villager", "age": "adult"}))
    bb_count += 1

    v_baby_bones = make_villager_baby_bones(zombie=False)
    v_baby_cubes = auto_pack_uvs(v_baby_bones, 64, 64)
    save_bbmodel("villager/baby.bbmodel", build_bbmodel_dict("villager_baby", 64, 64, v_baby_bones, {"mob": "villager", "age": "baby"}))
    bb_count += 1

    villager_biomes = {
        "plains": ((138, 94, 62, 255), (186, 142, 92, 255)),
        "desert": ((214, 174, 110, 255), (62, 144, 136, 255)),
        "jungle": ((136, 106, 62, 255), (76, 142, 68, 255)),
        "savanna": ((176, 86, 52, 255), (222, 174, 72, 255)),
        "snow": ((84, 124, 158, 255), (232, 238, 244, 255)),
        "swamp": ((96, 82, 112, 255), (86, 128, 72, 255)),
        "taiga": ((104, 76, 56, 255), (168, 56, 52, 255)),
        "ice_caves": ((62, 114, 156, 255), (174, 230, 248, 255)),
    }

    save_png("villager/villager_base.png", render_texture(128, 64, v_adult_cubes))
    save_png("villager/villager_baby.png", render_texture(64, 64, v_baby_cubes))
    tex_count += 2

    for bname, (robe, trim) in villager_biomes.items():
        ov = {
            "torso": robe,
            "robe_hem": shade(robe, 0.90),
            "sleeve_r": robe,
            "sleeve_l": robe,
            "forearms": shade(robe, 0.90),
            "leg_r": shade(robe, 0.72),
            "leg_l": shade(robe, 0.72),
        }
        ac = {k: trim for k in ov}
        save_png(f"villager/biome/{bname}.png", render_texture(128, 64, v_adult_cubes, ov, ac))
        save_png(f"villager/biome/{bname}_baby.png", render_texture(64, 64, v_baby_cubes, ov, ac))
        tex_count += 2

    # --- 2. All 13 Villager Profession 3D gear models & textures ---
    for prof_name, (bones, has_emissive) in build_profession_models().items():
        cubes = auto_pack_uvs(bones, 64, 64)
        save_bbmodel(
            f"villager/profession/{prof_name}.bbmodel",
            build_bbmodel_dict(f"villager_profession_{prof_name}", 64, 64, bones, {"mob": "villager", "profession": prof_name}),
        )
        bb_count += 1
        save_png(f"villager/profession/{prof_name}.png", render_texture(64, 64, cubes))
        tex_count += 1
        if has_emissive:
            save_png(f"villager/profession/{prof_name}_emissive.png", render_texture(64, 64, cubes, emissive_only=True))
            tex_count += 1

    # --- 3. Villager Biome 3D gear models (ice_caves, ice_caves_baby, snow, desert) ---
    for bgear_name, (bones, has_emissive) in build_biome_gear_models().items():
        tex_w = 128 if "ice_caves" in bgear_name else 64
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
        ("level_2_iron", (206, 212, 218, 255), None),
        ("level_3_gold", (236, 196, 68, 255), None),
        ("level_4_emerald", (72, 196, 108, 255), (84, 246, 132, 255)),
        ("level_5_diamond", (92, 214, 232, 255), (112, 248, 255, 255)),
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
    z_skin = (104, 146, 92, 255)
    z_robe = (94, 82, 66, 255)
    z_trim = (122, 112, 86, 255)
    z_adult_bones = make_villager_adult_bones(skin=z_skin, robe=z_robe, trim=z_trim, eye_color=(168, 52, 48, 255), brow_color=(64, 88, 56, 255), zombie=True)
    z_adult_cubes = auto_pack_uvs(z_adult_bones, 128, 64)
    save_bbmodel("zombie_villager/adult.bbmodel", build_bbmodel_dict("zombie_villager_adult", 128, 64, z_adult_bones, {"mob": "zombie_villager", "age": "adult"}))
    bb_count += 1

    z_baby_bones = make_villager_baby_bones(skin=z_skin, robe=z_robe, trim=z_trim, eye_color=(168, 52, 48, 255), brow_color=(64, 88, 56, 255), zombie=True)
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
            "leg_r": shade(tattered_robe, 0.72),
            "leg_l": shade(tattered_robe, 0.72),
        }
        ac = {k: tattered_trim for k in ov}
        save_png(f"zombie_villager/biome/{bname}.png", render_texture(128, 64, z_adult_cubes, ov, ac))
        save_png(f"zombie_villager/biome/{bname}_baby.png", render_texture(64, 64, z_baby_cubes, ov, ac))
        tex_count += 2

    # --- 5. Wandering Trader (default + desert + snow + ice_caves) ---
    wt_def_bones = make_wandering_trader_bones()
    wt_def_cubes = auto_pack_uvs(wt_def_bones, 128, 128)
    save_bbmodel("wandering_trader/default.bbmodel", build_bbmodel_dict("wandering_trader_default", 128, 128, wt_def_bones, {"mob": "wandering_trader", "variant": "default"}))
    bb_count += 1
    save_png("wandering_trader/default.png", render_texture(128, 128, wt_def_cubes))
    save_png("wandering_trader/default_emissive.png", render_texture(128, 128, wt_def_cubes, emissive_only=True))
    tex_count += 2

    # Biome texture variants on default Wandering Trader geometry
    for wt_var, (robe, trim) in [
        ("desert", ((182, 134, 72, 255), (52, 146, 148, 255))),
        ("snow", ((66, 108, 152, 255), (232, 238, 246, 255))),
        ("taiga", ((92, 74, 58, 255), (176, 62, 54, 255))),
        ("swamp", ((82, 74, 98, 255), (88, 138, 74, 255))),
        ("jungle", ((72, 114, 64, 255), (218, 174, 66, 255))),
        ("savanna", ((168, 86, 54, 255), (230, 184, 74, 255))),
    ]:
        ov = {
            "torso": robe, "robe_hem": shade(robe, 0.90), "sleeve_r": robe, "sleeve_l": robe,
            "forearms": shade(robe, 0.90), "hood_top": shade(robe, 0.92), "hood_drape": shade(robe, 0.86),
            "cloak_panel": shade(robe, 0.88),
        }
        ac = {k: trim for k in ov}
        save_png(f"wandering_trader/{wt_var}.png", render_texture(128, 128, wt_def_cubes, ov, ac))
        tex_count += 1

    # Ice Caves Wandering Trader (fur-lined glacial hood/cloak + icy cyan crystal lantern!)
    wt_ice_bones = make_wandering_trader_bones(
        robe=(56, 112, 156, 255),
        trim=(204, 238, 252, 255),
        pack=(92, 108, 126, 255),
        lantern_glow=(124, 242, 255, 255),
        fur_trim=True,
    )
    wt_ice_cubes = auto_pack_uvs(wt_ice_bones, 128, 128)
    save_bbmodel("wandering_trader/ice_caves.bbmodel", build_bbmodel_dict("wandering_trader_ice_caves", 128, 128, wt_ice_bones, {"mob": "wandering_trader", "variant": "ice_caves"}))
    bb_count += 1
    save_png("wandering_trader/ice_caves.png", render_texture(128, 128, wt_ice_cubes))
    save_png("wandering_trader/ice_caves_emissive.png", render_texture(128, 128, wt_ice_cubes, emissive_only=True))
    tex_count += 2

    # --- 6. Adult & Baby Trader Llamas + 3D Saddlebags (incl. ice_caves!) ---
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
        ("creamy", (226, 208, 174, 255)),
        ("white", (238, 236, 232, 255)),
        ("brown", (152, 108, 74, 255)),
        ("gray", (164, 166, 170, 255)),
    ]:
        ov_a = {c.name: coat_col for c in ll_adult_cubes if c.name not in ("pupil_r", "pupil_l", "brow_r", "brow_l")}
        save_png(f"trader_llama/coat_{coat_name}.png", render_texture(128, 64, ll_adult_cubes, ov_a))
        ov_b = {c.name: coat_col for c in ll_baby_cubes if c.name not in ("pupil_r", "pupil_l", "brow_r", "brow_l")}
        save_png(f"trader_llama/coat_{coat_name}_baby.png", render_texture(64, 64, ll_baby_cubes, ov_b))
        tex_count += 2

    # Ice Caves frosted llama coat (adult & baby)
    ice_coat = (212, 234, 246, 255)
    ov_ice_a = {c.name: ice_coat for c in ll_adult_cubes if c.name not in ("pupil_r", "pupil_l", "brow_r", "brow_l")}
    save_png("trader_llama/biome/ice_caves.png", render_texture(128, 64, ll_adult_cubes, ov_ice_a))
    ov_ice_b = {c.name: ice_coat for c in ll_baby_cubes if c.name not in ("pupil_r", "pupil_l", "brow_r", "brow_l")}
    save_png("trader_llama/biome/ice_caves_baby.png", render_texture(64, 64, ll_baby_cubes, ov_ice_b))
    tex_count += 2

    # Trader Llama 3D gear (adult, baby, ice_caves)
    lg_adult_bones = make_trader_llama_gear_bones(baby=False, frost=False)
    lg_adult_cubes = auto_pack_uvs(lg_adult_bones, 128, 64)
    save_bbmodel("trader_llama/gear_adult.bbmodel", build_bbmodel_dict("trader_llama_gear_adult", 128, 64, lg_adult_bones, {"mob": "trader_llama", "slot": "gear_adult"}))
    bb_count += 1
    save_png("trader_llama/gear_default.png", render_texture(128, 64, lg_adult_cubes))
    save_png("trader_llama/gear_default_emissive.png", render_texture(128, 64, lg_adult_cubes, emissive_only=True))
    tex_count += 2

    for gvar, (bl, tr) in [
        ("desert", ((192, 140, 74, 255), (56, 152, 150, 255))),
        ("snow", ((78, 122, 164, 255), (234, 240, 248, 255))),
        ("taiga", ((104, 76, 56, 255), (176, 62, 54, 255))),
        ("swamp", ((88, 78, 104, 255), (90, 138, 76, 255))),
        ("jungle", ((76, 118, 66, 255), (222, 178, 70, 255))),
        ("savanna", ((174, 88, 54, 255), (232, 188, 74, 255))),
    ]:
        save_png(f"trader_llama/gear_{gvar}.png", render_texture(128, 64, lg_adult_cubes, {"blanket": bl}, {"blanket": tr, "bag_r": tr, "bag_l": tr}))
        tex_count += 1

    lg_baby_bones = make_trader_llama_gear_bones(baby=True, frost=False)
    lg_baby_cubes = auto_pack_uvs(lg_baby_bones, 64, 64)
    save_bbmodel("trader_llama/gear_baby.bbmodel", build_bbmodel_dict("trader_llama_gear_baby", 64, 64, lg_baby_bones, {"mob": "trader_llama", "slot": "gear_baby"}))
    bb_count += 1
    save_png("trader_llama/gear_baby_default.png", render_texture(64, 64, lg_baby_cubes))
    save_png("trader_llama/gear_baby_ice_caves.png", render_texture(64, 64, lg_baby_cubes, {"blanket": (62, 118, 162, 255), "bag_r": (96, 116, 138, 255), "bag_l": (96, 116, 138, 255)}, {"blanket": (204, 240, 254, 255), "bag_r": (204, 240, 254, 255), "bag_l": (204, 240, 254, 255)}))
    tex_count += 2
    for gvar, (bl, tr) in [
        ("desert", ((192, 140, 74, 255), (56, 152, 150, 255))),
        ("snow", ((78, 122, 164, 255), (234, 240, 248, 255))),
        ("taiga", ((104, 76, 56, 255), (176, 62, 54, 255))),
        ("swamp", ((88, 78, 104, 255), (90, 138, 76, 255))),
        ("jungle", ((76, 118, 66, 255), (222, 178, 70, 255))),
        ("savanna", ((174, 88, 54, 255), (232, 188, 74, 255))),
    ]:
        save_png(f"trader_llama/gear_baby_{gvar}.png", render_texture(64, 64, lg_baby_cubes, {"blanket": bl}, {"blanket": tr, "bag_r": tr, "bag_l": tr}))
        tex_count += 1

    lg_ice_bones = make_trader_llama_gear_bones(
        blanket=(62, 118, 162, 255),
        trim=(204, 240, 254, 255),
        bag=(96, 116, 138, 255),
        lantern_glow=(124, 242, 255, 255),
        baby=False,
        frost=True,
    )
    lg_ice_cubes = auto_pack_uvs(lg_ice_bones, 128, 64)
    save_bbmodel("trader_llama/gear_ice_caves.bbmodel", build_bbmodel_dict("trader_llama_gear_ice_caves", 128, 64, lg_ice_bones, {"mob": "trader_llama", "slot": "gear_ice_caves"}))
    bb_count += 1
    save_png("trader_llama/gear_ice_caves.png", render_texture(128, 64, lg_ice_cubes))
    save_png("trader_llama/gear_ice_caves_emissive.png", render_texture(128, 64, lg_ice_cubes, emissive_only=True))
    tex_count += 2

    # --- 7. Iron Golem (3D forged details, face, emissive eyes, crackiness, ice_caves variant) ---
    ig_bones = make_iron_golem_bones()
    ig_cubes = auto_pack_uvs(ig_bones, 128, 128)
    save_bbmodel("iron_golem/default.bbmodel", build_bbmodel_dict("iron_golem_default", 128, 128, ig_bones, {"mob": "iron_golem"}))
    bb_count += 1

    save_png("iron_golem/iron_golem.png", render_texture(128, 128, ig_cubes))
    save_png("iron_golem/iron_golem_emissive.png", render_texture(128, 128, ig_cubes, emissive_only=True))
    tex_count += 2

    # Biome-weathered Iron Golem variants (including frosted ice_caves with cyan emissive eyes!)
    golem_biomes = {
        "ice_caves": ((182, 208, 224, 255), (138, 222, 248, 255), (124, 244, 255, 255)),
        "desert": ((214, 198, 168, 255), (146, 136, 78, 255), None),
        "snow": ((204, 214, 222, 255), (136, 178, 184, 255), None),
        "jungle": ((188, 186, 172, 255), (62, 146, 58, 255), None),
        "swamp": ((166, 168, 158, 255), (72, 108, 54, 255), None),
        "taiga": ((186, 186, 184, 255), (66, 104, 62, 255), None),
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
        save_png(f"iron_golem/biome/{gb_name}.png", render_texture(128, 128, ig_cubes, ig_ov))
        tex_count += 1
        if eye_override is not None:
            for c in ig_cubes:
                if c.emissive_color is not None:
                    c.emissive_color = eye_override
            save_png(f"iron_golem/biome/{gb_name}_emissive.png", render_texture(128, 128, ig_cubes, emissive_only=True))
            tex_count += 1

    # Crackiness overlays (low, medium, high)
    for sev, cname in [(1, "low"), (2, "medium"), (4, "high")]:
        save_png(f"iron_golem/crackiness_{cname}.png", make_crackiness_overlay(128, 128, ig_cubes, sev))
        tex_count += 1

    # --- 8. Clean-room Mod Icon ---
    generate_mod_icon()
    tex_count += 1

    return bb_count, tex_count


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate clean-room VillagePeople starter .bbmodel files and textures.")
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
