"""Rebuild local test ZIPs without changing the version or publishing a release."""
import argparse
import hashlib
import json
import re
from pathlib import Path
import zipfile
from validate import ROOT, pack_fingerprint


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--validation", required=True, type=Path)
    args = parser.parse_args()
    validation = json.loads(args.validation.read_text(encoding="utf-8"))
    if not validation.get("passed") or validation.get("pack_sha256") != pack_fingerprint():
        raise SystemExit("These pack files have not passed validation; rerun scripts/validate.py.")
    meta = json.loads((ROOT / "solar-radiation/pack.mcmeta").read_text(encoding="utf-8"))
    version = re.search(r"Solar Radiation (\d+\.\d+\.\d+)", meta["pack"]["description"])[1]
    resource_meta = json.loads((ROOT / "solar-radiation-resourcepack/pack.mcmeta").read_text(encoding="utf-8"))
    resource_version = re.search(r"Solar Radiation Resource Pack (\d+\.\d+\.\d+)", resource_meta["pack"]["description"])[1]
    if resource_version != version:
        raise SystemExit("Datapack and resource pack versions must match.")
    minecraft = validation["minecraft"]
    if minecraft != "26.4":
        raise SystemExit("The builder requires Minecraft 26.4 validation.")
    dist = ROOT / "dist"
    dist.mkdir(exist_ok=True)
    checksums = []
    for folder in ("solar-radiation", "solar-radiation-resourcepack"):
        target = dist / f"{folder}_{version}_mc_{minecraft}.zip"
        entries = {path.relative_to(ROOT / folder).as_posix(): path.read_bytes()
                   for path in (ROOT / folder).rglob("*") if path.is_file()}
        for name in ("README.md", "LICENSE", "CHANGELOG.md", "docs/TRANSLATIONS.md", "docs/COMPATIBILITY-26.4.md"):
            entries[name] = (ROOT / name).read_bytes()
        with zipfile.ZipFile(target, "w", compression=zipfile.ZIP_DEFLATED) as archive:
            for name, content in sorted(entries.items()):
                info = zipfile.ZipInfo(name, date_time=(2026, 1, 1, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                archive.writestr(info, content)
        with zipfile.ZipFile(target) as archive:
            assert "pack.mcmeta" in archive.namelist() and archive.testzip() is None
        checksums.append(hashlib.sha256(target.read_bytes()).hexdigest() + "  " + target.name)
        print(target)
    (dist / "SHA256SUMS.txt").write_text("\n".join(checksums) + "\n", encoding="utf-8")
    (dist / "validation.json").write_text(json.dumps(validation, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
