import json
from pathlib import Path
import tempfile
import unittest
import sys

sys.path.insert(0, str(Path(__file__).resolve().parent))

import rebase_patches_264
from buildlib import io_utils


class RebaseReportTests(unittest.TestCase):
    def test_exact_output_is_candidate_even_when_raw_hash_changed(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            raw = root / "raw"
            patches = root / "patches"
            source = raw / "p" / "A.java"
            source.parent.mkdir(parents=True)
            patches.mkdir()
            source.write_text("class A { int value = 2; }\n", encoding="utf-8")
            edit_path = patches / "a.json"
            edit_path.write_text(json.dumps([{"start": "class A { int value = 2; }\n".index("2"), "delete": 1, "insert": "3"}]), encoding="utf-8")
            generated = "class A { int value = 3; }\n"
            manifest = {
                "minecraft": {"version": "26.4.1"},
                "classes": {
                    "p/A": {
                        "raw": io_utils.text_sha256("class A { int value = 1; }\n"),
                        "outputs": [{"path": "target_teavm_263/src/main/java/p/A.java",
                                      "edits": "a.json", "sha256": io_utils.text_sha256(generated)}],
                    }
                },
            }
            manifest_path = root / "manifest.json"
            manifest_path.write_text(json.dumps(manifest), encoding="utf-8")
            report = rebase_patches_264.analyze(manifest_path, raw, patches)
            self.assertEqual(report["counts"]["exact"], 1)
            self.assertFalse(report["exact"][0]["raw_match"])
            self.assertEqual(report["counts"]["raw_mismatch"], 1)

    def test_missing_and_mismatched_families_are_reported(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            raw = root / "raw"
            patches = root / "patches"
            raw.mkdir()
            patches.mkdir()
            edit_path = patches / "b.json"
            edit_path.write_text("[]", encoding="utf-8")
            manifest = {"classes": {
                "p/Missing": {"raw": "0" * 64, "outputs": [{"path": "port263/java/p/Missing.java", "edits": "b.json", "sha256": "0" * 64}]},
                "p/Bad": {"raw": "0" * 64, "outputs": [{"path": "port263/java/p/Bad.java", "edits": "b.json", "sha256": "0" * 64}]},
            }}
            bad = raw / "p" / "Bad.java"
            bad.parent.mkdir(parents=True)
            bad.write_text("class Bad {}\n", encoding="utf-8")
            manifest_path = root / "manifest.json"
            manifest_path.write_text(json.dumps(manifest), encoding="utf-8")
            report = rebase_patches_264.analyze(manifest_path, raw, patches)
            self.assertEqual(report["counts"]["raw_missing"], 1)
            self.assertEqual(report["counts"]["output_mismatch"], 1)
            self.assertEqual({item["class"] for item in report["missing"]}, {"p/Missing"})
            self.assertEqual({item["class"] for item in report["mismatched"]}, {"p/Bad"})


if __name__ == "__main__":
    unittest.main()
