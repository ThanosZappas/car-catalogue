"""Print the commercial-name prefixes of a brand's raw data with car counts, EU-approval share and
years, to help write tools/config/models/<brand>.json.

Usage: python3 tools/pipeline/names_report.py <brand_id> [min_cars]
"""
from __future__ import annotations

import collections
import json
import re
import sys

import rdw
from build import CFG, norm_name


def main(brand_id: str, min_cars: int = 30) -> None:
    groups = rdw.RawBrand(brand_id).groups()
    brand = next(b for b in json.loads((CFG / "brands.json").read_text())["brands"] if b["id"] == brand_id)
    strip = [a.upper() + " " for a in brand["aliases"]]
    stats = collections.defaultdict(lambda: [0, 0, 9999, 0])
    for g in groups:
        if g["voertuigsoort"] != "Personenauto" and g.get("inrichting") != "pick-up truck":
            continue
        n = norm_name(g.get("handelsbenaming", ""))
        for s in strip:
            if n.startswith(s):
                n = n[len(s):]
        toks = re.split(r"[ ,;/]+", n)
        key = []
        for t in toks:
            if re.match(r"^\d[.,]\d", t) or (key and re.match(r"^\d{3,}", t)):
                break
            key.append(t)
            if len(key) == 2:
                break
        st = stats[" ".join(key)]
        c, y = int(g["n"]), int(g["year"])
        st[0] += c
        st[1] += c if (g.get("typegoedkeuringsnummer") or "").startswith("e") else 0
        st[2], st[3] = min(st[2], y), max(st[3], y)
    for k, (n, eu, y1, y2) in sorted(stats.items(), key=lambda kv: -kv[1][0]):
        if n >= min_cars:
            print(f"{n:7d} eu={eu * 100 // max(n, 1):3d}% {y1}-{y2} {k}")


if __name__ == "__main__":
    main(sys.argv[1], int(sys.argv[2]) if len(sys.argv) > 2 else 30)
