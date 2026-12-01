"""Fetch raw source data for every brand in tools/config/brands.json (in configured order).

Usage: python3 tools/pipeline/fetch_all.py [brand_id ...]
Raw data goes to tools/raw/ (gitignored); HTTP responses are cached in tools/cache/.
"""
from __future__ import annotations

import json
import sys
import time

import net
import rdw

YEARS = (1990, 2026)


def main(ids: list[str]) -> None:
    brands = json.loads((net.ROOT / "tools" / "config" / "brands.json").read_text())["brands"]
    brands = sorted(brands, key=lambda b: b["order"])
    for b in brands:
        if ids and b["id"] not in ids:
            continue
        t = time.time()
        path = rdw.fetch_brand(b, *YEARS)
        print(f"{b['name']}: {path.name} in {time.time() - t:.0f}s", flush=True)


if __name__ == "__main__":
    main(sys.argv[1:])
