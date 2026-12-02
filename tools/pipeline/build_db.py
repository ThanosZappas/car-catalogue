"""Write app/src/main/assets/database/catalogue.db (+ catalogue.json) and missing_cars.csv.

Usage:  python3 tools/pipeline/build_db.py

Inputs: tools/config/brands.json, tools/config/models/*.json, tools/out/<brand>.variants.json and
        tools/out/<brand>.missing.json (from build.py). Brands without built data are still listed.
"""
from __future__ import annotations

import collections
import csv
import datetime as dt
import hashlib
import json
import re
import sqlite3
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import roomdb  # noqa: E402

ROOT = roomdb.ROOT
CONFIG = ROOT / "tools" / "config"
OUT = ROOT / "tools" / "out"
ASSET_DIR = ROOT / "app" / "src" / "main" / "assets" / "database"
MISSING_CSV = ROOT / "missing_cars.csv"
TODAY = dt.date.today().isoformat()

SOURCES = [
    {"id": "rdw", "name": "RDW Open Data: Dutch vehicle register and EU type-approval register",
     "url": "https://opendata.rdw.nl/", "license": "CC0 1.0", "retrieved": TODAY},
    {"id": "wikipedia-en", "name": "English Wikipedia (curated facts, URL per field in provenance)",
     "url": "https://en.wikipedia.org/", "license": "CC BY-SA 4.0", "retrieved": TODAY},
    {"id": "commons", "name": "Wikimedia Commons (photos; author and licence per photo)",
     "url": "https://commons.wikimedia.org/", "license": "per photo", "retrieved": TODAY},
]
FUEL_WORDS = {
    "PETROL": "petrol gasoline benzine", "DIESEL": "diesel", "HYBRID": "hybrid hev",
    "PLUG_IN_HYBRID": "plug-in plugin phev hybrid", "ELECTRIC": "electric ev bev", "LPG": "lpg",
    "CNG": "cng", "HYDROGEN": "hydrogen fuel-cell fcev",
}


def slug(s: str) -> str:
    return re.sub(r"[^a-z0-9.+]+", "-", s.lower()).strip("-")


def words(*parts) -> str:
    """Lower-case search words, adding compact spellings (c-hr -> chr, e:ny1 -> eny1)."""
    out: list[str] = []
    for p in parts:
        if not p:
            continue
        for w in re.split(r"[\s/,;()]+", str(p).lower()):
            w = w.strip(".:")
            if not w:
                continue
            out.append(w)
            compact = re.sub(r"[-:+]", "", w)
            if compact != w and compact:
                out.append(compact)
    return " ".join(dict.fromkeys(out))


def load_brands() -> list[dict]:
    return sorted(json.loads((CONFIG / "brands.json").read_text())["brands"], key=lambda b: b["order"])


PHOTOS_META = ROOT / "tools" / "raw" / "photos" / "photos.json"
PHOTO_PREFIX = "v1/"  # path prefix on the photo host; bump when photos are re-encoded


def load_photo_groups() -> tuple[dict[str, dict], dict[str, dict]]:
    """(variant id -> photo group, group id -> photo metadata or missing)."""
    gpath = OUT / "photo_groups.json"
    groups = json.loads(gpath.read_text()) if gpath.exists() else []
    meta = json.loads(PHOTOS_META.read_text()) if PHOTOS_META.exists() else {}
    by_variant = {vid: g for g in groups for vid in g["variant_ids"]}
    return by_variant, {gid: m for gid, m in meta.items() if m}


