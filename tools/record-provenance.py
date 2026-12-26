#!/usr/bin/env python3
"""Record exact build inputs and unresolved distribution requirements. Not legal certification."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tarfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
FRONTEND = ROOT / "third_party/libretrodroid"
INVENTORY = ROOT / "docs/core-provenance.json"
PATCH = ROOT / "tools/libretrodroid-shared-context.json"


def git(path, *args):
    return subprocess.check_output(["git", "-C", str(path), *args])


def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def git_revision(path):
    return git(path, "rev-parse", "HEAD").decode().strip()


def core_id(filename):
    return Path(filename).name.removeprefix("lib").removesuffix("_libretro_android.so")


def release_blockers(inventory):
    blockers = [key for key, passed in inventory["release_checks"].items() if not passed]
    blockers += ["core:" + name for name, item in inventory["cores"].items()
                 if item["status"] != "verified" or not item.get("source_revision")]
    return blockers


def archive_sources(output):
    app = output / "ApexRGS-app-source.tar.gz"
    subprocess.run(["git", "-C", str(ROOT), "archive", "--format=tar.gz",
                    "--prefix=ApexRGS/", "--output=" + str(app), "HEAD"], check=True)
    native = output / "LibretroDroid-patched-source.tar.gz"
    tracked = git(FRONTEND, "ls-files", "--recurse-submodules", "-z").decode().split("\0")
    manifest = json.loads(PATCH.read_text())
    files = {p for p in tracked if p}
    files.update(item["path"] for item in manifest.get("additions", []))
    with tarfile.open(native, "w:gz") as tar:
        for filename in sorted(files):
            path = FRONTEND / filename
            if path.is_file() or path.is_symlink():
                tar.add(path, arcname="LibretroDroid/" + filename, recursive=False)
            elif not path.is_dir():
                raise FileNotFoundError(path)
    return {path.name: digest(path) for path in (app, native)}


def audit(apk, native_report, output, inventory):
    report = json.loads(native_report.read_text())
    if report["apk_sha256"] != digest(apk):
        raise ValueError("APK and native compatibility report do not match")
    if git_revision(ROOT / "apex-cores") != inventory["binary_collection"]["revision"]:
        raise ValueError("Unexpected bundled-core collection revision")
    if git_revision(FRONTEND) != inventory["native_frontend"]["revision"]:
        raise ValueError("Unexpected LibretroDroid revision")
    packaged = []
    for item in report["libraries"]:
        if not item["file"].endswith("_libretro_android.so"):
            continue
        name = core_id(item["file"])
        record = inventory["cores"].get(name)
        if record is None:
            raise ValueError("Uninventoried emulator core: " + name)
        row = dict(item, core=name, provenance=record)
        if name == "play" and item["abi"] == "arm64-v8a":
            if item["sha256"] != record["known_sha256"]:
                raise ValueError("Play! binary hash changed")
        elif name in ("dolphin", "flycast"):
            source = ROOT / "apex-app/src/main/jniLibs/arm64-v8a" / Path(item["file"]).name
            row["matches_prepared_binary"] = digest(source) == item["sha256"]
        else:
            source = (ROOT / "apex-cores" / ("lemuroid_core_" + name) /
                      "src/main/jniLibs" / item["abi"] / Path(item["file"]).name)
            row["matches_pinned_collection"] = source.is_file() and digest(source) == item["sha256"]
        packaged.append(row)
    if not packaged:
        raise ValueError("No emulator cores found")
    with zipfile.ZipFile(apk) as bundle:
        assets = {entry.filename: {"bytes": entry.file_size}
                  for entry in bundle.infolist() if not entry.is_dir()
                  and not entry.filename.startswith(("lib/", "res/"))
                  and not entry.filename.endswith(".dex")}
        suspicious = sorted(name for name in assets if Path(name).suffix.lower() in
                            {".iso", ".chd", ".cue", ".rom", ".bios", ".gba", ".nds", ".nes", ".sfc"})
    return {
        "status": "TEST_ONLY_NOT_CLEARED_FOR_RELEASE",
        "apk_sha256": report["apk_sha256"],
        "app_revision": git_revision(ROOT),
        "core_collection_revision": git_revision(ROOT / "apex-cores"),
        "native_frontend_revision": git_revision(FRONTEND),
        "native_submodules": git(FRONTEND, "submodule", "status", "--recursive").decode().splitlines(),
        "patch_manifest_sha256": digest(PATCH),
        "source_snapshot_hashes": archive_sources(output),
        "native_libraries": report["libraries"],
        "cores": packaged,
        "assets": assets,
        "rom_like_asset_paths_for_manual_review": suspicious,
        "release_blockers": release_blockers(inventory),
        "warning": "Source snapshots cover app and patched frontend, NOT complete core corresponding source.",
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check-release", action="store_true")
    parser.add_argument("--apk", type=Path)
    parser.add_argument("--native-report", type=Path)
    parser.add_argument("--output", type=Path)
    args = parser.parse_args()
    inventory = json.loads(INVENTORY.read_text())
    if args.check_release:
        blockers = release_blockers(inventory)
        print("Release compliance blockers:", ", ".join(blockers) or "none recorded")
        if blockers:
            raise SystemExit(1)
        return
    if not all((args.apk, args.native_report, args.output)):
        parser.error("Provide --apk, --native-report and --output")
    args.output.mkdir(parents=True, exist_ok=True)
    report = audit(args.apk, args.native_report, args.output, inventory)
    (args.output / "build-provenance.json").write_text(json.dumps(report, indent=2) + "\n")
    print("Recorded", len(report["cores"]), "ABI/core binaries; release remains blocked.")


if __name__ == "__main__":
    main()
