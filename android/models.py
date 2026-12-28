"""The two neural networks of the app: pinned addresses, checksums and a cached download."""
import hashlib
import os
from pathlib import Path
import shutil
import tempfile
from urllib.request import Request, urlopen

ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / "external" / "models"
MEDIA = "https://media.katagotraining.org/uploaded/networks/"
# The main network evaluates positions, the human one chooses moves in the manner of a rank.
MODELS = [
    (MEDIA + "models/kata1/kata1-b10c128-s1141046784-d204142634.txt.gz",
     "3d8a24697ba25fe4da39af4c2b6bd405907b0ad8295322f5a550fa2d8fe4a2f4"),
    (MEDIA + "models_extra/b18c384nbt-humanv0.bin.gz",
     "637746e44f0efe00ad1245a50aa9bbf0716efe364c43965ead97bd6835d84ab5"),
]


def digest(path):
    h = hashlib.sha256()
    with path.open("rb") as f:
        for block in iter(lambda: f.read(1024 * 1024), b""):
            h.update(block)
    return h.hexdigest()


def fetch(url, expected):
    CACHE.mkdir(parents=True, exist_ok=True)
    target = CACHE / url.rsplit("/", 1)[1]
    if target.exists() and digest(target) == expected:
        return target
    print(f"Downloading {target.name}", flush=True)
    with tempfile.TemporaryDirectory(dir=CACHE) as tmp:
        part = Path(tmp) / target.name
        request = Request(url, headers={"User-Agent": "GoMastersAI/0.2 (app build)"})
        with urlopen(request, timeout=90) as response, part.open("wb") as f:
            shutil.copyfileobj(response, f)
        if digest(part) != expected:
            raise ValueError(f"SHA-256 mismatch: {target.name}")
        os.replace(part, target)
    return target
