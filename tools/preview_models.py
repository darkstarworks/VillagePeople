#!/usr/bin/env python3
"""
Clean-room 3D orthographic software preview renderer for VillagePeople exported mob JSONs.

Evaluates the exact Minecraft ModelPart hierarchy (pivot -> ZYX Euler rotation -> cubes)
and samples the exact Minecraft box-UV texture faces so geometry, face layout,
profession gear alignment, backpacks, saddlebags, and emissive layers can be inspected
without launching Minecraft.
"""

from __future__ import annotations

import argparse
import json
import math
from pathlib import Path
from typing import Any

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
MODELS_DIR = ROOT / "src" / "main" / "resources" / "assets" / "villagepeople" / "models" / "mob"
TEX_DIR = ROOT / "src" / "main" / "resources" / "assets" / "villagepeople" / "textures" / "entity"


def mat_mul(a: list[list[float]], b: list[list[float]]) -> list[list[float]]:
    out = [[0.0] * 4 for _ in range(4)]
    for i in range(4):
        for j in range(4):
            out[i][j] = sum(a[i][k] * b[k][j] for k in range(4))
    return out


def mat_vec(m: list[list[float]], v: tuple[float, float, float]) -> tuple[float, float, float]:
    x, y, z = v
    return (
        m[0][0] * x + m[0][1] * y + m[0][2] * z + m[0][3],
        m[1][0] * x + m[1][1] * y + m[1][2] * z + m[1][3],
        m[2][0] * x + m[2][1] * y + m[2][2] * z + m[2][3],
    )


def mat_identity() -> list[list[float]]:
    return [
        [1.0, 0.0, 0.0, 0.0],
        [0.0, 1.0, 0.0, 0.0],
        [0.0, 0.0, 1.0, 0.0],
        [0.0, 0.0, 0.0, 1.0],
    ]


def mat_translate(tx: float, ty: float, tz: float) -> list[list[float]]:
    return [
        [1.0, 0.0, 0.0, tx],
        [0.0, 1.0, 0.0, ty],
        [0.0, 0.0, 1.0, tz],
        [0.0, 0.0, 0.0, 1.0],
    ]


def mat_rot_x(a: float) -> list[list[float]]:
    c, s = math.cos(a), math.sin(a)
    return [[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]]


def mat_rot_y(a: float) -> list[list[float]]:
    c, s = math.cos(a), math.sin(a)
    return [[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]]


