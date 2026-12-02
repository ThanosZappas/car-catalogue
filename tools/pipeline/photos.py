"""Photos, pass 2 (M9): one Wikimedia Commons photo per photo group.

A photo group is a model's variants of one body type that share EU type-approval families (or,
before 1998, overlapping years) — roughly a generation/body style, without claiming generation codes.

Usage:
  python3 tools/pipeline/photos.py groups            # write tools/out/photo_groups.json
  python3 tools/pipeline/photos.py select [brand…]   # pick + download photos into tools/raw/photos/

Selection is automatic and conservative (see DECISIONS.md): the file title must name the brand and
model (or a version designation) and carry a year inside the group's years; open licences only;
interiors, details, crashes, race cars and toys are skipped. Every photo keeps its author, licence
and source page. Groups with no confident match get no photo (the app shows a placeholder).
"""
from __future__ import annotations

import collections
import io
import json
import re
import sys
from pathlib import Path

import net

ROOT = net.ROOT
OUT = ROOT / "tools" / "out"
PHOTOS = ROOT / "tools" / "raw" / "photos"
API = "https://commons.wikimedia.org/w/api.php"
WIDTH = 1024
MAX_SPAN = 6  # years: longer photo groups are split

BODY_WORDS = {
    "WAGON": r"estate|touring|wagon|kombi|tourer|break|sportswagon|sports tourer|\bsw\b|avant",
    "SEDAN": r"sedan|saloon|limousine|4-door|4dr|notchback",
    "HATCHBACK": r"hatchback|3-door|5-door|3dr|5dr|\bhb\b|liftback",
    "CONVERTIBLE": r"cabrio|cabriolet|convertible|roadster|spider|spyder",
    "COUPE": r"coup[eé]",
    "VAN": r"\bvan\b|minibus|tourer|kombi|people carrier",
    "PICKUP": r"pick-?up|double cab|crew cab",
    "MPV": r"\bmpv\b|minivan|people carrier",
    "SUV": r"\bsuv\b|crossover",
}
EXCLUDE = re.compile(
    r"interior|innen|engine|motor|dashboard|cockpit|instrument|\brear\b|heck|\bback\b|detail|badge|logo|emblem|"
    r"wheel|rim|seat|trunk|boot|steering|taillight|tail light|headlight|head light|crash|wreck|accident|damaged|"
    r"rally|racing|race|\bdtm\b|\bwtcc\b|police|polizei|taxi|ambulance|fire|feuerwehr|modified|tuned|tuning|"
    r"concept|prototype|model car|scale model|\btoy\b|lego|diecast|drawing|blueprint|cutaway|chassis|"
    r"limousine stretch|hearse|camper|wohnmobil|key|gear ?stick|shifter|display|screen|"
    r"arri[eè]re|trasera|posteriore|achter|bak|hinten|r[üu]ckansicht|"
    # Chinese joint-venture and China-market versions are different cars.
    r"dongfeng|chang'?an|china|chinese|\bgac\b|\bfaw\b|beijing|guangzhou|tianjin|shishi|hainan|zhengzhou", re.I)
FRONT = re.compile(r"front|frontal|\bfl\b|vorne|3/4|three-quarter", re.I)
OPEN_LICENCE = re.compile(r"^(cc by|cc-by|cc0|public domain|pd)", re.I)


def norm(s: str) -> str:
    return re.sub(r"[\s_\-:]+", " ", s.lower()).strip()


# --- photo groups ---------------------------------------------------------------------------------