def main() -> None:
    schema = roomdb.latest_schema()
    group_of, photos = load_photo_groups()
    generation_rows, image_rows = {}, []
    db_path = ASSET_DIR / "catalogue.db"
    con = roomdb.create(db_path, schema)
    brands = load_brands()
    roomdb.insert(con, schema, "brand", [
        {"id": b["id"], "name": b["name"], "country": b["country"], "sort_order": b["order"], "logo_asset": b.get("logo"),
         "car_gr_slug": b.get("car_gr", b["id"]), "car_gr_model_pages": 1 if b.get("car_gr_model_pages", True) else 0}
        for b in brands
    ])

    models_rows, variant_rows, missing_rows = [], [], []
    for b in brands:
        vpath = OUT / f"{b['id']}.variants.json"
        if not vpath.exists():
            continue
        cfg = json.loads((CONFIG / "models" / f"{b['id']}.json").read_text())
        mcfg = {m["name"]: m for m in cfg["models"]}
        variants = json.loads(vpath.read_text())
        by_model = collections.defaultdict(list)
        for v in variants:
            by_model[v["model"]].append(v)
        for model, vs in by_model.items():
            mid = f"{b['id']}/{slug(model)}"
            models_rows.append({
                "id": mid, "brand_id": b["id"], "name": model,
                "year_from": min(v["year_from"] for v in vs), "year_to": max(v["year_to"] for v in vs),
                "variant_count": len(vs), "generation_count": 0,
                "popularity": sum(v["popularity"] for v in vs),
                "car_gr_name": mcfg.get(model, {}).get("car_gr"),
            })
            best_photo = None
            for v in sorted(vs, key=lambda v: -v["popularity"]):
                g = group_of.get(v["id"])
                if g and g["id"] in photos and best_photo is None:
                    best_photo = PHOTO_PREFIX + photos[g["id"]]["file"]
            models_rows[-1]["image_path"] = best_photo
            for v in vs:
                prov = v.get("provenance") or {}
                g = group_of.get(v["id"])
                if g and g["id"] not in generation_rows:
                    generation_rows[g["id"]] = {
                        "id": g["id"], "model_id": mid, "brand_id": b["id"], "code": None,
                        "name": f"{model} ({g['year_from']}–{g['year_to']})" if g["year_from"] != g["year_to"] else f"{model} ({g['year_from']})",
                        "year_from": g["year_from"], "year_to": g["year_to"],
                    }
                    m = photos.get(g["id"])
                    if m:
                        image_rows.append({
                            "id": g["id"], "generation_id": g["id"], "body_type": None if g["body"] == "ANY" else g["body"],
                            "path": PHOTO_PREFIX + m["file"], "width": m["width"], "height": m["height"],
                            "author": m.get("author") or None, "license": m.get("license") or None,
                            "license_url": m.get("license_url"), "source_url": m["source_url"],
                        })
                variant_rows.append({
                    "id": v["id"], "brand_id": b["id"], "model_id": mid, "generation_id": g["id"] if g else None,
                    "name": v["name"], "year_from": v["year_from"], "year_to": v["year_to"],
                    "engine_cc": v["engine_cc"], "fuel": v["fuel"], "fuel_detail": v["fuel_detail"],
                    "transmission": v["transmission"], "gearbox": v["gearbox"],
                    "power_hp": v["power_hp"], "power_kw": v["power_kw"], "drivetrain": v["drivetrain"],
                    "body_type": v["body_type"], "doors": v["doors"], "engine_code": v["engine_code"],
                    "co2_nedc": v["co2_nedc"], "co2_nedc_max": v["co2_nedc_max"],
                    "co2_wltp": v["co2_wltp"], "co2_wltp_max": v["co2_wltp_max"],
                    "consumption_nedc": v["consumption_nedc"], "consumption_wltp": v["consumption_wltp"],
                    "weight_kg": v["weight_kg"], "popularity": v["popularity"],
                    "search_text": words(
                        b["name"], *b.get("aliases", []), model, v["name"], *v.get("designations", []),
                        f"{v['engine_cc'] / 1000:.1f}" if v["engine_cc"] else None,
                        FUEL_WORDS[v["fuel"]], v["transmission"], v["gearbox"], v["drivetrain"],
                        v["body_type"], v["engine_code"], f"{v['power_hp']}hp" if v["power_hp"] else None,
                        *v.get("source_names", []),
                    ),
                    "source_ids": "rdw" + (",wikipedia-en" if any(str(x).startswith("curated:https://en.wikipedia.org")
                                                                   for x in prov.values()) else ""),
                    "provenance": json.dumps(prov, sort_keys=True) if prov else None,
                })
        mpath = OUT / f"{b['id']}.missing.json"
        if mpath.exists():
            agg = collections.defaultdict(lambda: {"count": 0, "names": collections.Counter()})
            for r in json.loads(mpath.read_text()):
                k = (b["name"], r["model"], r["year"], "+".join(r["missing"]))
                agg[k]["count"] += r["count"]
                agg[k]["names"][r["name"]] += r["count"]
            for (brand, model, year, miss), a in sorted(agg.items()):
                missing_rows.append([brand, model, year, miss.replace("+", ", "), "RDW register; RDW EU type approvals",
                                     a["count"], "; ".join(n for n, _ in a["names"].most_common(4))])
        found = set(by_model)
        for m in cfg.get("expected", []):
            if m not in found:
                missing_rows.append([b["name"], m, "", "all (model not found in sources)", "RDW register; RDW EU type approvals", 0, ""])

    roomdb.insert(con, schema, "model", models_rows)
    roomdb.insert(con, schema, "generation", list(generation_rows.values()))
    roomdb.insert(con, schema, "variant", variant_rows)
    roomdb.insert(con, schema, "image", image_rows)
    roomdb.insert(con, schema, "source", SOURCES)
    con.execute("INSERT INTO variant_fts(variant_fts) VALUES('rebuild')")
    roomdb.insert(con, schema, "meta", [
        {"key": "built", "value": TODAY},
        {"key": "variant_count", "value": str(len(variant_rows))},
        {"key": "model_count", "value": str(len(models_rows))},
        {"key": "photo_count", "value": str(len(image_rows))},
    ])
    con.commit()
    digest = content_hash(con)
    con.execute("VACUUM")
    con.close()

    info = {
        "dataVersion": f"{dt.date.today():%Y.%m.%d}-{digest}",
        "schemaVersion": schema["database"]["version"],
        "generatedAt": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "variantCount": len(variant_rows),
    }
    (ASSET_DIR / "catalogue.json").write_text(json.dumps(info, indent=2) + "\n")
    with MISSING_CSV.open("w", newline="") as f:
        w = csv.writer(f)
        w.writerow(["brand", "model", "year", "missing_fields", "sources_tried", "registered_cars", "source_descriptions"])
        w.writerows(missing_rows)
    print(f"Wrote {db_path.relative_to(ROOT)} ({db_path.stat().st_size // 1024} KiB): "
          f"{len(models_rows)} models, {len(variant_rows)} variants; data {info['dataVersion']}")
    print(f"Wrote {MISSING_CSV.relative_to(ROOT)}: {len(missing_rows)} rows")


def content_hash(con: sqlite3.Connection) -> str:
    """Hash of every row, so the data version changes only when the data does."""
    h = hashlib.sha256()
    tables = [r[0] for r in con.execute(
        "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' "
        "AND name NOT LIKE '%_fts%' AND name NOT IN ('room_master_table', 'meta') ORDER BY name")]
    for t in tables:
        h.update(t.encode())
        for row in con.execute(f"SELECT * FROM `{t}` ORDER BY 1"):
            h.update(repr(row).encode())
    return h.hexdigest()[:10]


if __name__ == "__main__":
    main()
