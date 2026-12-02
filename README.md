# Car Catalogue

Offline-first Android catalogue of car variants sold in Europe, model years 1990–2026, with specs,
the Greek annual road tax (τέλος κυκλοφορίας, estimate), favourites and lists, a two-car compare,
and a link to used listings on car.gr. No ads, no login, no analytics. Open source, non-commercial.

Brands: Toyota, Lexus, Honda, Nissan, Mazda, Mitsubishi, Subaru, Suzuki, Daihatsu, Mercedes-Benz —
about 5,600 variants in 249 models. Adding a brand is configuration only (see below).

- Choices and their reasons: [`DECISIONS.md`](DECISIONS.md)
- What is not covered yet: [`KNOWN_GAPS.md`](KNOWN_GAPS.md)
- Cars the sources could not complete: [`missing_cars.csv`](missing_cars.csv)

## Build the app

Requirements: JDK 17, Android SDK (compileSdk 36), Python 3.11 for the data pipeline.

```bash
./gradlew assembleDebug                      # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest                  # JVM unit tests (tax engine, search SQL, compare, links)
```

The machine this was built on has 11 GB RAM; `gradle.properties` caps Gradle at a 2 GB heap, and
`tools/guard.sh <command>` runs heavy jobs on 3 of 4 cores and stops them before RAM or disk run out.

### Signed release APK

The release key is **not** in git. `keystore.properties` (gitignored) points to it:

```properties
storeFile=release/car-catalogue.jks
storePassword=…
keyAlias=car-catalogue
keyPassword=…
```

```bash
./gradlew assembleRelease                    # app/build/outputs/apk/release/app-release.apk
```

Back up the keystore and its passwords: Android only accepts updates signed with the same key.

## Data pipeline (tools/)

The catalogue ships inside the APK as `app/src/main/assets/database/catalogue.db`, built from:

| Source | What it gives | Licence |
|---|---|---|
| RDW Open Data (Dutch vehicle register + EU type-approval register) | brand, model, exact cc, fuel, gearbox, power, drive, body, CO₂ (NEDC/WLTP), consumption, mass, engine code, first-registration years | CC0 |
| English Wikipedia | a few curated facts, each with its URL | CC BY-SA |
| Wikimedia Commons | brand logos (public domain), car photos (per-photo licence) | various |
| AADE | Greek road-tax tariffs (`app/src/main/assets/tax/gr_road_tax.json`) | public information |

```bash
python3 tools/pipeline/fetch_all.py          # download raw data per brand into tools/raw/rdw/*.sqlite
python3 tools/pipeline/build.py              # year-by-year records -> variants; coverage reports in tools/out/
python3 tools/pipeline/build_db.py           # catalogue.db, catalogue.json (data version), missing_cars.csv
python3 -m unittest discover -s tools/pipeline
```

Run them through `tools/guard.sh` on small machines. Details: [`tools/README.md`](tools/README.md).

### Refreshing the data

1. Delete the brand files in `tools/raw/rdw/` you want refreshed (or all of them).
2. Run the three pipeline commands above, then build the app.

The new database gets a new data version; on first start after the update the app replaces its copy.
Favourites and lists live in a separate database and are never touched.

### Adding a brand

1. Add an entry to `tools/config/brands.json`: id, name, country, processing order, the spellings the
   sources use, and `car_gr` if car.gr spells it differently.
2. `python3 tools/pipeline/fetch_all.py <id>` then `python3 tools/pipeline/names_report.py <id>`.
3. Write `tools/config/models/<id>.json`: one entry per European model with the name prefixes the
   report shows, optional body/4x4 overrides, and the `expected` models.
4. Optional: a logo SVG in `app/src/main/assets/logos/<id>.svg` with its credit in `brands.json`.
5. `build.py <id>`, check `tools/out/<id>.coverage.txt` and `<id>.unmatched.json`, then `build_db.py`.

No app code changes are needed.

## Photos (pass 2)

```bash
python3 tools/pipeline/photos.py groups      # one photo group per model, body and type-approval family
python3 tools/pipeline/photos.py select      # pick a Wikimedia Commons photo per group (resumable)
python3 tools/pipeline/publish_photos.py /tmp/photos-branch   # push them to the 'photos' branch
```

Photos are hosted for free on the repository's `photos` branch and served by the jsDelivr CDN.
`publish_photos.py` prints the base URL (pinned to the pushed commit); put it in `gradle.properties`
as `carCatalogue.photoBaseUrl` and rebuild. With an empty value the app shows placeholders.
Photos are downloaded on demand into a 150 MB cache; Settings → Photos turns downloads off or clears
the cache. Every photo's author, licence and Commons page is shown on the car page and listed in
`CREDITS.md` on the `photos` branch. (`tools/pipeline/upload_photos.sh` is kept for a future move to
Cloudflare R2.)

## Device tests

Tests run only on a real phone over adb, never an emulator:

```bash
tools/devicetest/run.sh "" /tmp/shots        # all tests; screenshots are pulled to /tmp/shots
tools/devicetest/run.sh m5 /tmp/shots        # only the M5 tests
```

They take over the phone's screen for a few minutes. On MIUI phones, scripted taps and `pm clear` are
blocked unless "USB debugging (Security settings)" is on; the instrumented tests work without it.

## Licence

Code: Apache-2.0 ([`LICENSE`](LICENSE)). Catalogue data: CC BY-SA 4.0 ([`DATA_LICENSE.md`](DATA_LICENSE.md)).
Brand logos are trademarks of their owners, shown only to identify the brands.