def mat_rot_z(a: float) -> list[list[float]]:
    c, s = math.cos(a), math.sin(a)
    return [[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]


def mat_scale(sx: float, sy: float, sz: float) -> list[list[float]]:
    return [[sx, 0, 0, 0], [0, sy, 0, 0], [0, 0, sz, 0], [0, 0, 0, 1]]


def sample_uv(img: Image.Image, u: float, v: float) -> tuple[int, int, int, int]:
    w, h = img.size
    ix = max(0, min(w - 1, int(math.floor(u))))
    iy = max(0, min(h - 1, int(math.floor(v))))
    return img.getpixel((ix, iy))


def collect_faces(
    model_json: dict[str, Any],
    tex_img: Image.Image,
    hide_bones: set[str] | None = None,
    emissive_only: bool = False,
) -> list[tuple[list[tuple[float, float, float]], tuple[float, float, float, float], Image.Image, bool]]:
    """Collect world-space quads (after MC scale(-1,-1,1) + ground at y=0, facing +Z)."""
    hide = hide_bones or set()
    # Minecraft LivingEntityRenderer world transform: Y-up with ground at y=0, front = +Z, entity right = -X
    # Wait: in MC LivingEntityRenderer: rotY(180) * scale(-1, -1, 1) * translate(0, -24, 0)
    # -> x_w = +x_m, y_w = 24 - y_m, z_w = -z_m!
    mc_to_world = mat_mul(mat_rot_y(math.pi), mat_mul(mat_scale(-1.0, -1.0, 1.0), mat_translate(0.0, -24.0, 0.0)))

    quads: list[tuple[list[tuple[float, float, float]], tuple[float, float, float, float], Image.Image, bool]] = []

    def walk(bone: dict[str, Any], parent_m: list[list[float]], parent_em: bool) -> None:
        bname = bone["name"]
        if bname in hide:
            return
        is_em = parent_em or bool(bone.get("emissive", False))
        px, py, pz = bone.get("pivot", [0.0, 0.0, 0.0])
        rx, ry, rz = bone.get("rotation", [0.0, 0.0, 0.0])

        # Exact ModelPart.translateAndRotate: translate -> Z * Y * X
        m = mat_mul(parent_m, mat_translate(px, py, pz))
        if rz:
            m = mat_mul(m, mat_rot_z(rz))
        if ry:
            m = mat_mul(m, mat_rot_y(ry))
        if rx:
            m = mat_mul(m, mat_rot_x(rx))

        draw_this = is_em if emissive_only else (not is_em)
        if draw_this:
            world_m = mat_mul(mc_to_world, m)
            for cube in bone.get("cubes", []):
                ox, oy, oz = cube["origin"]
                dx, dy, dz = cube["size"]
                inf = float(cube.get("inflate", 0.0))
                u, v = cube["uv"]
                x0, y0, z0 = ox - inf, oy - inf, oz - inf
                x1, y1, z1 = ox + dx + inf, oy + dy + inf, oz + dz + inf

                fdx = int(math.floor(dx))
                fdy = int(math.floor(dy))
                fdz = int(math.floor(dz))
                udx = max(1, fdx)
                udy = max(1, fdy)
                udz = max(1, fdz)

                # 6 faces in ModelPart space with matching Minecraft box-UV rects (u0, v0, u1, v1)
                faces_spec = [
                    # Front (-Z_m)
                    ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], (u + fdz, v + fdz, u + fdz + udx, v + fdz + udy)),
                    # Back (+Z_m)
                    ([(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], (u + fdz + fdx + fdz, v + fdz, u + fdz + fdx + fdz + udx, v + fdz + udy)),
                    # Right (-X_m)
                    ([(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], (u, v + fdz, u + udz, v + fdz + udy)),
                    # Left (+X_m)
                    ([(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], (u + fdz + fdx, v + fdz, u + fdz + fdx + udz, v + fdz + udy)),
                    # Top (-Y_m)
                    ([(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (u + fdz, v, u + fdz + udx, v + udz)),
                    # Bottom (+Y_m)
                    ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (u + fdz + fdx, v, u + fdz + fdx + udx, v + udz)),
                ]
                for verts, uv_rect in faces_spec:
                    wverts = [mat_vec(world_m, pt) for pt in verts]
                    quads.append((wverts, uv_rect, tex_img, is_em))

        for ch in bone.get("children", []):
            walk(ch, m, is_em)

    for b in model_json.get("bones", []):
        walk(b, mat_identity(), False)
    return quads


def render_scene(
    layers: list[tuple[str, str, bool]],
    width: int = 240,
    height: int = 280,
    yaw_deg: float = -26.0,
    pitch_deg: float = 14.0,
    scale: float = 5.4,
    center_y: float = 17.5,
    hide_bones: set[str] | None = None,
    title: str = "",
) -> Image.Image:
    """Renders layered (model_rel, tex_rel, emissive_only) into a crisp textured z-buffered PNG."""
    all_quads = []
    for model_rel, tex_rel, em_only in layers:
        mpath = MODELS_DIR / f"{model_rel}.json"
        tpath = TEX_DIR / tex_rel
        if not mpath.is_file() or not tpath.is_file():
            continue
        with mpath.open("r", encoding="utf-8") as fh:
            mjson = json.load(fh)
        timg = Image.open(tpath).convert("RGBA")
        all_quads.extend(collect_faces(mjson, timg, hide_bones=hide_bones, emissive_only=em_only))

    # Camera rotation: look from +Z toward origin, rotated by yaw & pitch
    cam_m = mat_mul(mat_rot_x(math.radians(pitch_deg)), mat_rot_y(math.radians(yaw_deg)))

    img = Image.new("RGBA", (width, height), (34, 42, 54, 255))
    zbuf = [-1e9] * (width * height)
    px = img.load()

    # Subtle ground shadow ellipse
    draw = ImageDraw.Draw(img)
    gy = int(height * 0.84)
    draw.ellipse([width * 0.22, gy - 10, width * 0.78, gy + 14], fill=(24, 30, 40, 255))

    light_dir = (0.38, 0.78, 0.50)
    llen = math.sqrt(sum(c * c for c in light_dir))
    lx, ly, lz = (c / llen for c in light_dir)

    cx = width * 0.5
    cy = height * 0.52

    def project(pt: tuple[float, float, float]) -> tuple[float, float, float]:
        x, y, z = pt[0], pt[1] - center_y, pt[2]
        rx, ry, rz = mat_vec(cam_m, (x, y, z))
        return (cx + rx * scale, cy - ry * scale, rz)

    for verts, (u0, v0, u1, v1), timg, is_em in all_quads:
        # Compute world normal for simple Lambert lighting
        p0, p1, p2, p3 = verts
        e1 = (p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2])
        e2 = (p3[0] - p0[0], p3[1] - p0[1], p3[2] - p0[2])
        nx = e1[1] * e2[2] - e1[2] * e2[1]
        ny = e1[2] * e2[0] - e1[0] * e2[2]
        nz = e1[0] * e2[1] - e1[1] * e2[0]
        nlen = math.sqrt(nx * nx + ny * ny + nz * nz)
        if nlen < 1e-6:
            continue
        nx, ny, nz = nx / nlen, ny / nlen, nz / nlen
        ndotl = abs(nx * lx + ny * ly + nz * lz)
        lit = 1.0 if is_em else (0.58 + 0.44 * ndotl)

        s0, s1, s2, s3 = project(p0), project(p1), project(p2), project(p3)
        tris = [
            ((s0, (u0, v0)), (s1, (u1, v0)), (s2, (u1, v1))),
            ((s0, (u0, v0)), (s2, (u1, v1)), (s3, (u0, v1))),
        ]
        for (a, uva), (b, uvb), (c, uvc) in tris:
            minx = max(0, int(math.floor(min(a[0], b[0], c[0]))))
            maxx = min(width - 1, int(math.ceil(max(a[0], b[0], c[0]))))
            miny = max(0, int(math.floor(min(a[1], b[1], c[1]))))
            maxy = min(height - 1, int(math.ceil(max(a[1], b[1], c[1]))))
            denom = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1])
            if abs(denom) < 1e-5:
                continue
            inv_d = 1.0 / denom
            for py_i in range(miny, maxy + 1):
                py_f = py_i + 0.5
                row_off = py_i * width
                for px_i in range(minx, maxx + 1):
                    px_f = px_i + 0.5
                    w0 = ((b[1] - c[1]) * (px_f - c[0]) + (c[0] - b[0]) * (py_f - c[1])) * inv_d
                    w1 = ((c[1] - a[1]) * (px_f - c[0]) + (a[0] - c[0]) * (py_f - c[1])) * inv_d
                    w2 = 1.0 - w0 - w1
                    if w0 < -1e-4 or w1 < -1e-4 or w2 < -1e-4:
                        continue
                    zval = w0 * a[2] + w1 * b[2] + w2 * c[2] + (0.08 if is_em else 0.0)
                    idx = row_off + px_i
                    if zval <= zbuf[idx]:
                        continue
                    uu = w0 * uva[0] + w1 * uvb[0] + w2 * uvc[0]
                    vv = w0 * uva[1] + w1 * uvb[1] + w2 * uvc[1]
                    r, g, b_col, al = sample_uv(timg, uu, vv)
                    if al < 16:
                        continue
                    zbuf[idx] = zval
                    px[px_i, py_i] = (
                        min(255, int(r * lit)),
                        min(255, int(g * lit)),
                        min(255, int(b_col * lit)),
                        255,
                    )

    if title:
        draw = ImageDraw.Draw(img)
        draw.rectangle([0, height - 24, width, height], fill=(18, 22, 30, 230))
        draw.text((8, height - 18), title, fill=(235, 240, 248, 255))
    return img


