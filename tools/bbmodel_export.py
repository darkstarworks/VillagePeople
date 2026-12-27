#!/usr/bin/env python3
"""
Clean-room Blockbench (.bbmodel) -> VillagePeople mob JSON model exporter.

Converts Blockbench Modded Entity / Generic .bbmodel source files (kept outside
the shipped .jar, e.g. under art_src/models/) into VillagePeople's runtime
data-driven JSON format (src/main/resources/assets/villagepeople/models/mob/*.json).

Coordinate conversion (Blockbench Y-up North=-Z -> Minecraft ModelPart Y-down):
  Because Minecraft's LivingEntityRenderer applies scale(-1, -1, 1) and
  translate(0, -1.501, 0), the exact right-handed transform from Blockbench
  pixel space (x_bb, y_bb, z_bb) to Minecraft ModelPart pixel space is:
    root pivot:  (-ox, 24 - oy, oz)
    child pivot: (parent_x - child_x, parent_y - child_y, child_z - parent_z)
    cube origin: (bone_x - to_x, bone_y - to_y, from_z - bone_z)
    cube size:   (to_x - from_x, to_y - from_y, to_z - from_z)
    rotations:   (-rx_rad, -ry_rad, +rz_rad)  (ZYX order matching ModelPart)

Cubes with their own non-zero rotation are automatically promoted to lightweight
child bones so tilted geometry (hats, backpacks, quivers, saddlebags) exports
accurately into vanilla ModelPart trees.
"""

from __future__ import annotations

import argparse
import json
import math
import re
import sys
import time
from pathlib import Path
from typing import Any

FORMAT_VERSION = 1
DEFAULT_EPSILON = 1e-5


def sanitize_bone_name(name: str, fallback: str = "bone") -> str:
    cleaned = re.sub(r"[^a-zA-Z0-9_.-]+", "_", name.strip().lower()).strip("_")
    return cleaned or fallback


def round_num(val: float, digits: int = 5) -> float:
    rounded = round(float(val), digits)
    return 0.0 if abs(rounded) < DEFAULT_EPSILON else rounded


def deg_to_rad(deg: float) -> float:
    return math.radians(float(deg))


def bb_rot_to_mc(rot_deg: list[float] | None) -> list[float]:
    if not rot_deg or len(rot_deg) < 3:
        return [0.0, 0.0, 0.0]
    rx, ry, rz = float(rot_deg[0]), float(rot_deg[1]), float(rot_deg[2])
    return [
        round_num(-deg_to_rad(rx)),
        round_num(-deg_to_rad(ry)),
        round_num(deg_to_rad(rz)),
    ]


def is_nonzero_vec3(vec: list[float] | None) -> bool:
    if not vec or len(vec) < 3:
        return False
    return any(abs(float(v)) > DEFAULT_EPSILON for v in vec[:3])


def convert_cube(
    element: dict[str, Any],
    bone_origin_bb: tuple[float, float, float],
) -> dict[str, Any]:
    frm = [float(v) for v in element.get("from", [0.0, 0.0, 0.0])]
    to = [float(v) for v in element.get("to", [0.0, 0.0, 0.0])]

    size_x = to[0] - frm[0]
    size_y = to[1] - frm[1]
    size_z = to[2] - frm[2]

    bx, by, bz = bone_origin_bb
    origin_x = bx - to[0]
    origin_y = by - to[1]
    origin_z = frm[2] - bz

    uv_offset = element.get("uv_offset")
    if isinstance(uv_offset, list) and len(uv_offset) >= 2:
        uv = [int(round(uv_offset[0])), int(round(uv_offset[1]))]
    else:
        uv = _derive_box_uv_from_faces(element.get("faces"))

    cube_out: dict[str, Any] = {
        "origin": [round_num(origin_x), round_num(origin_y), round_num(origin_z)],
        "size": [round_num(size_x), round_num(size_y), round_num(size_z)],
        "uv": uv,
    }

    inflate = float(element.get("inflate", 0.0))
    if abs(inflate) > DEFAULT_EPSILON:
        cube_out["inflate"] = round_num(inflate)

    if bool(element.get("mirror_uv", False)):
        cube_out["mirror"] = True

    return cube_out


def _derive_box_uv_from_faces(faces: Any) -> list[int]:
    if not isinstance(faces, dict):
        return [0, 0]
    for key in ("north", "up", "east", "south", "west", "down"):
        face = faces.get(key)
        if isinstance(face, dict):
            f_uv = face.get("uv")
            if isinstance(f_uv, list) and len(f_uv) >= 2:
                return [int(round(f_uv[0])), int(round(f_uv[1]))]
    return [0, 0]


