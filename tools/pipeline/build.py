"""Build catalogue records year by year from the raw source data, then merge them into variants.

Usage:  python3 tools/pipeline/build.py [brand_id ...]      (default: all brands, configured order)

Reads   tools/raw/rdw/<brand>.json, tools/config/{brands,vocab}.json, tools/config/models/<brand>.json
Writes  tools/out/<brand>.variants.json     merged variants for build_db.py
        tools/out/<brand>.records.jsonl     every accepted (version, year) record, for auditing
        tools/out/<brand>.missing.json      records rejected for missing required fields
        tools/out/<brand>.scope.json        versions left out as out of scope (imports, conversions)
        tools/out/<brand>.unmatched.json    names that matched no model (to curate the model config)
        tools/out/<brand>.coverage.txt      coverage report
        tools/PROGRESS.md                   appended progress log, one line per year

Rules (see DECISIONS.md): never invent values. A field is filled only from a source, or from a
documented inference recorded in the record's provenance (e.g. "inferred-sibling").
"""
from __future__ import annotations

import collections
import datetime as dt
import hashlib
import json
import math
import re
import statistics
import sys
from pathlib import Path

import rdw

ROOT = Path(__file__).resolve().parents[2]
CFG = ROOT / "tools" / "config"
RAW = ROOT / "tools" / "raw" / "rdw"
OUT = ROOT / "tools" / "out"
PROGRESS = ROOT / "tools" / "PROGRESS.md"
YEARS = range(1990, 2027)
EU_WVTA_YEAR = 1998          # EU whole-vehicle type approval mandatory for new M1 registrations
NATIONAL_ERA_MIN_CARS = 20   # pre-1998 models need this many registrations to count as EU-market
VOCAB = json.loads((CFG / "vocab.json").read_text())

# --- vocabularies ---------------------------------------------------------------------------------

INRICHTING_BODY = {
    "hatchback": "HATCHBACK", "sedan": "SEDAN", "stationwagen": "WAGON", "MPV": "MPV", "coupe": "COUPE",
    "cabriolet": "CONVERTIBLE", "open wagen": "CONVERTIBLE", "terreinvoertuig": "SUV",
    "pick-up truck": "PICKUP", "gesloten opbouw": "VAN",
}
# Conversions and special bodies: not a factory variant.
INRICHTING_OUT = {
    "kampeerwagen", "voor rolstoelen toegankelijk voertuig", "ambulance", "lijkwagen", "speciale groep",
    "afneembare bovenbouw", "takelwagen", "veewagen", "kipper", "opleggertrekker", "open laadvloer",
    "neerklapbare zijschotten", "voor vervoer voertuigen", "gecond. met temperatuurreg.", "resteelwagen",
    "niet nader aangeduid",
}
TGK_BODY = {"AA": "SEDAN", "AB": "HATCHBACK", "AC": "WAGON", "AD": "COUPE", "AE": "CONVERTIBLE", "AF": "MPV", "BE": "PICKUP"}
# EU certificate-of-conformity gearbox codes seen in RDW: M manual, A automatic, C continuously variable.
GEARBOX = {"M": ("MANUAL", "manual"), "A": ("AUTOMATIC", "automatic"), "C": ("AUTOMATIC", "CVT")}
AUTO_MARKER = re.compile(
    r"\b(AUT|ATM|AUTOM|AUTOMAAT|AUTOMATIC|AUTOMATIK|AUTOMATISCH|A/T|CVT|E-CVT|MULTIMODE|MULTIDRIVE|"
    r"TIPTRONIC|SENSODRIVE|SPEEDSHIFT|\dG-TRONIC|G-TRONIC|STEPTRONIC|DCT|DSG|AMT|ECVT|SELESPEED)\b"
)
MANUAL_MARKER = re.compile(r"\b(HANDGESCH\w*|HANDGESCHAKELD|MAN\.?)\b")
AWD_MARKER = re.compile(r"\b(4WD|4X4|AWD|4-WD|4 WD|GT-FOUR|GT-4|4MATIC|4-MATIC|4 MATIC|ALL4|SH-AWD|E-FOUR|AWD-I|4MOTION|SYMMETRICAL)\b")

RANGES = {"cc": (500, 8500), "kw": (15, 750), "co2": (0, 600), "cons": (0.5, 30.0), "weight": (450, 4500), "doors": (2, 6)}