def render_contact_sheet(out_dir: Path) -> tuple[Path, Path, Path, Path, Path, Path]:
    out_dir.mkdir(parents=True, exist_ok=True)
    # Awake villagers hide eyelids (visible=false when blink=0)
    awake_hide = {"left_eyelid", "right_eyelid"}
    sleep_hide = {"left_pupil", "right_pupil"}

    # Sheet 1: Core v1 Mob Roster (2 rows x 4 cols)
    cards_1 = [
        render_scene(
            [("villager/adult", "villager/biome/plains.png", False), ("villager/profession/farmer", "villager/profession/farmer.png", False)],
            hide_bones=awake_hide, title="Villager: Farmer (Adult)",
        ),
        render_scene(
            [("villager/adult", "villager/biome/ice_caves.png", False), ("villager/biome/ice_caves", "villager/biome/ice_caves_gear.png", False), ("villager/biome/ice_caves", "villager/biome/ice_caves_gear_emissive.png", True)],
            hide_bones=awake_hide, title="Villager: Ice Caves",
        ),
        render_scene(
            [("villager/baby", "villager/biome/plains_baby.png", False)],
            scale=9.5, center_y=8.5, hide_bones=awake_hide, title="Villager: Baby (1:1)",
        ),
        render_scene(
            [("zombie_villager/adult", "zombie_villager/biome/taiga.png", False), ("zombie_villager/adult", "zombie_villager/zombie_villager_emissive.png", True), ("villager/profession/armorer", "villager/profession/armorer.png", False)],
            hide_bones=awake_hide, title="Zombie Villager: Armorer",
        ),
        render_scene(
            [("wandering_trader/default", "wandering_trader/default.png", False), ("wandering_trader/default", "wandering_trader/default_emissive.png", True)],
            yaw_deg=-145.0, hide_bones=awake_hide, title="Trader Back (Pack+Lantern)",
        ),
        render_scene(
            [("wandering_trader/ice_caves", "wandering_trader/ice_caves.png", False), ("wandering_trader/ice_caves", "wandering_trader/ice_caves_emissive.png", True)],
            hide_bones=awake_hide, title="Wandering Trader: Ice Caves",
        ),
        render_scene(
            [("trader_llama/adult", "trader_llama/coat_creamy.png", False), ("trader_llama/gear_adult", "trader_llama/gear_default.png", False), ("trader_llama/gear_adult", "trader_llama/gear_default_emissive.png", True)],
            scale=4.8, center_y=16.5, yaw_deg=-36.0, hide_bones=awake_hide, title="Trader Llama + Saddlebags",
        ),
        render_scene(
            [("iron_golem/default", "iron_golem/iron_golem.png", False), ("iron_golem/default", "iron_golem/iron_golem_emissive.png", True)],
            scale=4.3, center_y=21.0, hide_bones=awake_hide, title="Iron Golem + Emissive Eyes",
        ),
    ]

    sheet1 = Image.new("RGBA", (240 * 4, 280 * 2), (20, 24, 32, 255))
    for idx, card in enumerate(cards_1):
        sheet1.paste(card, ((idx % 4) * 240, (idx // 4) * 280))
    p1 = out_dir / "preview_v1_mobs.png"
    sheet1.save(p1)

    # Sheet 2: Profession showcase + Baby Llama + Sleeping Villager (2 rows x 4 cols)
    cards_2 = [
        render_scene(
            [("villager/adult", "villager/biome/plains.png", False), ("villager/profession/librarian", "villager/profession/librarian.png", False)],
            hide_bones=awake_hide, title="Profession: Librarian",
        ),
        render_scene(
            [("villager/adult", "villager/biome/swamp.png", False), ("villager/profession/cleric", "villager/profession/cleric.png", False), ("villager/profession/cleric", "villager/profession/cleric_emissive.png", True)],
            hide_bones=awake_hide, title="Profession: Cleric (Emissive)",
        ),
        render_scene(
            [("villager/adult", "villager/biome/desert.png", False), ("villager/profession/cartographer", "villager/profession/cartographer.png", False)],
            hide_bones=awake_hide, title="Profession: Cartographer",
        ),
        render_scene(
            [("villager/adult", "villager/biome/taiga.png", False), ("villager/profession/fletcher", "villager/profession/fletcher.png", False)],
            yaw_deg=-140.0, hide_bones=awake_hide, title="Profession: Fletcher (Back)",
        ),
        render_scene(
            [("villager/adult", "villager/biome/snow.png", False), ("villager/profession/shepherd", "villager/profession/shepherd.png", False)],
            hide_bones=awake_hide, title="Profession: Shepherd",
        ),
        render_scene(
            [("villager/adult", "villager/biome/savanna.png", False), ("villager/profession/toolsmith", "villager/profession/toolsmith.png", False)],
            hide_bones=awake_hide, title="Profession: Toolsmith",
        ),
        render_scene(
            [("villager/adult", "villager/biome/plains.png", False)],
            hide_bones=sleep_hide, title="Villager: Eyes Closed",
        ),
        render_scene(
            [("trader_llama/baby", "trader_llama/biome/ice_caves_baby.png", False), ("trader_llama/gear_baby", "trader_llama/gear_baby_ice_caves.png", False)],
            scale=7.8, center_y=10.0, yaw_deg=-34.0, hide_bones=awake_hide, title="Baby Llama: Ice Caves",
        ),
    ]
    sheet2 = Image.new("RGBA", (240 * 4, 280 * 2), (20, 24, 32, 255))
    for idx, card in enumerate(cards_2):
        sheet2.paste(card, ((idx % 4) * 240, (idx // 4) * 280))
    p2 = out_dir / "preview_professions_variants.png"
    sheet2.save(p2)

    # Sheet 3: Remaining 5 professions + Swamp Lily Cap + Master Level Badge + Ice Caves Cracked Golem
    cards_3 = [
        render_scene(
            [
                ("villager/adult", "villager/biome/plains.png", False),
                ("villager/profession/butcher", "villager/profession/butcher.png", False),
                ("villager/level_badge", "villager/level/level_3_gold.png", False),
            ],
            hide_bones=awake_hide, title="Butcher + Lvl 3 Gold Badge",
        ),
        render_scene(
            [
                ("villager/adult", "villager/biome/taiga.png", False),
                ("villager/profession/fisherman", "villager/profession/fisherman.png", False),
                ("villager/level_badge", "villager/level/level_4_emerald.png", False),
                ("villager/level_badge", "villager/level/level_4_emerald_emissive.png", True),
            ],
            hide_bones=awake_hide, title="Fisherman + Lvl 4 Emerald",
        ),
        render_scene(
            [
                ("villager/adult", "villager/biome/savanna.png", False),
                ("villager/profession/leatherworker", "villager/profession/leatherworker.png", False),
                ("villager/level_badge", "villager/level/level_5_diamond.png", False),
                ("villager/level_badge", "villager/level/level_5_diamond_emissive.png", True),
            ],
            hide_bones=awake_hide, title="Leatherworker + Lvl 5 Diamond",
        ),
        render_scene(
            [
                ("villager/adult", "villager/biome/desert.png", False),
                ("villager/profession/mason", "villager/profession/mason.png", False),
                ("villager/level_badge", "villager/level/level_2_iron.png", False),
            ],
            hide_bones=awake_hide, title="Mason + Lvl 2 Iron Badge",
        ),
        render_scene(
            [
                ("villager/adult", "villager/biome/plains.png", False),
                ("villager/profession/weaponsmith", "villager/profession/weaponsmith.png", False),
                ("villager/level_badge", "villager/level/level_1_stone.png", False),
            ],
            hide_bones=awake_hide, title="Weaponsmith + Lvl 1 Stone",
        ),
        render_scene(
            [
                ("villager/adult", "villager/biome/swamp.png", False),
                ("villager/biome/swamp", "villager/biome/swamp_gear.png", False),
            ],
            hide_bones=awake_hide, title="Villager: Swamp Lily Cap",
        ),
        render_scene(
            [
                ("villager/baby", "villager/biome/ice_caves_baby.png", False),
                ("villager/biome/ice_caves_baby", "villager/biome/ice_caves_baby_gear.png", False),
                ("villager/biome/ice_caves_baby", "villager/biome/ice_caves_baby_gear_emissive.png", True),
            ],
            scale=9.2, center_y=8.5, hide_bones=awake_hide, title="Baby Villager: Ice Caves",
        ),
        render_scene(
            [
                ("iron_golem/default", "iron_golem/biome/ice_caves.png", False),
                ("iron_golem/default", "iron_golem/crackiness_medium.png", False),
                ("iron_golem/default", "iron_golem/biome/ice_caves_emissive.png", True),
            ],
            scale=4.3, center_y=21.0, hide_bones=awake_hide, title="Iron Golem: Ice Caves+Cracks",
        ),
    ]
    sheet3 = Image.new("RGBA", (240 * 4, 280 * 2), (20, 24, 32, 255))
    for idx, card in enumerate(cards_3):
        sheet3.paste(card, ((idx % 4) * 240, (idx // 4) * 280))
    p3 = out_dir / "preview_all_professions_2.png"
    sheet3.save(p3)

    # Sheet 4: Remaining Biome Gear + Nitwit + Trader Front + Adult Ice Caves Llama
    cards_4 = [
        render_scene(
            [("villager/adult", "villager/biome/desert.png", False), ("villager/biome/desert", "villager/biome/desert_gear.png", False)],
            hide_bones=awake_hide, title="Biome: Desert Villager",
        ),
        render_scene(
            [("villager/adult", "villager/biome/snow.png", False), ("villager/biome/snow", "villager/biome/snow_gear.png", False)],
            hide_bones=awake_hide, title="Biome: Snow Villager",
        ),
        render_scene(
            [("villager/adult", "villager/biome/taiga.png", False), ("villager/biome/taiga", "villager/biome/taiga_gear.png", False)],
            hide_bones=awake_hide, title="Biome: Taiga Villager",
        ),
        render_scene(
            [("villager/adult", "villager/biome/jungle.png", False), ("villager/biome/jungle", "villager/biome/jungle_gear.png", False)],
            hide_bones=awake_hide, title="Biome: Jungle Villager",
        ),
        render_scene(
            [("villager/adult", "villager/biome/savanna.png", False), ("villager/biome/savanna", "villager/biome/savanna_gear.png", False)],
            hide_bones=awake_hide, title="Biome: Savanna Villager",
        ),
        render_scene(
            [("villager/adult", "villager/biome/plains.png", False), ("villager/profession/nitwit", "villager/profession/nitwit.png", False)],
            hide_bones=awake_hide, title="Villager: Nitwit Coat",
        ),
        render_scene(
            [("wandering_trader/default", "wandering_trader/default.png", False), ("wandering_trader/default", "wandering_trader/default_emissive.png", True)],
            hide_bones=awake_hide, title="Wandering Trader (Front)",
        ),
        render_scene(
            [
                ("trader_llama/adult", "trader_llama/biome/ice_caves.png", False),
                ("trader_llama/gear_ice_caves", "trader_llama/gear_ice_caves.png", False),
                ("trader_llama/gear_ice_caves", "trader_llama/gear_ice_caves_emissive.png", True),
            ],
            scale=4.8, center_y=16.5, yaw_deg=-36.0, hide_bones=awake_hide, title="Trader Llama: Ice Caves",
        ),
    ]
    sheet4 = Image.new("RGBA", (240 * 4, 280 * 2), (20, 24, 32, 255))
    for idx, card in enumerate(cards_4):
        sheet4.paste(card, ((idx % 4) * 240, (idx // 4) * 280))
    p4 = out_dir / "preview_biomes_and_nitwit.png"
    sheet4.save(p4)

    # Sheet 5: v2 Mobs (Witch, Pillager, Vindicator, Evoker, Snow Golem pumpkin/sheared/ice_caves)
    open_arms_hide = awake_hide | {"arms"}
    crossed_arms_hide = awake_hide | {"right_arm", "left_arm"}
    cards_5 = [
        render_scene(
            [("witch/default", "witch/default.png", False), ("witch/default", "witch/default_emissive.png", True)],
            scale=4.7, center_y=21.5, hide_bones=awake_hide, title="v2: Witch (Hat + Potions)",
        ),
        render_scene(
            [("pillager/default", "pillager/default.png", False)],
            hide_bones=open_arms_hide, title="v2: Pillager (Front)",
        ),
        render_scene(
            [("pillager/default", "pillager/default.png", False)],
            yaw_deg=-145.0, hide_bones=open_arms_hide, title="v2: Pillager (Back Quiver)",
        ),
        render_scene(
            [("vindicator/default", "vindicator/default.png", False)],
            hide_bones=crossed_arms_hide, title="v2: Vindicator (Calm)",
        ),
        render_scene(
            [("evoker/default", "evoker/default.png", False), ("evoker/default", "evoker/default_emissive.png", True)],
            hide_bones=open_arms_hide, title="v2: Evoker (Arcane Runes)",
        ),
        render_scene(
            [("snow_golem/default", "snow_golem/default.png", False), ("snow_golem/default", "snow_golem/default_emissive.png", True)],
            scale=5.2, center_y=16.5, hide_bones=awake_hide | {"nose"}, title="v2: Snow Golem (Pumpkin)",
        ),
        render_scene(
            [("snow_golem/default", "snow_golem/default.png", False)],
            scale=5.2, center_y=16.0, hide_bones=awake_hide | {"pumpkin_head"}, title="v2: Snow Golem (Sheared)",
        ),
        render_scene(
            [("snow_golem/default", "snow_golem/biome/ice_caves.png", False), ("snow_golem/default", "snow_golem/biome/ice_caves_emissive.png", True)],
            scale=5.2, center_y=16.5, hide_bones=awake_hide | {"nose"}, title="v2: Snow Golem (Ice Caves)",
        ),
    ]
    sheet5 = Image.new("RGBA", (240 * 4, 280 * 2), (20, 24, 32, 255))
    for idx, card in enumerate(cards_5):
        sheet5.paste(card, ((idx % 4) * 240, (idx // 4) * 280))
    p5 = out_dir / "preview_v2_mobs.png"
    sheet5.save(p5)

    # Sheet 6: v3 Raid & Spirit Mobs (Ravager, Ravager Ice Caves, Illusioner, Vex Calm/Charging, Allay)
    cards_6 = [
        render_scene(
            [("ravager/default", "ravager/default.png", False), ("ravager/default", "ravager/default_emissive.png", True)],
            scale=3.4, center_y=18.0, yaw_deg=-34.0, hide_bones=awake_hide, title="v3: Ravager (Armored)",
        ),
        render_scene(
            [("ravager/default", "ravager/biome/ice_caves.png", False), ("ravager/default", "ravager/biome/ice_caves_emissive.png", True)],
            scale=3.4, center_y=18.0, yaw_deg=-34.0, hide_bones=awake_hide, title="v3: Ravager (Ice Caves)",
        ),
        render_scene(
            [("illusioner/default", "illusioner/default.png", False), ("illusioner/default", "illusioner/default_emissive.png", True)],
            hide_bones=open_arms_hide, title="v3: Illusioner (Front)",
        ),
        render_scene(
            [("illusioner/default", "illusioner/default.png", False), ("illusioner/default", "illusioner/default_emissive.png", True)],
            yaw_deg=-145.0, hide_bones=open_arms_hide, title="v3: Illusioner (Back Quiver)",
        ),
        render_scene(
            [("vex/default", "vex/default.png", False), ("vex/default", "vex/default_emissive.png", True)],
            scale=9.8, center_y=9.0, yaw_deg=-28.0, hide_bones=awake_hide, title="v3: Vex (Calm)",
        ),
        render_scene(
            [("vex/default", "vex/charging.png", False), ("vex/default", "vex/charging_emissive.png", True)],
            scale=9.8, center_y=9.0, yaw_deg=-28.0, hide_bones=awake_hide, title="v3: Vex (Charging)",
        ),
        render_scene(
            [("allay/default", "allay/default.png", False), ("allay/default", "allay/default_emissive.png", True)],
            scale=9.8, center_y=9.0, yaw_deg=-28.0, hide_bones=awake_hide, title="v3: Allay (Front 3/4)",
        ),
        render_scene(
            [("allay/default", "allay/default.png", False), ("allay/default", "allay/default_emissive.png", True)],
            scale=9.8, center_y=9.0, yaw_deg=-152.0, hide_bones=awake_hide, title="v3: Allay (Wings Back)",
        ),
    ]
    sheet6 = Image.new("RGBA", (240 * 4, 280 * 2), (20, 24, 32, 255))
    for idx, card in enumerate(cards_6):
        sheet6.paste(card, ((idx % 4) * 240, (idx // 4) * 280))
    p6 = out_dir / "preview_v3_mobs.png"
    sheet6.save(p6)
    return p1, p2, p3, p4, p5, p6


def main() -> int:
    parser = argparse.ArgumentParser(description="Render 3D software previews of exported VillagePeople mob models.")
    parser.add_argument("-o", "--output", type=Path, default=Path("build/previews"), help="Output directory for preview PNGs")
    args = parser.parse_args()
    p1, p2, p3, p4, p5, p6 = render_contact_sheet(args.output)
    print(f"Rendered previews: {p1}, {p2}, {p3}, {p4}, {p5}, and {p6}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