def build_group_lookup(raw: dict[str, Any]) -> dict[str, dict[str, Any]]:
    lookup: dict[str, dict[str, Any]] = {}
    for grp in raw.get("groups", []):
        if isinstance(grp, dict) and "uuid" in grp:
            lookup[str(grp["uuid"])] = grp
    return lookup


def convert_bbmodel(raw: dict[str, Any], source_name: str) -> dict[str, Any]:
    resolution = raw.get("resolution", {})
    tex_w = int(resolution.get("width", 64))
    tex_h = int(resolution.get("height", 64))

    elements_by_uuid: dict[str, dict[str, Any]] = {}
    for elem in raw.get("elements", []):
        if not isinstance(elem, dict):
            continue
        if elem.get("type", "cube") != "cube":
            continue
        if elem.get("visibility", True) is False:
            continue
        if elem.get("export", True) is False:
            continue
        uuid = elem.get("uuid")
        if uuid:
            elements_by_uuid[str(uuid)] = elem

    group_lookup = build_group_lookup(raw)
    outliner = raw.get("outliner", [])

    top_bones: list[dict[str, Any]] = []
    loose_cubes: list[dict[str, Any]] = []
    used_root_names: set[str] = set()

    def unique_name(base: str, used: set[str]) -> str:
        if base not in used:
            used.add(base)
            return base
        idx = 2
        while f"{base}_{idx}" in used:
            idx += 1
        candidate = f"{base}_{idx}"
        used.add(candidate)
        return candidate

    def process_group(
        node: dict[str, Any],
        parent_origin_bb: tuple[float, float, float] | None,
        sibling_names: set[str],
    ) -> dict[str, Any] | None:
        # Support Blockbench 5.0 outliner nodes referencing top-level groups by UUID
        group_data = node
        if "uuid" in node and "name" not in node and str(node["uuid"]) in group_lookup:
            merged = dict(group_lookup[str(node["uuid"])])
            merged["children"] = node.get("children", merged.get("children", []))
            group_data = merged

        if group_data.get("visibility", True) is False:
            return None
        if group_data.get("export", True) is False:
            return None

        raw_name = str(group_data.get("name", "bone"))
        name = unique_name(sanitize_bone_name(raw_name), sibling_names)

        origin_raw = group_data.get("origin", [0.0, 0.0, 0.0])
        ox, oy, oz = float(origin_raw[0]), float(origin_raw[1]), float(origin_raw[2])

        if parent_origin_bb is None:
            mc_pivot = [round_num(-ox), round_num(24.0 - oy), round_num(oz)]
        else:
            px, py, pz = parent_origin_bb
            mc_pivot = [round_num(px - ox), round_num(py - oy), round_num(oz - pz)]

        mc_rot = bb_rot_to_mc(group_data.get("rotation"))

        cubes: list[dict[str, Any]] = []
        children: list[dict[str, Any]] = []
        child_names: set[str] = set()
        rot_cube_idx = 0

        for child in group_data.get("children", []):
            if isinstance(child, str):
                elem = elements_by_uuid.get(child)
                if elem is None:
                    continue
                elem_rot = elem.get("rotation")
                if is_nonzero_vec3(elem_rot):
                    rot_cube_idx += 1
                    e_origin = elem.get("origin", [ox, oy, oz])
                    ex, ey, ez = float(e_origin[0]), float(e_origin[1]), float(e_origin[2])
                    sub_name = unique_name(
                        sanitize_bone_name(f"{elem.get('name', 'cube')}_r{rot_cube_idx}"),
                        child_names,
                    )
                    sub_bone: dict[str, Any] = {
                        "name": sub_name,
                        "pivot": [round_num(ox - ex), round_num(oy - ey), round_num(ez - oz)],
                        "rotation": bb_rot_to_mc(elem_rot),
                        "cubes": [convert_cube(elem, (ex, ey, ez))],
                    }
                    children.append(sub_bone)
                else:
                    cubes.append(convert_cube(elem, (ox, oy, oz)))
            elif isinstance(child, dict):
                child_bone = process_group(child, (ox, oy, oz), child_names)
                if child_bone is not None:
                    children.append(child_bone)

        bone_out: dict[str, Any] = {
            "name": name,
            "pivot": mc_pivot,
        }
        if any(abs(v) > DEFAULT_EPSILON for v in mc_rot):
            bone_out["rotation"] = mc_rot
        if bool(group_data.get("emissive", False)) or name.endswith("_emissive") or name.startswith("emissive_"):
            bone_out["emissive"] = True
        if cubes:
            bone_out["cubes"] = cubes
        if children:
            bone_out["children"] = children
        return bone_out

    for entry in outliner:
        if isinstance(entry, dict):
            bone = process_group(entry, None, used_root_names)
            if bone is not None:
                top_bones.append(bone)
        elif isinstance(entry, str):
            elem = elements_by_uuid.get(entry)
            if elem is not None:
                loose_cubes.append(convert_cube(elem, (0.0, 24.0, 0.0)))

    if loose_cubes:
        top_bones.append(
            {
                "name": unique_name("root_geometry", used_root_names),
                "pivot": [0.0, 0.0, 0.0],
                "cubes": loose_cubes,
            }
        )

    vp_meta = raw.get("villagepeople", {})
    out: dict[str, Any] = {
        "format_version": FORMAT_VERSION,
        "name": str(raw.get("name") or source_name),
        "texture_width": tex_w,
        "texture_height": tex_h,
        "bones": top_bones,
    }
    if isinstance(vp_meta, dict) and vp_meta:
        out["metadata"] = vp_meta
    return out


