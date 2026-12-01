# Data pipeline

Builds the catalogue database that ships inside the app
(`app/src/main/assets/database/catalogue.db`) plus `missing_cars.csv`, from public sources.
Python 3.11, no virtualenv needed.

```bash
pip3 install --target tools/.venv/lib -r tools/requirements.txt   # only for optional spreadsheet sources
python3 tools/pipeline/fetch_all.py            # download raw data for every brand (cached)
python3 tools/pipeline/build.py                # year-by-year records -> variants, coverage reports
python3 tools/pipeline/build_db.py             # write catalogue.db, catalogue.json, missing_cars.csv
python3 -m unittest discover -s tools/pipeline # pipeline unit tests
```

`build_db.py` creates the database from Room's exported schema (`app/schemas/`), so after changing
an entity run `./gradlew :app:kspDebugKotlin` first.

## Layout

| Path | What |
|---|---|
| `config/brands.json` | Brands, processing order, spellings used by sources. **Add a brand here.** |
| `config/models/<brand>.json` | Source names → models, body/4x4 overrides, curated facts (with source URLs), expected models. |
| `config/vocab.json` | Allowed values for fuel, transmission, drivetrain, body (shared with the app). |
| `pipeline/net.py` | Polite HTTP: descriptive User-Agent, robots.txt, per-host rate limit, on-disk cache. |
| `pipeline/rdw.py` | RDW Open Data adapter (Dutch register + EU type approvals, CC0). |
| `pipeline/build.py` | Year-by-year build, scope rules, merging into variants, coverage report, progress log. |
| `pipeline/build_db.py` | Writes the SQLite asset, its data version, and `missing_cars.csv`. |
| `pipeline/names_report.py` | Lists a brand's source names with counts, to help write a model config. |
| `PROGRESS.md` | Progress log, one line per brand and year (appended on every build). |
| `raw/`, `cache/`, `out/` | Downloads, HTTP cache and intermediate output (not in git). |

## Refreshing the data

Delete `tools/cache/` (or only the files you want refreshed), then run the three commands above and
rebuild the app. The app notices the new data version and replaces its copy on the next start; users'
lists are kept (they live in a separate database).

## Adding a brand

1. Add an entry to `config/brands.json` (id, name, country, order, the spellings sources use).
2. `python3 tools/pipeline/fetch_all.py <id>` then `python3 tools/pipeline/names_report.py <id>`.
3. Write `config/models/<id>.json`: one entry per European model with the name prefixes the report
   shows; add `expected` models so absences are reported.
4. Run `build.py <id>`, check `out/<id>.coverage.txt` and `out/<id>.unmatched.json`, then `build_db.py`.

No app code changes are needed.

## Rules

Never invent values. A field is filled from a source, or from a documented inference whose method
is stored in the record's `provenance` (see `DECISIONS.md` §26–39). Records without the required
fields (brand, model, year, cc, fuel, transmission) go to `missing_cars.csv` with the fields that
are missing and the sources tried.
