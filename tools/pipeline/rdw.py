"""Source adapter: RDW Open Data (Netherlands vehicle authority), licence CC0.

Three kinds of data are combined:
1. Registered vehicles (m9d7-ebf2), aggregated per distinct version and year of first registration:
   brand, commercial name, cc, body, doors, seats, mass, EU type-approval keys, and how many cars.
2. Fuel/emissions per registration plate (8ys7-d773), read for one sample plate per version:
   fuel, net power (kW), CO2 NEDC and WLTP, consumption, hybrid class.
3. EU type-approval register ("TGK" tables), joined on approval number + variant + version:
   gearbox type and gears, engine code and cc, driven axles, body code, energy sources.

Memory: pages are streamed into tools/raw/rdw/<brand>.sqlite one at a time and only the fields the
build needs are kept, so even the largest brand never holds the whole register in RAM.
The Dutch market is used as a stand-in for the European market (DECISIONS.md).
"""
from __future__ import annotations

import json
import sqlite3
import urllib.parse
from collections import defaultdict
from pathlib import Path
from typing import Iterator

import net

BASE = "https://opendata.rdw.nl/resource"
REGISTERED = "m9d7-ebf2"
FUEL = "8ys7-d773"
TGK = {
    "gearbox": "7rjk-eycs",
    "engine": "4by9-ammk",
    "axles": "xhyb-w7xt",
    "body": "ky2r-jqad",
    "energy": "gr7t-qfnb",
    "names": "x5v3-sewk",
}
# Fields kept per TGK table (everything else is dropped before it is stored).
TGK_KEEP = {
    "gearbox": ("codetypeversnellingsbak", "aantalversnellingenondergrens", "aantalversnellingenbovengrens"),
    "engine": ("motorcode", "cilinderinhoud"),
    "axles": ("volgnummeras", "aangedrevenasindicator"),
    "body": ("codecarrosserietype",),
    "energy": ("codeenergiebron",),
    "names": ("handelsbenamingfabrikant",),
}
FUEL_KEEP = (
    "brandstof_omschrijving", "klasse_hybride_elektrisch_voertuig", "nettomaximumvermogen",
    "netto_max_vermogen_elektrisch", "co2_uitstoot_gecombineerd", "co2_uitstoot_gewogen",
    "emissie_co2_gecombineerd_wltp", "emis_co2_gewogen_gecombineerd_wltp", "brandstofverbruik_gecombineerd",
    "brandstofverbruik_gewogen_gecombineerd", "brandstof_verbruik_gecombineerd_wltp",
    "brandstof_verbruik_gewogen_gecombineerd_wltp",
)
PAGE = 50000  # unchanged so cached responses keep matching
RAW = net.ROOT / "tools" / "raw" / "rdw"


def pages(dataset: str, **params: str) -> Iterator[list[dict]]:
    """Run a SoQL query and yield one page of rows at a time (not cached on disk: the useful part
    of every page goes straight into the brand's SQLite file)."""
    offset = 0
    while True:
        q = {f"${k}": v for k, v in params.items()}
        q["$limit"] = str(PAGE)
        q["$offset"] = str(offset)
        page = net.get_json(f"{BASE}/{dataset}.json?" + urllib.parse.urlencode(q), min_interval=1.0, cache=False)
        if isinstance(page, dict):
            raise RuntimeError(f"RDW error: {page}")
        yield page
        if len(page) < PAGE:
            return
        offset += PAGE


def _quote(s: str) -> str:
    return "'" + s.replace("'", "''") + "'"


def _group_query(makes: list[str], year_from: int, year_to: int) -> dict:
    cols = [
        "merk", "handelsbenaming", "voertuigsoort", "inrichting", "cilinderinhoud", "aantal_deuren",
        "aantal_zitplaatsen", "typegoedkeuringsnummer", "variant", "uitvoering", "europese_voertuigcategorie",
    ]
    year = "date_extract_y(datum_eerste_toelating_dt)"
    return dict(
        select=", ".join(cols) + f", {year} as year, count(*) as n, min(kenteken) as plate, "
               "avg(massa_ledig_voertuig) as mass_empty, avg(massa_rijklaar) as mass_running",
        where=(f"merk in ({', '.join(_quote(m) for m in makes)}) "
               f"AND voertuigsoort in ('Personenauto', 'Bedrijfsauto') "
               f"AND {year} between {year_from} and {year_to}"),
        group=", ".join(cols) + ", year",
        order=", ".join(cols) + ", year",
    )


def db_path(brand_id: str) -> Path:
    return RAW / f"{brand_id}.sqlite"


def _tgk_batches(con: sqlite3.Connection, max_versions: int = 90, max_approvals: int = 25) -> list[tuple[list[str], list[str]]]:
    """Batches of (approval numbers, version codes) covering every registered version. Asking only
    for registered versions keeps brands with huge approval families (Mercedes) small."""
    by_appr: dict[str, set[str]] = defaultdict(set)
    for appr, ver in con.execute(
            "SELECT DISTINCT json_extract(data, '$.typegoedkeuringsnummer'), json_extract(data, '$.uitvoering') FROM groups"):
        if appr and ver:
            by_appr[appr].add(ver)
    batches: list[tuple[list[str], list[str]]] = []
    apprs: list[str] = []
    vers: set[str] = set()
    for appr in sorted(by_appr):
        if apprs and (len(apprs) >= max_approvals or len(vers | by_appr[appr]) > max_versions):
            batches.append((apprs, sorted(vers)))
            apprs, vers = [], set()
        apprs.append(appr)
        vers |= by_appr[appr]
    if apprs:
        batches.append((apprs, sorted(vers)))
    return batches


