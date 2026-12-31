"""Verify that a Go Masters APK contains its complete offline runtime."""
import argparse
import hashlib
import json
from pathlib import Path
from zipfile import BadZipFile, ZIP_STORED, ZipFile

from models import MODELS


def verify(path, require_x86_64=False, update=False):
    with ZipFile(path) as apk:
        names = set(apk.namelist())
        required = {
            "AndroidManifest.xml", "classes.dex", "assets/game.cfg",
            "assets/analysis.cfg", "assets/go-problems.bin", "assets/notices/KataGo-networks.txt",
            "assets/rival-lines.txt", "assets/yuki-lines.txt", "assets/hana-lines.txt", "assets/ren-lines.txt",
            "assets/haru-lines.txt", "assets/school-classmates.png", "assets/school-date.png",
            "assets/school-portrait.png", "assets/school-garden.png", "assets/school-room.png",
            "assets/Handjet.ttf", "assets/Handjet-OFL.txt", "assets/novel/book.json", "assets/novel/rival-lines.txt",
        }
        for key in ("rin", "kei", "novel_yuki", "aya", "nana", "dzun", "sota", "novel_mio", "mori"):
            required |= {f"assets/{key}-lines.txt", f"assets/rival-{key}.png"}
        # Every picture that the packed novel mentions.
        if "assets/novel/book.json" in names:
            book = json.loads(apk.read("assets/novel/book.json"))
            pictures = set(book["faces"].values()) | {f"bird-{bird}" for bird, _ in book["card"]["birds"]}
            pictures |= {figure for pair in book["stage"]["figures"].values() for figure in pair}
            for scene in book["scenes"].values():
                for frame in scene["frames"] + [i["frame"] for i in scene.get("inserts", []) if "frame" in i]:
                    pictures |= {frame["bg"], *frame.get("people", []), *frame.get("props", [])}
            required |= {f"assets/novel/art/{picture}.webp" for picture in pictures if picture}
            required |= {f"assets/novel/art/gift-{gift['id']}.webp" for gift in book["fair"]["gifts"]}
        engines = {"lib/arm64-v8a/libkatago.so": 183, "lib/x86_64/libkatago.so": 62}
        arm64, x86_64 = engines
        required.add(arm64)
        if require_x86_64:
            required.add(x86_64)
        models = {
            "assets/" + url.rsplit("/", 1)[-1] + ".model": checksum
            for url, checksum in MODELS
        }
        if update:
            bundled = models.keys() & names
            if bundled:
                raise ValueError("An update must not contain networks: " + ", ".join(sorted(bundled)))
            models = {}
        missing = sorted((required | models.keys()) - names)
        if missing:
            raise ValueError("Missing APK entries: " + ", ".join(missing))
        with apk.open("assets/go-problems.bin") as puzzles:
            header = puzzles.read(8)
            if header[:4] != b"GOP1" or not 1 <= int.from_bytes(header[4:], "big") <= 16000:
                raise ValueError("Missing or invalid offline puzzle catalog")

        for entry, machine in engines.items():
            if entry in names:
                with apk.open(entry) as engine:
                    header = engine.read(20)
                if header[:6] != b"\x7fELF\x02\x01" or int.from_bytes(header[18:20], "little") != machine:
                    raise ValueError(f"Unexpected native engine architecture: {entry}")

        for entry, expected in models.items():
            if apk.getinfo(entry).compress_type != ZIP_STORED:
                raise ValueError(f"Model must be stored as its original gzip archive: {entry}")
            checksum = hashlib.sha256()
            with apk.open(entry) as model:
                for block in iter(lambda: model.read(1024 * 1024), b""):
                    checksum.update(block)
            if checksum.hexdigest() != expected:
                raise ValueError(f"Model SHA-256 mismatch: {entry}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--require-x86-64", action="store_true")
    parser.add_argument("--update", action="store_true", help="an update without the networks")
    args = parser.parse_args()
    try:
        verify(args.apk, args.require_x86_64, args.update)
    except (OSError, ValueError, BadZipFile) as error:
        parser.exit(1, f"{args.apk}: {error}\n")
    print(f"Verified offline APK: {args.apk}")


if __name__ == "__main__":
    main()