def build_groups() -> list[dict]:
    brands = {b["id"]: b for b in json.loads((ROOT / "tools" / "config" / "brands.json").read_text())["brands"]}
    groups: list[dict] = []
    for vpath in sorted(OUT.glob("*.variants.json")):
        bid = vpath.name.split(".")[0]
        by_model_body = collections.defaultdict(list)
        for v in json.loads(vpath.read_text()):
            by_model_body[(v["model"], v["body_type"] or "ANY")].append(v)
        for (model, body), vs in by_model_body.items():
            # Union-find: variants sharing an approval family; national-era variants with overlapping years.
            parent = list(range(len(vs)))

            def find(i: int) -> int:
                while parent[i] != i:
                    parent[i] = parent[parent[i]]
                    i = parent[i]
                return i

            owner: dict[str, int] = {}
            for i, v in enumerate(vs):
                for base in v.get("approval_bases", []):
                    if base in owner:
                        parent[find(i)] = find(owner[base])
                    else:
                        owner[base] = i
            national = [i for i, v in enumerate(vs) if not v.get("approval_bases")]
            for a in national:
                for b in national:
                    if a < b and vs[a]["year_from"] <= vs[b]["year_to"] and vs[b]["year_from"] <= vs[a]["year_to"]:
                        parent[find(a)] = find(b)
            clusters = collections.defaultdict(list)
            for i in range(len(vs)):
                clusters[find(i)].append(vs[i])
            chunks = []
            for members in clusters.values():
                # Type-approval families can outlive a generation: split long groups by start year.
                cur, start = [], None
                for v in sorted(members, key=lambda v: v["year_from"]):
                    if cur and v["year_from"] >= start + MAX_SPAN:
                        chunks.append(cur)
                        cur = []
                    if not cur:
                        start = v["year_from"]
                    cur.append(v)
                chunks.append(cur)
            for members in chunks:
                y1 = min(v["year_from"] for v in members)
                y2 = max(v["year_to"] for v in members)
                gid = f"{bid}/{re.sub(r'[^a-z0-9]+', '-', model.lower()).strip('-')}/{body.lower()}-{y1}"
                groups.append({
                    "id": gid, "brand_id": bid, "brand": brands[bid]["name"], "model": model, "body": body,
                    "year_from": y1, "year_to": y2, "variant_ids": sorted(v["id"] for v in members),
                    "designations": sorted({v["name"] for v in members}),
                    "popularity": sum(v["popularity"] for v in members),
                })
    (OUT / "photo_groups.json").write_text(json.dumps(groups, indent=1, ensure_ascii=False))
    return groups


# --- selection ------------------------------------------------------------------------------------

def search(query: str) -> list[dict]:
    params = {
        "action": "query", "generator": "search", "gsrsearch": f"{query} filetype:bitmap", "gsrnamespace": "6",
        "gsrlimit": "30", "prop": "imageinfo", "iiprop": "url|size|mime|extmetadata", "iiurlwidth": str(WIDTH),
        "format": "json", "formatversion": "2",
    }
    url = API + "?" + "&".join(f"{k}={net.urllib.parse.quote(v)}" for k, v in params.items())
    data = net.get_json(url, min_interval=1.0, robots=False)  # MediaWiki API: meant for programs (UA policy followed)
    return data.get("query", {}).get("pages", [])


SIBLINGS: dict[str, list[str]] = {}


def siblings(g: dict) -> list[str]:
    """Longer model names of the same brand that start with this one ("Yaris Cross" for "Yaris")."""
    key = g["brand_id"] + "/" + g["model"]
    if key not in SIBLINGS:
        cfg = json.loads((ROOT / "tools" / "config" / "models" / f"{g['brand_id']}.json").read_text())
        mine = norm(g["model"])
        SIBLINGS[key] = [norm(m["name"]) for m in cfg["models"] if norm(m["name"]).startswith(mine + " ") or
                         (norm(m["name"]).startswith(mine) and norm(m["name"]) != mine and not norm(m["name"])[len(mine)].isdigit())]
    return SIBLINGS[key]