# --- helpers --------------------------------------------------------------------------------------


def num(v, kind: str, cast=float):
    """Parse a number and validate it against RANGES; out-of-range values become None."""
    if v in (None, ""):
        return None
    try:
        x = cast(float(str(v).replace(",", ".")))
    except ValueError:
        return None
    lo, hi = RANGES[kind]
    return x if lo <= x <= hi else None


def slug(s: str) -> str:
    return re.sub(r"[^a-z0-9.+]+", "-", s.lower()).strip("-")


def norm_name(s: str) -> str:
    return re.sub(r"\s+", " ", (s or "").upper()).strip()


def format_designation(fmt: str, m: re.Match, mapping: dict | None = None) -> str:
    """Tiny formatter: {1} inserts group 1, {2:lower} in lower case, {3:map} through the config's
    "map" table (e.g. "D" -> "d", "BLUETEC" -> "BlueTEC"); empty groups vanish."""
    def sub(x: re.Match) -> str:
        v = m.group(int(x.group(1))) or ""
        if x.group(2) == "lower":
            return v.lower()
        if x.group(2) == "map":
            return (mapping or {}).get(v.strip(), v.strip().title() if len(v.strip()) > 3 else v.strip())
        return v
    return re.sub(r"\s+", " ", re.sub(r"\{(\d)(?::(\w+))?\}", sub, fmt)).strip()


class Models:
    """Maps a source's commercial name to a canonical model using tools/config/models/<brand>.json."""

    def __init__(self, brand_id: str):
        cfg = json.loads((CFG / "models" / f"{brand_id}.json").read_text())
        self.strip = [s.upper() for s in cfg.get("strip", [])]
        self.ignore = [s.upper() for s in cfg.get("ignore", [])]
        self.models = {m["name"]: m for m in cfg["models"]}
        self.expected = cfg.get("expected", [])
        pats = [(p.upper(), m["name"]) for m in cfg["models"] for p in m["match"] if not p.startswith("re:")]
        self.patterns = sorted(pats, key=lambda x: -len(x[0]))
        # "re:" patterns are regular expressions matched at the start of the name, tried first.
        self.regexes = [(re.compile(p[3:]), m["name"]) for m in cfg["models"] for p in m["match"] if p.startswith("re:")]
        self.designation = cfg.get("designation")  # {"regex": ..., "format": "{1} {2:lower}"}

    def match(self, raw: str) -> tuple[str | None, str]:
        n = norm_name(raw)
        for s in self.strip:
            if n.startswith(s):
                n = n[len(s):]
        if any(n.startswith(i) for i in self.ignore):
            return None, n
        for rx, m in self.regexes:
            if rx.match(n):
                return m, n
        for p, m in self.patterns:
            if n == p or (n.startswith(p) and not n[len(p)].isalnum()):
                return m, n
        return None, n

    def designate(self, n: str) -> str | None:
        if not self.designation:
            return None
        m = re.match(self.designation["regex"], n)
        return format_designation(self.designation["format"], m, self.designation.get("map")) if m else None


# --- per-record resolution ------------------------------------------------------------------------


def resolve_fuel(rows: list[dict], tgk_codes: set[str]):
    """(fuel, fuel_detail, combustion row) from the sample plate's fuel rows."""
    if not rows:
        if tgk_codes == {"B"}:
            return "PETROL", None, None
        if tgk_codes == {"D"}:
            return "DIESEL", None, None
        if tgk_codes == {"E"}:
            return "ELECTRIC", None, None
        return None, None, None
    kinds = [r.get("brandstof_omschrijving") for r in rows]
    hyb = {r.get("klasse_hybride_elektrisch_voertuig") for r in rows} - {None}
    comb = next((r for r in rows if r.get("brandstof_omschrijving") in ("Benzine", "Diesel")), None)
    base = (comb or {}).get("brandstof_omschrijving")
    if "Waterstof" in kinds:
        return "HYDROGEN", "Hydrogen fuel cell", next(r for r in rows if r.get("brandstof_omschrijving") == "Waterstof")
    if "OVC-HEV" in hyb and base:
        return "PLUG_IN_HYBRID", f"{'Petrol' if base == 'Benzine' else 'Diesel'} plug-in hybrid", comb
    if "NOVC-HEV" in hyb and base:
        return "HYBRID", f"{'Petrol' if base == 'Benzine' else 'Diesel'} hybrid", comb
    if kinds == ["Elektriciteit"]:
        return "ELECTRIC", None, rows[0]
    if base == "Diesel":
        return "DIESEL", None, comb
    if base == "Benzine":
        # LPG/CNG next to petrol is usually an aftermarket conversion in the Netherlands; only a
        # type approval that itself lists a gas fuel counts as a factory bi-fuel car.
        if "LPG" in kinds and tgk_codes - {"B", "D", "E", "W"}:
            return "LPG", "Petrol/LPG bi-fuel", comb
        if "CNG" in kinds and tgk_codes - {"B", "D", "E", "W"}:
            return "CNG", "Petrol/CNG bi-fuel", comb
        return "PETROL", None, comb
    if kinds == ["CNG"]:
        return "CNG", None, rows[0]
    if kinds == ["LPG"]:
        return "LPG", None, rows[0]
    return None, None, None


