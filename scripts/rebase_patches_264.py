#!/usr/bin/env python3
"""Report 26.4 patch families that replay to exact manifest output hashes.

This tool is deliberately read-only. It never edits patches/manifest.json or
copies generated Java into a build tree. Give it a Vineflower raw-source
directory and it emits a JSON report describing exact candidates, mismatches,
and missing families.
"""
import argparse
import json
import os
from pathlib import Path
import sys

ROOT = Path(__file__).resolve().parents[1]
SCRIPTS = ROOT / "scripts"
sys.path.insert(0, str(SCRIPTS))

from buildlib import io_utils
from source_edits import apply_edits


def _source_path(raw_dir, entry):
    outputs = entry.get("outputs", ())
    for output in outputs:
        path = str(output.get("path", "")).replace("\\", "/")
        if "/java/" in path:
            return raw_dir / path.split("/java/", 1)[1]
    return None


def analyze(manifest_path, raw_dir, patch_dir):
    manifest = json.loads(Path(manifest_path).read_text(encoding="utf-8"))
    raw_dir = Path(raw_dir)
    patch_dir = Path(patch_dir)
    classes = manifest.get("classes", {})
    report = {
        "minecraft": manifest.get("minecraft", {}).get("version"),
        "raw_dir": str(raw_dir),
        "counts": {"families": len(classes), "exact": 0, "raw_missing": 0,
                    "raw_mismatch": 0, "output_mismatch": 0, "invalid": 0},
        "exact": [],
        "missing": [],
        "mismatched": [],
        "invalid": [],
    }
    for name, entry in sorted(classes.items()):
        source_path = _source_path(raw_dir, entry)
        if source_path is None or not source_path.is_file():
            report["counts"]["raw_missing"] += 1
            report["missing"].append({"class": name, "source": str(source_path) if source_path else None})
            continue
        try:
            raw = source_path.read_text(encoding="utf-8")
            raw_hash = io_utils.text_sha256(raw)
            raw_match = raw_hash == entry.get("raw")
            outputs = []
            all_outputs_match = True
            for output in entry.get("outputs", ()):
                edit_path = patch_dir / output["edits"]
                edits = json.loads(edit_path.read_text(encoding="utf-8"))
                generated = apply_edits(raw, edits)
                output_hash = io_utils.text_sha256(generated)
                matched = output_hash == output.get("sha256")
                all_outputs_match = all_outputs_match and matched
                outputs.append({
                    "path": output.get("path"),
                    "edits": output.get("edits"),
                    "sha256": output_hash,
                    "expected": output.get("sha256"),
                    "match": matched,
                })
            item = {"class": name, "source": str(source_path), "raw_sha256": raw_hash,
                    "raw_expected": entry.get("raw"), "raw_match": raw_match,
                    "outputs": outputs}
            if all_outputs_match:
                report["counts"]["exact"] += 1
                report["exact"].append(item)
            else:
                report["counts"]["output_mismatch"] += 1
                report["mismatched"].append(item)
            if not raw_match:
                report["counts"]["raw_mismatch"] += 1
        except (OSError, UnicodeError, ValueError, json.JSONDecodeError) as error:
            report["counts"]["invalid"] += 1
            report["invalid"].append({"class": name, "source": str(source_path), "error": str(error)})
    return report


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--manifest", default=str(ROOT / "patches" / "manifest.json"))
    parser.add_argument("--raw-dir", default=str(ROOT / "build" / "raw264"))
    parser.add_argument("--patch-dir", default=str(ROOT / "patches"))
    parser.add_argument("--output", help="write the JSON report to this path")
    args = parser.parse_args(argv)
    report = analyze(args.manifest, args.raw_dir, args.patch_dir)
    encoded = json.dumps(report, indent=2, sort_keys=True) + "\n"
    if args.output:
        output = Path(args.output)
        output.parent.mkdir(parents=True, exist_ok=True)
        output.write_text(encoded, encoding="utf-8")
    else:
        print(encoded, end="")
    counts = report["counts"]
    print("REBASE264: %d families, %d exact, %d missing, %d output mismatches, %d invalid" %
          (counts["families"], counts["exact"], counts["raw_missing"],
           counts["output_mismatch"], counts["invalid"]), file=sys.stderr)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
