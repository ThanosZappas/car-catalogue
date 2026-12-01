# Decisions

Choices made while building Car Catalogue, newest last. "Kostas" = answered by the owner in M0;
"default" = picked by the agent when something was ambiguous.

## M0: scope and setup (answered by Kostas, 2026-12-01)

1. **Market scope: Greek/European variants only, for now.** US-only, Japan-only (JDM, kei) and other
   non-European variants are out of scope and are not logged as missing.
2. **Data sources approved:** Wikidata and Wikipedia; the EU (EEA) CO2 monitoring data; manufacturer
   press sites and brochures; commercial spec sites *only where their robots.txt and terms allow
   automated reading*, at a slow rate, facts only. car.gr is never scraped.
3. **Road tax:** logic and tariffs ported from Kostas's own app (VehicleTaskCalculator, AADE values
   read 2026-11-03).
   - The catalogue knows model years, not first-registration dates. The registration year defaults
     to the model year and can be changed on the detail screen.
   - **2010: every 2010 car is taxed by engine size (cc) for now**, and the result is flagged
     "depends on registration month" (cars first registered from 1 Nov 2010 are actually taxed by
     CO2). Kostas wants this handled properly later; it is listed in the known gaps.
   - NEDC and WLTP CO2 are stored separately. Tax uses NEDC for 2011–2020 registrations and WLTP from
     2021; if the needed value is missing the app says "tax unavailable" instead of guessing.
4. **Photos: Cloudflare R2** (Kostas has an account). Kostas creates the bucket and logs in when M9
   starts; the agent never handles the credentials.
5. **Names:** project/repo `car-catalogue`; app label "Car Catalogue". Android package names cannot
   contain hyphens, so the application ID is **`gr.car_catalogue`** (Java convention: hyphen →
   underscore). minSdk 26 (Android 8.0).
6. **Vans and pickups:** passenger versions of vans/MPVs and double-cab pickups are included. Cargo
   vans and chassis-cabs are excluded. Pickups show "tax unavailable" because in Greece they are
   usually registered as trucks, which are taxed by weight.
7. **What a variant is:** generation + engine + power + gearbox + drivetrain + body. One record per
   variant per model year. **Trim levels and special editions** (e.g. MX-5 "Nardi Torino", "Twins
   edition") are *not* separate cars, but they are stored and shown on the car's page and are
   searchable, so the user knows they exist.
8. **Repository:** https://github.com/ThanosZappas/car-catalogue — commit and push at the end of
   every milestone. Code under Apache-2.0; catalogue data under CC BY-SA 4.0 (Wikipedia-derived);
   photos keep their own licences with credits in the app. A new release keystore is generated
   locally for M11 and never committed.
9. **Design: mockup B "Showroom"** (dark-first, hero search, cards, big number tiles, filter bottom
   sheet, paired bars in Compare). Kostas will provide the final colour palette and the app logo
   later; until then the agent's own placeholder palette and launcher icon are used.

## M1: skeleton (defaults)

10. **No DI framework.** A small `AppContainer` creates repositories once; ViewModels get them through
    `viewModel { }` initializers. Keeps dependencies lean.
11. **Two databases.** `catalogue.db` is copied from the APK and is read-only in practice; `user.db`
    holds favourites and lists. Refreshing catalogue data can never wipe user data.
12. **Catalogue refresh = data version, not Room version.** `assets/database/catalogue.json` carries a
    data version (date + content hash). When it differs from the installed one, the app deletes its
    copy and Room re-copies the asset. Room's schema version only changes when tables change.
13. **The asset database is generated from Room's exported schema** (`app/schemas/`), so the Python
    pipeline and the app cannot disagree about tables, columns or FTS.
14. **Dynamic colour is off by default** (toggle in Settings → "Use wallpaper colours"). The Showroom
    look depends on its palette, and Kostas will provide a final one. Theme: System / Light / Dark.
15. **Bottom tabs: Explore, Brands, Lists, Compare.** Mockup B called the lists tab "Garage"; "Lists"
    is clearer and matches the feature (Garage suggests cars you own).
16. **Brands are listed alphabetically** in the app. The `order` in `tools/config/brands.json` is the
    pipeline processing order requested for M4.
17. **Toolchain matches the other projects on this machine:** AGP 9.4.1, Kotlin 2.4.21, KSP 2.3.13,
    Compose BOM 2026.06.01, Room 2.8.5, Navigation 2.9.8 (type-safe routes), DataStore 1.1.7,
    Coil 3.5.0, compileSdk/targetSdk 36, JDK 17.

## M2: schema and tax engine (defaults)

18. **Tax tariffs live in a versioned JSON asset** (`app/src/main/assets/tax/gr_road_tax.json`):
    `formatVersion` (file layout), `version` (tariff edition), a source list, and a `source` id on
    every band. Values ported from VehicleTaskCalculator and re-checked against the AADE English page
    on 2026-12-01: identical. AADE states the CO2 method applies "regardless of the technology", so
    no hybrid exemption is modelled.
19. **App-specific tax rules sit in the file's `policy` block, not in code:** cutoff-year method
    (`CC`, per Kostas), commercial body types (`PICKUP`), year and CO2 limits.
20. **Electric/fuel-cell cars registered before Nov 2010 get "tax unavailable"** (the cc table does
    not fit a car without an engine; the law text does not cover it). From Nov 2010 they are taxed
    by CO2 like everyone else, which is 0 g/km for battery-electric cars; the pipeline records that
    0 with the provenance "definition", not as a measured value.
21. **A catalogue row (`variant`) is a span of model years.** The pipeline works year by year, as
    requested, and merges consecutive years whose specs are identical. Each year inside the span is
    one "record" for coverage and missing-car reporting.
22. **Vocabulary:** `fuel` HYBRID covers full and mild hybrids (`fuel_detail` says which);
    `transmission` AUTOMATIC includes torque-converter, CVT, dual-clutch and automated manuals;
    `drivetrain` AWD = permanent/automatic all-wheel drive, FOUR_BY_FOUR = selectable/part-time with
    low range; `body_type` folds roadsters into CONVERTIBLE, liftbacks into HATCHBACK, crossovers and
    off-roaders into SUV. The list is shared by app and pipeline (`tools/config/vocab.json`, checked
    by a unit test).
23. **Search uses Room FTS4 with the unicode61 tokenizer**, keeping "." and "-" inside tokens so
    "1.8" and "c-hr" are single words. The pipeline adds compact spellings (c-hr → chr) to the
    search text.
24. **No SQL foreign keys in the catalogue.** It is never written at runtime; the pipeline checks
    every reference and indexes keep joins fast.
25. **Variant ids are readable slugs** (brand/model/generation/name-body-gearbox-drive-firstyear).
    User lists will also store the car's name, so a car whose id changes after a data refresh still
    shows up by name instead of vanishing silently.