def variant_gearbox(seen: dict) -> dict:
    """Gearbox code shared by every version of a type-approval variant: (approval, variant) -> code."""
    return {k: next(iter(v)) for k, v in seen.items() if len(v) == 1 and next(iter(v)) in GEARBOX}


def resolve(g: dict, fuel_rows: list[dict], t: dict, model_cfg: dict, var_gearbox: dict | None = None) -> dict:
    """Turn one registered-vehicle group into a record. Missing values stay None."""
    prov: dict[str, str] = {}
    name = norm_name(g.get("handelsbenaming", ""))
    tgk_codes = {r.get("codeenergiebron") for r in t.get("energy", [])} - {None}
    fuel, fuel_detail, comb = resolve_fuel(fuel_rows, tgk_codes)

    cc = num(g.get("cilinderinhoud"), "cc", int)
    if cc is None and t.get("engine"):
        cc = num(t["engine"][0].get("cilinderinhoud"), "cc", int)
    if fuel == "ELECTRIC" or (fuel == "HYDROGEN" and cc is None):
        cc = 0

    # Gearbox: type approval first, then explicit words in the registered name.
    trans = gearbox = None
    codes = {r.get("codetypeversnellingsbak") for r in t.get("gearbox", [])} - {None}
    classes = {GEARBOX[c][0] for c in codes if c in GEARBOX}
    if len(classes) == 1 and codes <= set(GEARBOX):
        trans = classes.pop()
        r0 = t["gearbox"][0]
        lo, hi = r0.get("aantalversnellingenondergrens"), r0.get("aantalversnellingenbovengrens")
        kind = GEARBOX[r0["codetypeversnellingsbak"]][1]
        gearbox = f"{lo}-speed {kind}" if lo and lo == hi and kind != "CVT" else kind
        prov["transmission"] = "type-approval"
    elif var_gearbox and (g.get("typegoedkeuringsnummer"), g.get("variant")) in var_gearbox:
        code = var_gearbox[(g.get("typegoedkeuringsnummer"), g.get("variant"))]
        trans, gearbox = GEARBOX[code]
        prov["transmission"] = "type-approval-variant"
    elif not codes:
        if AUTO_MARKER.search(name):
            trans, prov["transmission"] = "AUTOMATIC", "name"
        elif MANUAL_MARKER.search(name):
            trans, prov["transmission"] = "MANUAL", "name"
    if fuel in ("ELECTRIC", "HYDROGEN") and trans is None:
        trans, gearbox, prov["transmission"] = "AUTOMATIC", "single-speed", "definition"

    kw = None
    if comb:
        kw = num(comb.get("netto_max_vermogen_elektrisch") if fuel == "ELECTRIC" else comb.get("nettomaximumvermogen"), "kw")
    if kw is None and fuel == "ELECTRIC":
        kw = num(next((r.get("netto_max_vermogen_elektrisch") for r in fuel_rows if r.get("netto_max_vermogen_elektrisch")), None), "kw")

    drive = None
    four = model_cfg.get("four_by_four") or int(g["year"]) <= model_cfg.get("four_by_four_until", 0)
    driven = {r.get("volgnummeras") for r in t.get("axles", []) if r.get("aangedrevenasindicator") == "J"}
    if driven == {"1"}:
        drive = "FWD"
    elif driven == {"2"}:
        drive = "RWD"
    elif {"1", "2"} <= driven:
        drive = "FOUR_BY_FOUR" if four else "AWD"
    elif AWD_MARKER.search(name):
        drive = "FOUR_BY_FOUR" if four else "AWD"
        prov["drivetrain"] = "name"

    body = model_cfg.get("body")
    if body is None:
        codes_b = {r.get("codecarrosserietype") for r in t.get("body", [])} - {None}
        mapped = {TGK_BODY[c] for c in codes_b if c in TGK_BODY}
        registered = INRICHTING_BODY.get(g.get("inrichting"))
        if mapped == {"MPV"} and registered in ("HATCHBACK", "SEDAN", "WAGON", "SUV"):
            # EU code AF ("multi-purpose") is also used for tall hatchbacks; the register says which.
            body = registered
        else:
            body = mapped.pop() if len(mapped) == 1 else registered

    co2_nedc = co2_wltp = cons_nedc = cons_wltp = None
    if comb:
        if fuel == "PLUG_IN_HYBRID":
            co2_nedc = num(comb.get("co2_uitstoot_gewogen"), "co2", int)
            co2_wltp = num(comb.get("emis_co2_gewogen_gecombineerd_wltp"), "co2", int)
            cons_nedc = num(comb.get("brandstofverbruik_gewogen_gecombineerd"), "cons")
            cons_wltp = num(comb.get("brandstof_verbruik_gewogen_gecombineerd_wltp"), "cons")
        elif fuel != "ELECTRIC":
            co2_nedc = num(comb.get("co2_uitstoot_gecombineerd"), "co2", int)
            co2_wltp = num(comb.get("emissie_co2_gecombineerd_wltp"), "co2", int)
            cons_nedc = num(comb.get("brandstofverbruik_gecombineerd"), "cons")
            cons_wltp = num(comb.get("brandstof_verbruik_gecombineerd_wltp"), "cons")
    if fuel == "ELECTRIC":
        co2_nedc = co2_wltp = 0
        prov["co2"] = "definition"

    engine_code = (t.get("engine") or [{}])[0].get("motorcode")
    mass = g.get("mass_empty")
    # Curated facts from the model config fill only empty fields, and carry their source URL.
    for fact in model_cfg.get("facts", []):
        cond = fact.get("when", {})
        if all({"fuel": fuel, "body": body}.get(k) == v for k, v in cond.items()):
            for field, value in fact["set"].items():
                if field == "transmission" and trans is None:
                    trans, prov["transmission"] = value, "curated:" + fact["source"]
                elif field == "gearbox" and gearbox is None:
                    gearbox = value
                elif field == "drivetrain" and drive is None:
                    drive, prov["drivetrain"] = value, "curated:" + fact["source"]
    return {
        "year": int(g["year"]), "cc": cc, "fuel": fuel, "fuel_detail": fuel_detail,
        "transmission": trans, "gearbox": gearbox, "kw": kw, "drivetrain": drive, "body": body,
        "doors": num(g.get("aantal_deuren"), "doors", int), "engine_code": engine_code,
        "co2_nedc": co2_nedc, "co2_wltp": co2_wltp, "cons_nedc": cons_nedc, "cons_wltp": cons_wltp,
        "weight": num(round(float(mass)) if mass else None, "weight", int),
        "count": int(g["n"]), "name": name, "approval": g.get("typegoedkeuringsnummer"), "prov": prov,
    }