def export_file(src: Path, dst: Path, indent: int | None = 2) -> None:
    with src.open("r", encoding="utf-8") as fh:
        raw = json.load(fh)
    converted = convert_bbmodel(raw, src.stem)
    dst.parent.mkdir(parents=True, exist_ok=True)
    with dst.open("w", encoding="utf-8") as fh:
        json.dump(converted, fh, indent=indent)
        fh.write("\n")


def watch_directory(src: Path, dst: Path, indent: int | None = 2, interval: float = 0.5) -> int:
    """Watches .bbmodel files under src and re-exports modified files automatically for F3+T iteration."""
    mtimes: dict[Path, float] = {}
    print(f"Watching {src} -> {dst} (Ctrl+C to stop)...")
    try:
        while True:
            current_files = sorted(src.rglob("*.bbmodel")) if src.is_dir() else [src]
            for model_path in current_files:
                if not model_path.is_file():
                    continue
                mtime = model_path.stat().st_mtime
                if mtimes.get(model_path) != mtime:
                    out_path = (
                        (dst / f"{model_path.stem}.json" if dst.is_dir() else dst)
                        if src.is_file()
                        else dst / model_path.relative_to(src).with_suffix(".json")
                    )
                    try:
                        export_file(model_path, out_path, indent=indent)
                        print(f"[exported] {model_path} -> {out_path}")
                    except Exception as exc:
                        print(f"[error] Failed exporting {model_path}: {exc}", file=sys.stderr)
                    mtimes[model_path] = mtime
            time.sleep(interval)
    except KeyboardInterrupt:
        print("\nStopped watching.")
        return 0


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        description="Export Blockbench .bbmodel files into VillagePeople runtime mob model JSONs."
    )
    parser.add_argument(
        "input",
        type=Path,
        nargs="?",
        default=Path("art_src/models"),
        help="Input .bbmodel file or directory (default: art_src/models)",
    )
    parser.add_argument(
        "-o",
        "--output",
        type=Path,
        default=Path("src/main/resources/assets/villagepeople/models/mob"),
        help="Output JSON file or directory (default: src/main/resources/assets/villagepeople/models/mob)",
    )
    parser.add_argument(
        "--compact",
        action="store_true",
        help="Write compact minified JSON instead of indented JSON",
    )
    parser.add_argument(
        "--watch",
        action="store_true",
        help="Continuously watch .bbmodel files and auto-export on save (pair with F3+T in-game)",
    )
    args = parser.parse_args(argv)

    indent = None if args.compact else 2
    src: Path = args.input
    dst: Path = args.output

    if not src.exists():
        print(f"Error: input path does not exist: {src}", file=sys.stderr)
        return 1

    if args.watch:
        return watch_directory(src, dst, indent=indent)

    if src.is_file():
        out_file = dst / f"{src.stem}.json" if dst.is_dir() else dst
        export_file(src, out_file, indent=indent)
        print(f"Exported {src} -> {out_file}")
        return 0

    bbmodels = sorted(src.rglob("*.bbmodel"))
    if not bbmodels:
        print(f"Warning: no .bbmodel files found under {src}", file=sys.stderr)
        return 0

    count = 0
    for model_path in bbmodels:
        rel = model_path.relative_to(src).with_suffix(".json")
        out_path = dst / rel
        export_file(model_path, out_path, indent=indent)
        count += 1

    print(f"Exported {count} .bbmodel file(s) from {src} -> {dst}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