def score(g: dict, page: dict) -> float | None:
    """None = rejected. Higher is better."""
    title = page["title"][5:]
    t = norm(title)
    ii = (page.get("imageinfo") or [{}])[0]
    if ii.get("mime") not in ("image/jpeg", "image/png", "image/webp") or ii.get("width", 0) < 1000:
        return None
    lic = re.sub("<[^>]+>", "", ii.get("extmetadata", {}).get("LicenseShortName", {}).get("value", ""))
    if not OPEN_LICENCE.match(lic.strip()):
        return None
    if EXCLUDE.search(title):
        return None
    brand_ok = norm(g["brand"]).split()[0] in t or (g["brand_id"] == "mercedes-benz" and ("mercedes" in t or "benz" in t))
    names = {norm(g["model"]), norm(g["model"]).replace(" ", "")} | {norm(d) for d in g["designations"]}
    if g["model"].endswith("-Class"):
        names.add(norm(g["model"]).replace(" class", "-class"))
    model_ok = any(n and (re.search(r"\b" + re.escape(n) + r"\b", t)) for n in names)
    if not (brand_ok and model_ok):
        return None
    if any(re.search(r"\b" + re.escape(sib) + r"\b", t) for sib in siblings(g)):
        return None
    years = [int(y) for y in re.findall(r"\b(19[89]\d|20[0-2]\d)\b", title)]
    if not years or not any(g["year_from"] - 1 <= y <= g["year_to"] + 1 for y in years):
        return None
    s = 1.0
    if FRONT.search(title):
        s += 2
    body = g["body"]
    if body in BODY_WORDS and re.search(BODY_WORDS[body], title, re.I):
        s += 1.5
    for other, words in BODY_WORDS.items():
        if other != body and other != "SUV" and re.search(words, title, re.I):
            s -= 1.5
    mid = (g["year_from"] + g["year_to"]) / 2
    s -= min(abs(y - mid) for y in years) * 0.05
    return s


def select(brand_ids: list[str]) -> None:
    from PIL import Image  # system Pillow

    groups = json.loads((OUT / "photo_groups.json").read_text())
    PHOTOS.mkdir(parents=True, exist_ok=True)
    meta_path = PHOTOS / "photos.json"
    meta = json.loads(meta_path.read_text()) if meta_path.exists() else {}
    done = 0
    for g in sorted(groups, key=lambda g: -g["popularity"]):
        if brand_ids and g["brand_id"] not in brand_ids:
            continue
        if g["id"] in meta:
            continue
        mid = (g["year_from"] + g["year_to"]) // 2
        query_model = g["model"].replace("-Class", " Class")
        best = None
        for q in (f'"{g["brand"]}" "{query_model}" {mid}', f'"{g["brand"]}" "{query_model}" {g["year_from"]}'):
            try:
                pages = search(q)
            except Exception as e:  # keep going; the group just gets no photo this run
                print("  search failed:", g["id"], e)
                pages = []
            cands = [(score(g, p), p) for p in pages]
            cands = [(s, p) for s, p in cands if s is not None]
            if cands:
                best = max(cands, key=lambda c: c[0])[1]
                break
        if best is None:
            meta[g["id"]] = None
        else:
            ii = best["imageinfo"][0]
            em = ii.get("extmetadata", {})
            raw = net.get(ii["thumburl"], min_interval=1.0, robots=False, cache=False)
            img = Image.open(io.BytesIO(raw)).convert("RGB")
            img.thumbnail((WIDTH, WIDTH))
            fname = g["id"].replace("/", "__") + ".webp"
            img.save(PHOTOS / fname, "WEBP", quality=72, method=4)
            meta[g["id"]] = {
                "file": fname, "width": img.width, "height": img.height, "title": best["title"][5:],
                "source_url": ii.get("descriptionurl"),
                "author": re.sub(r"\s+", " ", re.sub("<[^>]+>", "", em.get("Artist", {}).get("value", ""))).strip()[:200],
                "license": re.sub("<[^>]+>", "", em.get("LicenseShortName", {}).get("value", "")),
                "license_url": em.get("LicenseUrl", {}).get("value"),
            }
        done += 1
        if done % 20 == 0:
            meta_path.write_text(json.dumps(meta, indent=1, ensure_ascii=False))
            print(f"  {done} groups processed, {sum(1 for v in meta.values() if v)} photos", flush=True)
    meta_path.write_text(json.dumps(meta, indent=1, ensure_ascii=False))
    print(f"done: {sum(1 for v in meta.values() if v)} photos for {len(meta)} groups")


if __name__ == "__main__":
    if sys.argv[1:2] == ["groups"]:
        gs = build_groups()
        print(f"{len(gs)} photo groups")
    elif sys.argv[1:2] == ["select"]:
        select(sys.argv[2:])
    else:
        print(__doc__)
