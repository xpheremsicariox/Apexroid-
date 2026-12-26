#!/usr/bin/env python3
"""Fetch official Android Dolphin + Flycast binaries; normalize Dolphin Sys assets."""
import hashlib
import io
import pathlib
import re
import subprocess
import urllib.request
import zipfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
CORE = "https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/dolphin_libretro_android.so.zip"
ASSETS = "https://buildbot.libretro.com/assets/system/Dolphin.zip"
APP = ROOT / "apex-app/src/main"
FLYCAST = "https://buildbot.libretro.com/nightly/android/latest/arm64-v8a/flycast_libretro_android.so.zip"
# Hard hash lock, fail-closed: the buildbot "latest" nightly is
# mutable, so a silent binary/source change must go red until a
# deliberate bump commit updates this constant (and provenance).
# Verified 2026-12-25: zip 4913862 bytes, .so 17208920 bytes,
# ELF AArch64, retro_* exports, 16K LOAD alignment.
FLYCAST_SHA256 = "365c16471e0a8742358b442eaa9957615b468862c0cb5cd5abcc7bd1d38065a7"
FLYCAST_SIZE = 17208920


def download(url):
    print("Downloading", url, flush=True)
    with urllib.request.urlopen(url, timeout=90) as response:
        data = response.read(64 * 1024 * 1024 + 1)
    if not data or len(data) > 64 * 1024 * 1024:
        raise ValueError("Unexpected download size")
    return data


def prepare_flycast():
    core_path = APP / "jniLibs/arm64-v8a/libflycast_libretro_android.so"
    core_path.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(io.BytesIO(download(FLYCAST))) as archive:
        names = [name for name in archive.namelist()
                 if pathlib.PurePosixPath(name).name == "flycast_libretro_android.so"]
        if len(names) != 1:
            raise ValueError("Expected one Flycast library")
        info = archive.getinfo(names[0])
        if info.file_size != FLYCAST_SIZE:
            raise ValueError("Unexpected Flycast core size: %d" % info.file_size)
        binary = archive.read(info)
    if binary[:5] != b"\x7fELF\x02" or binary[5] != 1 or binary[18:20] != b"\xb7\x00":
        raise ValueError("Flycast binary is not little-endian AArch64 ELF")
    digest = hashlib.sha256(binary).hexdigest()
    if digest != FLYCAST_SHA256:
        raise ValueError(
            "Flycast nightly changed from hash lock: " + digest +
            " (deliberate bump: update FLYCAST_SHA256/FLYCAST_SIZE + provenance)")
    # Catch frontend key drift even when the binary itself still matches the lock.
    options = ROOT / "apex-shared/src/main/java/com/pheremsicario/apexrgs/lib/core/FlycastOptions.kt"
    keys = re.findall(r'const val \w+ = "((?:flycast|reicast)_\w+)"', options.read_text(encoding="utf-8"))
    missing = [key for key in keys if key.encode() + b"\0" not in binary]
    if not keys or missing:
        raise ValueError("Check Flycast option keys against the pinned core: " + repr(missing))
    core_path.write_bytes(binary)
    symbols = subprocess.check_output(["readelf", "--dyn-syms", "--wide", str(core_path)], text=True)
    for symbol in ("retro_init", "retro_load_game", "retro_run", "retro_set_environment",
                   "retro_serialize", "retro_unserialize", "retro_get_memory_data"):
        if not any(line.split()[-1:] == [symbol] and " UND " not in line for line in symbols.splitlines()):
            raise ValueError("Missing exported symbol: " + symbol)
    print("Flycast ARM64 SHA256:", digest)


def main():
    prepare_flycast()
    core_path = APP / "jniLibs/arm64-v8a/libdolphin_libretro_android.so"
    core_path.parent.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(io.BytesIO(download(CORE))) as archive:
        names = [name for name in archive.namelist()
                 if pathlib.PurePosixPath(name).name == "dolphin_libretro_android.so"]
        if len(names) != 1:
            raise ValueError("Expected one Dolphin library")
        info = archive.getinfo(names[0])
        if not 64 <= info.file_size <= 64 * 1024 * 1024:
            raise ValueError("Unexpected uncompressed Dolphin core size")
        binary = archive.read(info)
    if binary[:5] != b"\x7fELF\x02" or binary[5] != 1 or binary[18:20] != b"\xb7\x00":
        raise ValueError("Dolphin binary is not little-endian AArch64 ELF")
    core_path.write_bytes(binary)
    symbols = subprocess.check_output(["readelf", "--dyn-syms", "--wide", str(core_path)], text=True)
    for symbol in ("retro_init", "retro_load_game", "retro_run", "retro_set_environment"):
        if not any(line.split()[-1:] == [symbol] and " UND " not in line for line in symbols.splitlines()):
            raise ValueError("Missing exported symbol: " + symbol)
    digest = hashlib.sha256(binary).hexdigest()
    print("Dolphin ARM64 SHA256:", digest)
    # Optional strict lock for release builds; debug nightlies remain explicitly mutable.
    import os
    expected = os.environ.get("APEX_DOLPHIN_SHA256")
    if expected and digest != expected.lower():
        raise ValueError("Dolphin binary changed from the requested release lock")

    assets = APP / "assets"
    assets.mkdir(parents=True, exist_ok=True)
    buffer = io.BytesIO()
    total = 0
    seen = set()
    with zipfile.ZipFile(io.BytesIO(download(ASSETS))) as source:
        with zipfile.ZipFile(buffer, "w", compression=zipfile.ZIP_DEFLATED) as dest:
            for entry in source.infolist():
                parts = pathlib.PurePosixPath(entry.filename).parts
                if "Sys" not in parts or entry.is_dir():
                    continue
                relative = parts[parts.index("Sys") + 1:]
                if not relative or ".." in relative or any("\\" in part for part in relative):
                    raise ValueError("Invalid system file path")
                name = "/".join(relative)
                if name in seen:
                    raise ValueError("Duplicate system file: " + name)
                seen.add(name)
                total += entry.file_size
                if total > 128 * 1024 * 1024:
                    raise ValueError("Dolphin Sys archive exceeds size limit")
                dest.writestr(name, source.read(entry))
    if not any(name.startswith("GameSettings/") for name in seen):
        raise ValueError("Dolphin Sys package missing GameSettings")
    data = buffer.getvalue()
    (assets / "dolphin-sys.zip").write_bytes(data)
    (assets / "dolphin-sys.sha256").write_text(hashlib.sha256(data).hexdigest() + "\n")
    print("Prepared", len(seen), "Dolphin system files; SHA256:", hashlib.sha256(data).hexdigest())


if __name__ == "__main__":
    main()
