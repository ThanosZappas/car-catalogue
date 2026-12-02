<p align="center">
  <img src="docs/images/icon.png" width="112" alt="Car Catalogue app icon">
</p>

<h1 align="center">Car Catalogue</h1>

<p align="center">
  An offline Android catalogue of 5,600 car variants sold in Europe from 1990 to 2026:<br>
  specs, the Greek road tax, favourites and lists, and a side-by-side compare.<br>
  No ads, no login, no analytics.
</p>

<p align="center">
  <img src="docs/images/screens/01_explore.webp" width="180" alt="Explore">
  <img src="docs/images/screens/04_car.webp" width="180" alt="A car's page with photo and key figures">
  <img src="docs/images/screens/05_car_specs.webp" width="180" alt="Greek road tax and specs">
  <img src="docs/images/screens/06_compare.webp" width="180" alt="Two cars compared">
</p>
<p align="center">
  <img src="docs/images/screens/03_brand.webp" width="180" alt="A brand's models">
  <img src="docs/images/screens/07_search.webp" width="180" alt="Search results">
  <img src="docs/images/screens/09_settings_grape.webp" width="180" alt="Settings in the Grape theme">
  <img src="docs/images/screens/10_explore_light.webp" width="180" alt="Light mode">
</p>

## Features

- **About 5,600 variants in 249 models** from Toyota, Lexus, Honda, Nissan, Mazda, Mitsubishi, Subaru,
  Suzuki, Daihatsu and Mercedes-Benz, model years 1990–2026, including vans and pickups.
- **Search** by model, engine size, engine code or power, and filter by brand, years, fuel, gearbox,
  body, drive, engine size and power.
- **Specs from official registers**: engine size, power, fuel, gearbox, drive, CO₂ (NEDC and WLTP),
  consumption, weight and engine code. Nothing is guessed; a value the sources don't have stays empty.
- **Greek road tax** (τέλος κυκλοφορίας): an estimate for each registration year, by engine size or
  CO₂, from the official AADE tariffs.
- **Favourites and lists**, with export to a file and import back.
- **Compare** two cars side by side, with the better value in each row highlighted.
- **Find used**: opens the model's used-car listings on car.gr.
- **Photos** from Wikimedia Commons, with author and licence on every car page. They can be turned off.
- **Two colour themes**, Sport (black and racing yellow) and Grape, each in light and dark.
- **Works offline.** The catalogue is inside the app; the internet is used only for photos.
  No ads, no account, no analytics, and the only permission is internet access.

Open source and non-commercial.

- Choices and their reasons: [`DECISIONS.md`](DECISIONS.md)
- What is not covered yet: [`KNOWN_GAPS.md`](KNOWN_GAPS.md)
- Cars the sources could not complete: [`missing_cars.csv`](missing_cars.csv)
- Adding a brand is configuration only (see [Adding a brand](#adding-a-brand)).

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

The README screenshots come from the same phone:

```bash
tools/devicetest/readme_shots.sh             # 10 screens into docs/images/screens/
```

It signs the test build with the release key, so it installs over the installed app without wiping its
data, captures only the app's own window, and puts the release build back afterwards.

The tests take over the phone's screen for a few minutes. On MIUI phones, scripted taps and `pm clear` are
blocked unless "USB debugging (Security settings)" is on; the instrumented tests work without it.

## Licence

Code: Apache-2.0 ([`LICENSE`](LICENSE)). Catalogue data: CC BY-SA 4.0 ([`DATA_LICENSE.md`](DATA_LICENSE.md)).
Brand logos are trademarks of their owners, shown only to identify the brands.
