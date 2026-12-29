#!/usr/bin/env python3
"""Download one Minecraft Java version (client jar, libraries, assets) into a launcher-style folder.

Usage: python3 scripts/fetch_mc_version.py 26.2 mc
No game files are stored in this repository; they are fetched at build time into an
ignored directory.
"""
import hashlib
import json
import os
import sys
import urllib.request
import concurrent.futures as cf

VERSION_MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"


def sha1_of(path):
    h = hashlib.sha1()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def fetch(url, dest, sha1=None, size=None):
    if os.path.exists(dest) and (size is None or os.path.getsize(dest) == size) and (sha1 is None or sha1_of(dest) == sha1):
        return "skip"
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    last = None
    for _ in range(4):
        try:
            with urllib.request.urlopen(url, timeout=120) as r, open(dest + ".part", "wb") as f:
                while True:
                    block = r.read(1 << 20)
                    if not block:
                        break
                    f.write(block)
            if sha1 and sha1_of(dest + ".part") != sha1:
                raise RuntimeError("sha1 mismatch")
            os.replace(dest + ".part", dest)
            return "ok"
        except Exception as err:  # retry with network errors
            last = err
    print("FAIL", url, last, flush=True)
    return "fail"


def get_json(url):
    with urllib.request.urlopen(url, timeout=120) as r:
        return json.loads(r.read().decode("utf-8"))


def main():
    ver = sys.argv[1] if len(sys.argv) > 1 else "26.2"
    out = sys.argv[2] if len(sys.argv) > 2 else "mc"
    manifest = get_json(VERSION_MANIFEST)
    entry = next((v for v in manifest["versions"] if v["id"] == ver), None)
    if entry is None:
        raise SystemExit("version %s not found in Mojang manifest" % ver)
    meta = get_json(entry["url"])
    os.makedirs(os.path.join(out, "versions", ver), exist_ok=True)
    os.makedirs(os.path.join(out, "libraries"), exist_ok=True)
    os.makedirs(os.path.join(out, "assets", "indexes"), exist_ok=True)
    os.makedirs(os.path.join(out, "assets", "objects"), exist_ok=True)

    client = meta["downloads"]["client"]
    jar_dest = os.path.join(out, "versions", ver, ver + ".jar")
    print("jar:", fetch(client["url"], jar_dest, client["sha1"], client["size"]), flush=True)

    libs = []
    for lib in meta["libraries"]:
        art = (lib.get("downloads") or {}).get("artifact")
        if art:
            libs.append(art)
    print("libraries:", len(libs), flush=True)
    with cf.ThreadPoolExecutor(12) as ex:
        res = list(ex.map(lambda a: fetch(a["url"], os.path.join(out, "libraries", *a["path"].split("/")), a["sha1"], a["size"]), libs))
    failed = sum(1 for _, r in res if r == "fail")
    print("libs ok/fail:", len(res) - failed, failed, flush=True)

    index_info = meta["assetIndex"]
    index_path = os.path.join(out, "assets", "indexes", index_info["id"] + ".json")
    fetch(index_info["url"], index_path, index_info.get("sha1"), index_info.get("size"))
    index = json.load(open(index_path, encoding="utf-8"))
    objects = index["objects"]
    print("assets:", len(objects), flush=True)

    def grab(item):
        name, info = item
        return fetch("https://resources.download.minecraft.net/%s/%s" % (info["hash"][:2], info["hash"]),
                     os.path.join(out, "assets", "objects", info["hash"][:2], info["hash"]), info["hash"], info.get("size"))

    with cf.ThreadPoolExecutor(24) as ex:
        res = list(ex.map(grab, objects.items()))
    failed = sum(1 for r in res if r == "fail")
    print("assets ok/fail:", len(res) - failed, failed, flush=True)
    # the launcher-style metadata file build.py may look for
    meta_out = os.path.join(out, "versions", ver, ver + ".json")
    with open(meta_out, "w", encoding="utf-8") as f:
        json.dump(meta, f)
    print("ALL DONE", flush=True)
    if failed:
        raise SystemExit(1)


if __name__ == "__main__":
    main()