"""Create an SQLite file that matches the app's Room schema exactly.

Room exports its schema to app/schemas/<Database class>/<version>.json at build time. Building the
prepopulated database from that file (instead of hand-written SQL) guarantees the asset and the app
agree on every table, column, index and FTS definition, so Room accepts the file on first run.
"""
from __future__ import annotations

import json
import sqlite3
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SCHEMA_DIR = ROOT / "app" / "schemas" / "gr.car_catalogue.data.catalogue.CatalogueDatabase"


def latest_schema() -> dict:
    files = sorted(SCHEMA_DIR.glob("*.json"), key=lambda p: int(p.stem))
    if not files:
        raise SystemExit(f"No Room schema in {SCHEMA_DIR}. Run ./gradlew :app:kspDebugKotlin first.")
    return json.loads(files[-1].read_text())


def create(path: Path, schema: dict) -> sqlite3.Connection:
    """Create a fresh database at `path` with every table, index, view and Room's identity row."""
    if path.exists():
        path.unlink()
    path.parent.mkdir(parents=True, exist_ok=True)
    con = sqlite3.connect(path)
    db = schema["database"]
    for entity in db["entities"]:
        name = entity["tableName"]
        con.execute(entity["createSql"].replace("${TABLE_NAME}", name))
        for idx in entity.get("indices", []):
            con.execute(idx["createSql"].replace("${TABLE_NAME}", name))
        # Room keeps external-content FTS tables in sync with triggers; recreate them too.
        for trig in entity.get("contentSyncTriggers", []):
            con.execute(trig)
    for view in db.get("views", []):
        con.execute(view["createSql"].replace("${VIEW_NAME}", view["viewName"]))
    for q in db.get("setupQueries", []):
        con.execute(q)
    con.execute(f"PRAGMA user_version = {int(db['version'])}")
    con.commit()
    return con


def columns(schema: dict) -> dict[str, list[str]]:
    """Column names per table, in schema order."""
    return {
        e["tableName"]: [f["columnName"] for f in e["fields"]]
        for e in schema["database"]["entities"]
    }


def insert(con: sqlite3.Connection, schema: dict, table: str, rows: list[dict]) -> None:
    """Insert rows (dicts keyed by column name). Unknown keys are an error; missing keys become NULL."""
    cols = columns(schema)[table]
    for r in rows:
        unknown = set(r) - set(cols)
        if unknown:
            raise ValueError(f"{table}: unknown columns {sorted(unknown)}")
    sql = f"INSERT INTO `{table}` ({', '.join('`' + c + '`' for c in cols)}) VALUES ({', '.join('?' * len(cols))})"
    con.executemany(sql, [tuple(r.get(c) for c in cols) for r in rows])
