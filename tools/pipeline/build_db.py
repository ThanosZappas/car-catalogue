"""Build app/src/main/assets/database/catalogue.db (+ catalogue.json) from the pipeline output.

Usage:  python3 tools/pipeline/build_db.py
"""
from __future__ import annotations

import datetime as dt
import hashlib
import json
import sqlite3
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import roomdb  # noqa: E402

ROOT = roomdb.ROOT
CONFIG = ROOT / "tools" / "config"
ASSET_DIR = ROOT / "app" / "src" / "main" / "assets" / "database"


def load_brands() -> list[dict]:
    brands = json.loads((CONFIG / "brands.json").read_text())["brands"]
    return [
        {
            "id": b["id"],
            "name": b["name"],
            "country": b["country"],
            "sort_order": b["order"],
            "logo_asset": b.get("logo"),
        }
        for b in brands
    ]


def content_hash(con: sqlite3.Connection) -> str:
    """Hash of every row in every table, so the data version changes only when the data does."""
    h = hashlib.sha256()
    tables = [r[0] for r in con.execute(
        "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' "
        "AND name NOT LIKE '%_fts%' AND name <> 'room_master_table' ORDER BY name")]
    for t in tables:
        h.update(t.encode())
        for row in con.execute(f"SELECT * FROM `{t}` ORDER BY 1"):
            h.update(repr(row).encode())
    return h.hexdigest()[:10]


def main() -> None:
    schema = roomdb.latest_schema()
    db_path = ASSET_DIR / "catalogue.db"
    con = roomdb.create(db_path, schema)
    roomdb.insert(con, schema, "brand", load_brands())
    con.commit()

    digest = content_hash(con)
    con.execute("VACUUM")
    con.close()

    info = {
        "dataVersion": f"{dt.date.today():%Y.%m.%d}-{digest}",
        "schemaVersion": schema["database"]["version"],
        "generatedAt": dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "variantCount": 0,
    }
    (ASSET_DIR / "catalogue.json").write_text(json.dumps(info, indent=2) + "\n")
    print(f"Wrote {db_path.relative_to(ROOT)} ({db_path.stat().st_size // 1024} KiB), data {info['dataVersion']}")


if __name__ == "__main__":
    main()