def _meta(con: sqlite3.Connection, key: str, default: str = "0") -> str:
    row = con.execute("SELECT value FROM meta WHERE key = ?", (key,)).fetchone()
    return row[0] if row else default


def _set_meta(con: sqlite3.Connection, key: str, value) -> None:
    con.execute("INSERT OR REPLACE INTO meta VALUES (?, ?)", (key, str(value)))
    con.commit()


def fetch_brand(brand: dict, year_from: int, year_to: int, force: bool = False, log=print) -> Path:
    """Fetch everything for one brand into tools/raw/rdw/<brand>.sqlite and return its path.
    Work is committed batch by batch, so an interrupted fetch resumes where it stopped."""
    path = db_path(brand["id"])
    if path.exists() and not force:
        return path
    RAW.mkdir(parents=True, exist_ok=True)
    tmp = path.with_suffix(".partial")
    con = sqlite3.connect(tmp)
    con.executescript("""
        CREATE TABLE IF NOT EXISTS meta(key TEXT PRIMARY KEY, value TEXT);
        CREATE TABLE IF NOT EXISTS groups(data TEXT NOT NULL);
        CREATE TABLE IF NOT EXISTS fuel(plate TEXT NOT NULL, data TEXT NOT NULL);
        CREATE TABLE IF NOT EXISTS tgk(tbl TEXT NOT NULL, appr TEXT, var TEXT, ver TEXT, data TEXT NOT NULL);
    """)
    if _meta(con, "groups_done") == "0":
        con.execute("DELETE FROM groups")
        makes = [a.upper() for a in brand["aliases"]]
        for page in pages(REGISTERED, **_group_query(makes, year_from, year_to)):
            con.executemany("INSERT INTO groups VALUES (?)", [(json.dumps(r, ensure_ascii=False),) for r in page])
        _set_meta(con, "groups_done", 1)

    plates = sorted({r[0] for r in con.execute("SELECT json_extract(data, '$.plate') FROM groups") if r[0]})
    fuel_batches = [plates[i:i + 300] for i in range(0, len(plates), 300)]
    for n in range(int(_meta(con, "fuel_batches_done")), len(fuel_batches)):
        where = f"kenteken in ({', '.join(_quote(p) for p in fuel_batches[n])})"
        for page in pages(FUEL, where=where, order="kenteken, brandstof_volgnummer"):
            con.executemany("INSERT INTO fuel VALUES (?, ?)", [
                (r["kenteken"], json.dumps({k: r[k] for k in FUEL_KEEP if k in r})) for r in page])
        _set_meta(con, "fuel_batches_done", n + 1)
        if (n + 1) % 25 == 0:
            log(f"  {brand['name']}: fuel {n + 1}/{len(fuel_batches)} batches")

    batches = _tgk_batches(con)
    for n in range(int(_meta(con, "tgk_batches_done")), len(batches)):
        apprs, vers = batches[n]
        where = (f"typegoedkeuringsnummer in ({', '.join(_quote(a) for a in apprs)}) "
                 f"AND codeuitvoeringtgk in ({', '.join(_quote(v) for v in vers)})")
        for name, ds in TGK.items():
            if name == "names":
                continue  # informational only, not used by the build
            for page in pages(ds, where=where, order=":id"):
                con.executemany("INSERT INTO tgk VALUES (?, ?, ?, ?, ?)", [
                    (name, r["typegoedkeuringsnummer"], r.get("codevarianttgk") or r.get("codevariantgk"),
                     r.get("codeuitvoeringtgk"), json.dumps({k: r[k] for k in TGK_KEEP[name] if k in r}))
                    for r in page])
        _set_meta(con, "tgk_batches_done", n + 1)
        if (n + 1) % 25 == 0:
            log(f"  {brand['name']}: type approvals {n + 1}/{len(batches)} batches")
    con.executescript("""
        CREATE INDEX IF NOT EXISTS fuel_plate ON fuel(plate);
        CREATE INDEX IF NOT EXISTS tgk_key ON tgk(appr, var, ver);
        INSERT OR REPLACE INTO meta VALUES ('complete', '1');
    """)
    con.commit()
    con.execute("VACUUM")
    con.close()
    tmp.replace(path)
    return path


def _has_meta(con: sqlite3.Connection) -> bool:
    return con.execute("SELECT 1 FROM sqlite_master WHERE name='meta'").fetchone() is not None


class RawBrand:
    """Read access to one brand's fetched data without loading the type-approval register."""

    def __init__(self, brand_id: str):
        self.con = sqlite3.connect(db_path(brand_id))

    def groups(self) -> list[dict]:
        return [json.loads(r[0]) for r in self.con.execute("SELECT data FROM groups")]

    def fuel(self, plate: str | None) -> list[dict]:
        if not plate:
            return []
        return [json.loads(r[0]) for r in self.con.execute("SELECT data FROM fuel WHERE plate = ? ORDER BY rowid", (plate,))]

    def tgk(self, appr: str | None, var: str | None, ver: str | None) -> dict[str, list[dict]]:
        out: dict[str, list[dict]] = defaultdict(list)
        if not appr:
            return out
        for tbl, data in self.con.execute(
                "SELECT tbl, data FROM tgk WHERE appr = ? AND var IS ? AND ver IS ? ORDER BY rowid", (appr, var, ver)):
            out[tbl].append(json.loads(data))
        return out

    def variant_gearbox_codes(self) -> dict[tuple[str, str], set[str]]:
        """Gearbox codes seen per (approval, variant) across all its versions."""
        seen: dict[tuple[str, str], set[str]] = defaultdict(set)
        for appr, var, code in self.con.execute(
                "SELECT appr, var, json_extract(data, '$.codetypeversnellingsbak') FROM tgk WHERE tbl = 'gearbox'"):
            seen[(appr, var)].add(code)
        return seen
