# Car Catalogue

Offline-first Android catalogue of car variants (1990–2026) with specs, the Greek annual road tax
(τέλος κυκλοφορίας, estimate), favourites and lists, a two-car compare, and a link to used listings on
car.gr. No ads, no login, no analytics. Open source, non-commercial.

Work in progress — full build, data-pipeline and "add a brand" instructions arrive with the handover
milestone. See `DECISIONS.md` for the choices made so far.

## Build

```bash
python3 tools/pipeline/build_db.py   # regenerate the bundled catalogue database
./gradlew assembleDebug
```

## Licence

Code: Apache-2.0 (`LICENSE`). Catalogue data: CC BY-SA 4.0 (`DATA_LICENSE.md`).