# --- variants -------------------------------------------------------------------------------------

# "family" = EU type-approval number without its revision: a new generation gets a new one.
KEY = ("model", "cc", "fuel", "transmission", "kw", "drivetrain", "body", "family")
TAILGATE = {"HATCHBACK", "WAGON", "SUV", "MPV"}  # RDW counts side doors only
KW_TOLERANCE = 2          # versions within 2 kW are the same engine tune (revision rounding)
NATIONAL_MIN_CARS = 3     # pre-1998 versions with fewer cars are treated as imports or data errors
FUEL_TAG = {"PETROL": "", "DIESEL": " Diesel", "HYBRID": " Hybrid", "PLUG_IN_HYBRID": " Plug-in Hybrid",
            "ELECTRIC": " Electric", "LPG": " LPG", "CNG": " CNG", "HYDROGEN": " Fuel Cell"}


def liters(cc: int) -> str:
    return f"{cc / 1000:.1f}"


def display_name(model: str, cc: int, fuel: str) -> str:
    if fuel in ("ELECTRIC", "HYDROGEN") or cc == 0:
        return f"{model}{FUEL_TAG[fuel]}"
    return f"{model} {liters(cc)}{FUEL_TAG[fuel]}"


def trim_years(by_year: dict[int, int]) -> list[list[int]]:
    """Contiguous year spans, dropping thin edge years (late first registrations of old stock)."""
    peak = max(by_year.values())
    t = max(1, math.ceil(0.03 * peak))
    if peak >= 20:
        t = max(t, 2)
    years = sorted(y for y, n in by_year.items() if n >= t) or sorted(by_year)
    spans: list[list[int]] = [[years[0]]]
    for y in years[1:]:
        if y == spans[-1][-1] + 1:
            spans[-1].append(y)
        else:
            spans.append([y])
    big = [s for s in spans if sum(by_year[y] for y in s) >= t]
    return big or spans


