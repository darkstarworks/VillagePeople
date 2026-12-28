#!/usr/bin/env python3
"""Unit tests for tools/bbmodel_export.py covering coordinate transforms, rotations, and Blockbench 5.0 groups."""

from __future__ import annotations

import json
import math
import unittest
from pathlib import Path

import bbmodel_export

ROOT = Path(__file__).resolve().parent.parent


class BbmodelExportTest(unittest.TestCase):
    def test_root_and_child_coordinate_conversion(self) -> None:
        raw = {
            "name": "coord_test",
            "resolution": {"width": 64, "height": 64},
            "elements": [
                {
                    "uuid": "c1",
                    "name": "head_box",
                    "from": [-4.0, 24.0, -4.0],
                    "to": [4.0, 32.0, 4.0],
                    "origin": [0.0, 24.0, 0.0],
                    "uv_offset": [0, 0],
                }
            ],
            "outliner": [
                {
                    "name": "root",
                    "origin": [0.0, 0.0, 0.0],
                    "children": [
                        {
                            "name": "head",
                            "origin": [0.0, 24.0, 0.0],
                            "children": ["c1"],
                        }
                    ],
                }
            ],
        }
        out = bbmodel_export.convert_bbmodel(raw, "coord_test")
        root_bone = out["bones"][0]
        self.assertEqual(root_bone["pivot"], [0.0, 24.0, 0.0])
        head_bone = root_bone["children"][0]
        self.assertEqual(head_bone["pivot"], [0.0, -24.0, 0.0])
        cube = head_bone["cubes"][0]
        self.assertEqual(cube["origin"], [-4.0, -8.0, -4.0])
        self.assertEqual(cube["size"], [8.0, 8.0, 8.0])
        self.assertEqual(cube["uv"], [0, 0])

    def test_rotated_cube_promoted_to_child_bone(self) -> None:
        raw = {
            "name": "rot_test",
            "resolution": {"width": 64, "height": 64},
            "elements": [
                {
                    "uuid": "c1",
                    "name": "visor",
                    "from": [-4.0, 28.0, -5.0],
                    "to": [4.0, 32.0, -4.0],
                    "origin": [0.0, 30.0, -4.0],
                    "rotation": [-18.0, 0.0, 12.0],
                    "uv_offset": [8, 4],
                    "inflate": 0.25,
                    "mirror_uv": True,
                }
            ],
            "outliner": [
                {
                    "name": "head",
                    "origin": [0.0, 24.0, 0.0],
                    "children": ["c1"],
                }
            ],
        }
        out = bbmodel_export.convert_bbmodel(raw, "rot_test")
        head = out["bones"][0]
        self.assertNotIn("cubes", head)
        promoted = head["children"][0]
        self.assertEqual(promoted["pivot"], [0.0, -6.0, -4.0])
        self.assertAlmostEqual(promoted["rotation"][0], math.radians(18.0), places=4)
        self.assertAlmostEqual(promoted["rotation"][2], math.radians(12.0), places=4)
        cube = promoted["cubes"][0]
        self.assertEqual(cube["inflate"], 0.25)
        self.assertTrue(cube["mirror"])

    def test_blockbench_5_uuid_group_lookup_and_emissive_detection(self) -> None:
        raw = {
            "name": "bb5_test",
            "resolution": {"width": 32, "height": 32},
            "groups": [
                {"uuid": "g1", "name": "emissive_lantern", "origin": [2.0, 14.0, 6.0]},
            ],
            "elements": [
                {"uuid": "e1", "name": "core", "from": [1.0, 13.0, 5.0], "to": [3.0, 15.0, 7.0], "uv_offset": [0, 0]},
            ],
            "outliner": [
                {"uuid": "g1", "children": ["e1"]},
            ],
        }
        out = bbmodel_export.convert_bbmodel(raw, "bb5_test")
        bone = out["bones"][0]
        self.assertEqual(bone["name"], "emissive_lantern")
        self.assertTrue(bone["emissive"])
        self.assertEqual(bone["pivot"], [-2.0, 10.0, 6.0])

    def test_all_43_exported_json_models_match_bbmodel_sources(self) -> None:
        art_dir = ROOT / "art_src" / "models"
        res_dir = ROOT / "src" / "main" / "resources" / "assets" / "villagepeople" / "models" / "mob"
        bb_files = sorted(art_dir.rglob("*.bbmodel"))
        self.assertEqual(len(bb_files), 43)
        for bb_path in bb_files:
            rel = bb_path.relative_to(art_dir).with_suffix(".json")
            res_path = res_dir / rel
            self.assertTrue(res_path.is_file(), f"Missing exported JSON for {bb_path}")
            fresh = bbmodel_export.convert_bbmodel(json.loads(bb_path.read_text(encoding="utf-8")), bb_path.stem)
            shipped = json.loads(res_path.read_text(encoding="utf-8"))
            self.assertEqual(fresh, shipped, f"Exported JSON out of sync with .bbmodel: {rel}")


if __name__ == "__main__":
    unittest.main()
