"""Publish the selected photos for free: a 'photos' branch of the public GitHub repo, served by the
jsDelivr CDN (DECISIONS.md #59). Replaces the R2 plan, which needed a payment card.

Usage:  python3 tools/pipeline/publish_photos.py <work-dir>
  - re-encodes tools/raw/photos/*.webp so the whole set stays under jsDelivr's ~50 MB limit
  - writes CREDITS.md (title, author, licence and Commons page of every photo)
  - commits everything to an orphan branch 'photos' in <work-dir> and pushes it to origin
  - prints the base URL for gradle.properties (pinned to the pushed commit, so it never changes)
"""
from __future__ import annotations

import io
import json
import shutil
import subprocess
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
SRC = ROOT / "tools" / "raw" / "photos"
REPO = "ThanosZappas/car-catalogue"
BRANCH = "photos"
PREFIX = "v1"
LIMIT = 45 * 1024 * 1024


def encode(path: Path, width: int, quality: int) -> bytes:
    img = Image.open(path).convert("RGB")
    img.thumbnail((width, width))
    buf = io.BytesIO()
    img.save(buf, "WEBP", quality=quality, method=6)
    return buf.getvalue()


def git(work: Path, *args: str) -> str:
    return subprocess.run(["git", *args], cwd=work, check=True, capture_output=True, text=True).stdout.strip()


def main(work: Path) -> None:
    meta = {k: v for k, v in json.loads((SRC / "photos.json").read_text()).items() if v}
    files = sorted(SRC.glob("*.webp"))
    for width, quality in ((1024, 70), (960, 66), (880, 62), (800, 58)):
        data = {f.name: encode(f, width, quality) for f in files}
        total = sum(len(b) for b in data.values())
        print(f"{width}px q{quality}: {total / 1048576:.1f} MB for {len(data)} photos")
        if total <= LIMIT:
            break
    else:
        raise SystemExit("photos do not fit the size limit")

    if work.exists():
        shutil.rmtree(work)
    (work / PREFIX).mkdir(parents=True)
    for name, b in data.items():
        (work / PREFIX / name).write_bytes(b)
    rows = ["# Car Catalogue photos", "",
            "Photos used by the Car Catalogue app, resized. Every photo comes from Wikimedia Commons and keeps",
            "its licence; follow the source link for the original and full licence terms.", "",
            "| File | Photo | Author | Licence |", "|---|---|---|---|"]
    for gid, m in sorted(meta.items()):
        author = (m.get("author") or "unknown").replace("|", "/")
        title = m["title"].replace("|", "/")
        rows.append(f"| `{PREFIX}/{m['file']}` | [{title}]({m['source_url']}) | {author} | {m.get('license') or ''} |")
    (work / "CREDITS.md").write_text("\n".join(rows) + "\n")

    url = subprocess.run(["git", "remote", "get-url", "origin"], cwd=ROOT, check=True, capture_output=True, text=True).stdout.strip()
    git(work, "init", "-q", "-b", BRANCH)
    git(work, "remote", "add", "origin", url)
    git(work, "add", "-A")
    git(work, "-c", "user.name=" + git(ROOT, "config", "user.name"), "-c", "user.email=" + git(ROOT, "config", "user.email"),
        "commit", "-q", "-m", "Car photos (Wikimedia Commons, see CREDITS.md)\n\nCo-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>")
    sha = git(work, "rev-parse", "HEAD")
    subprocess.run(["git", "push", "-q", "--force", "origin", f"{BRANCH}:{BRANCH}"], cwd=work, check=True, timeout=600)
    print(f"pushed {sha}")
    print(f"carCatalogue.photoBaseUrl=https://cdn.jsdelivr.net/gh/{REPO}@{sha}/")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