def merge_variants(brand: dict, records: list[dict], dropped: list[dict]) -> list[dict]:
    for r in records:
        r["kw"] = int(round(r["kw"])) if r["kw"] else None
        r["family"] = r["approval"].rsplit("*", 1)[0] if (r["approval"] or "").startswith("e") else None
    groups: dict[tuple, list[dict]] = collections.defaultdict(list)
    for r in records:
        groups[tuple(r[k] for k in KEY)].append(r)
    pop = lambda k: sum(r["count"] for r in groups[k])

    # 1. Same version, power within KW_TOLERANCE: merge into the more common one.
    for k in sorted(groups, key=pop):
        if k not in groups or k[4] is None:
            continue
        near = [o for o in groups if o != k and o[4] is not None and abs(o[4] - k[4]) <= KW_TOLERANCE
                and o[:4] == k[:4] and o[5:] == k[5:] and pop(o) >= pop(k)]  # same family (k[7]) only
        if near:
            groups[max(near, key=pop)].extend(groups.pop(k))
    # 2. Records with unknown power/drive/body join the most common sibling that matches the rest.
    for k in sorted([k for k in groups if any(v is None for v in k[4:7])], key=pop):
        sib = [o for o in groups if o != k and o[7] == k[7] and all(a == b or a is None for a, b in zip(k[:7], o[:7]))]
        if sib:
            groups[max(sib, key=pop)].extend(groups.pop(k))
    variants = []
    for k, recs in groups.items():
        national = not any((r["approval"] or "").startswith("e") for r in recs)
        if national and pop(k) < NATIONAL_MIN_CARS:
            dropped.extend({"year": r["year"], "name": r["name"], "model": r["model"], "count": r["count"],
                            "reason": f"pre-1998 version with fewer than {NATIONAL_MIN_CARS} cars (likely import or data error)"}
                           for r in recs)
            continue
        by_year = collections.Counter()
        for r in recs:
            by_year[r["year"]] += r["count"]
        for span in trim_years(by_year):
            rs = [r for r in recs if r["year"] in span]
            variants.append(make_variant(brand, k, span, rs))
    return variants


def _rng(values):
    v = [x for x in values if x is not None]
    return (min(v), max(v)) if v else (None, None)


def make_variant(brand: dict, k: tuple, span: list[int], rs: list[dict]) -> dict:
    model, cc, fuel, trans, kw, drive, body, family = k
    gearboxes = collections.Counter(r["gearbox"] for r in rs if r["gearbox"])
    gearbox = gearboxes.most_common(1)[0][0] if gearboxes else None
    door_counts = collections.Counter(r["doors"] for r in rs if r["doors"])
    doors = door_counts.most_common(1)[0][0] if door_counts else None
    if doors and body in TAILGATE:
        doors += 1
    n_nedc = _rng(r["co2_nedc"] for r in rs)
    n_wltp = _rng(r["co2_wltp"] for r in rs)
    weights = [r["weight"] for r in rs if r["weight"]]
    codes = collections.Counter(r["engine_code"] for r in rs if r["engine_code"])
    prov = {}
    for r in rs:
        for f, how in r["prov"].items():
            if how != "type-approval":
                prov[f] = how
    hp = round(kw * 1.35962) if kw else None
    desig = collections.Counter(r.get("designation") for r in rs if r.get("designation"))
    name = desig.most_common(1)[0][0] if desig else display_name(model, cc, fuel)
    vid = "/".join([brand["id"], slug(model), "-".join(str(x) for x in [
        f"{cc}cc" if cc else "ev", slug(fuel), slug(trans), f"{kw}kw" if kw else "xkw",
        slug(drive or "x"), slug(body or "x"), span[0]] + ([hashlib.sha1(family.encode()).hexdigest()[:6]] if family else []))])
    return {
        "id": vid, "brand_id": brand["id"], "model": model, "name": name,
        "year_from": span[0], "year_to": span[-1], "engine_cc": cc, "fuel": fuel,
        "fuel_detail": next((r["fuel_detail"] for r in rs if r["fuel_detail"]), None),
        "transmission": trans, "gearbox": gearbox, "power_kw": kw, "power_hp": hp,
        "drivetrain": drive, "body_type": body, "doors": doors,
        "engine_code": codes.most_common(1)[0][0] if codes else None,
        "co2_nedc": n_nedc[0], "co2_nedc_max": n_nedc[1], "co2_wltp": n_wltp[0], "co2_wltp_max": n_wltp[1],
        "consumption_nedc": _rng(r["cons_nedc"] for r in rs)[0],
        "consumption_wltp": _rng(r["cons_wltp"] for r in rs)[0],
        "weight_kg": int(statistics.median(weights)) if weights else None,
        "popularity": sum(r["count"] for r in rs),
        "designations": sorted(desig),
        # EU type-approval families (approval number without its revision suffix), used to group
        # variants into photo groups.
        "approval_bases": sorted({r["approval"].rsplit("*", 1)[0] for r in rs if (r["approval"] or "").startswith("e")}),
        "source_names": sorted({r["name"] for r in rs})[:12],
        "years": {str(y): sum(r["count"] for r in rs if r["year"] == y) for y in span},
        "provenance": prov,
    }


# --- main -----------------------------------------------------------------------------------------


def build_brand(brand: dict) -> dict:
    raw = rdw.RawBrand(brand["id"])
    groups = raw.groups()
    models = Models(brand["id"])
    var_gb = variant_gearbox(raw.variant_gearbox_codes())
    by_year = collections.defaultdict(list)
    for g in groups:
        by_year[int(g["year"])].append(g)

    # Pre-1998 national-era evidence: total registrations per matched model.
    national = collections.Counter()
    for g in groups:
        if int(g["year"]) < EU_WVTA_YEAR and g["voertuigsoort"] == "Personenauto":
            m, _ = models.match(g.get("handelsbenaming", ""))
            if m:
                national[m] += int(g["n"])

    accepted, missing, scope, unmatched = [], [], [], collections.Counter()
    log_lines = []
    for year in YEARS:
        ok = miss = out = 0
        for g in by_year.get(year, []):
            m, n = models.match(g.get("handelsbenaming", ""))
            count = int(g["n"])
            appr = g.get("typegoedkeuringsnummer") or ""
            eu = appr.startswith("e")
            if g.get("inrichting") in INRICHTING_OUT:
                scope.append({"year": year, "name": n, "reason": f"special body: {g.get('inrichting')}", "count": count})
                out += 1
                continue
            if m is None:
                if eu:
                    unmatched[n] += count
                scope.append({"year": year, "name": n, "reason": "no European-market model match", "count": count})
                out += 1
                continue
            mcfg = models.models[m]
            if g["voertuigsoort"] == "Bedrijfsauto" and not (mcfg.get("body") == "PICKUP" and g.get("inrichting") == "pick-up truck"
                                                          and int(g.get("aantal_deuren") or 0) >= 4):
                out += 1
                continue  # commercial vehicles other than double-cab pickups are out of scope
            if not eu and (year >= EU_WVTA_YEAR or national[m] < NATIONAL_ERA_MIN_CARS):
                scope.append({"year": year, "name": n, "reason": "individual import (no EU type approval)", "count": count, "model": m})
                out += 1
                continue
            t = raw.tgk(appr, g.get("variant"), g.get("uitvoering"))
            rec = resolve(g, raw.fuel(g.get("plate")), t, mcfg, var_gb)
            rec["model"] = m
            rec["designation"] = models.designate(n)
            accepted.append(rec)
        # Sibling rule (national era): a plain name next to an explicit automatic of the same model,
        # cc and year is the manual version.
        autos = {(r["model"], r["cc"]) for r in accepted if r["year"] == year and r["prov"].get("transmission") == "name"
                 and r["transmission"] == "AUTOMATIC"}
        for r in accepted:
            if r["year"] == year and r["transmission"] is None and (r["model"], r["cc"]) in autos:
                r["transmission"], r["prov"]["transmission"] = "MANUAL", "inferred-sibling"
        for r in [r for r in accepted if r["year"] == year]:
            miss_f = [f for f in ("cc", "fuel", "transmission") if r[f] is None]
            if miss_f:
                missing.append({**r, "missing": miss_f})
                accepted.remove(r)
                miss += 1
            else:
                ok += 1
        log_lines.append(f"| {brand['name']} | {year} | {ok} | {miss} | {out} |")

    variants = merge_variants(brand, accepted, scope)
    OUT.mkdir(parents=True, exist_ok=True)
    (OUT / f"{brand['id']}.variants.json").write_text(json.dumps(variants, ensure_ascii=False, indent=1))
    with (OUT / f"{brand['id']}.records.jsonl").open("w") as f:
        for r in accepted:
            f.write(json.dumps(r, ensure_ascii=False) + "\n")
    (OUT / f"{brand['id']}.missing.json").write_text(json.dumps(missing, ensure_ascii=False, indent=0))
    (OUT / f"{brand['id']}.scope.json").write_text(json.dumps(scope, ensure_ascii=False))
    (OUT / f"{brand['id']}.unmatched.json").write_text(json.dumps(unmatched.most_common(), ensure_ascii=False, indent=0))
    found = {v["model"] for v in variants}
    absent = [m for m in models.expected if m not in found]
    report = coverage(brand, variants, accepted, missing, scope, absent)
    (OUT / f"{brand['id']}.coverage.txt").write_text(report)
    with PROGRESS.open("a") as f:
        f.write(f"\n### {brand['name']} — built {dt.datetime.now():%Y-%m-%d %H:%M}\n\n"
                "| Brand | Year | records kept | records missing required fields | versions out of scope |\n"
                "|---|---|---|---|---|\n" + "\n".join(log_lines) + "\n")
    return {"variants": variants, "missing": missing, "absent": absent, "report": report}


def pct(n: int, d: int) -> str:
    return f"{100 * n / d:.0f}%" if d else "-"


def coverage(brand, variants, records, missing, scope, absent) -> str:
    n = len(records)
    f = lambda key: sum(1 for r in records if r.get(key) is not None)
    lines = [
        f"Coverage — {brand['name']}",
        f"  records (variant-years) kept : {n}",
        f"  variants after merging       : {len(variants)} in {len({v['model'] for v in variants})} models",
        f"  missing required fields      : {len(missing)} records ({sum(r['count'] for r in missing)} cars)",
        f"  out of scope (imports etc.)  : {len(scope)} versions",
        f"  expected models with no data : {', '.join(absent) or 'none'}",
        "  optional fields (share of kept records):",
        f"    horsepower {pct(f('kw'), n)} | drivetrain {pct(f('drivetrain'), n)} | body {pct(f('body'), n)} | "
        f"CO2 NEDC {pct(f('co2_nedc'), n)} | CO2 WLTP {pct(f('co2_wltp'), n)} | consumption "
        f"{pct(sum(1 for r in records if r['cons_nedc'] or r['cons_wltp']), n)} | weight {pct(f('weight'), n)} | "
        f"engine code {pct(f('engine_code'), n)} | generation 0% | photo 0%",
        "  transmission inferred from a sibling (pre-1998): "
        f"{sum(1 for r in records if r['prov'].get('transmission') == 'inferred-sibling')} records",
    ]
    return "\n".join(lines) + "\n"


def main(ids: list[str]) -> None:
    brands = sorted(json.loads((CFG / "brands.json").read_text())["brands"], key=lambda b: b["order"])
    for b in brands:
        if ids and b["id"] not in ids:
            continue
        if not (CFG / "models" / f"{b['id']}.json").exists() or not rdw.db_path(b["id"]).exists():
            print(f"{b['name']}: skipped (no model config or raw data yet)")
            continue
        res = build_brand(b)
        print(res["report"])


if __name__ == "__main__":
    main(sys.argv[1:])
