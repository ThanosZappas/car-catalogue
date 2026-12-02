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

## M3: data pipeline (defaults)

26. **Main source: RDW Open Data (Netherlands), public domain (CC0).** Three parts are joined: the
    register of every registered car (brand, commercial name, exact cc, body, doors, empty mass,
    first-registration date, EU type-approval keys, number of cars), fuel/emissions per plate (fuel,
    kW, NEDC and WLTP CO2, consumption, hybrid class), and the EU type-approval register (gearbox
    type and gears, engine code, driven axles, body code). It is the only open source found that has
    gearbox type for each version.
27. **The Dutch market stands in for the European market.** Every EU type approval is valid across
    the EU, so EU-approved versions registered in the Netherlands are European-market cars. Models
    sold in Greece but not in the Netherlands will be missing (e.g. Toyota Corolla Cross); they are
    listed in missing_cars.csv via each brand's "expected models" list.
28. **"Year" = year of first registration** (in any EU country, as the register records it). This is
    also the date the Greek road tax uses.
29. **Scope filter.** From 1998 (EU type approval mandatory for new cars) only EU-approved versions
    count; versions without one are individual imports (US, Japan) and are logged as out of scope.
    Before 1998, national approvals are accepted for models with at least 20 registered cars, and a
    version needs at least 3 cars (fewer = likely import or data error, logged). Camper, ambulance,
    wheelchair and other conversions are out of scope. Commercial registrations count only for
    double-cab pickups.
30. **Which sources were not used and why.** auto-data.net: its terms forbid automated collection.
    UK VCA car fuel data: its robots.txt disallows all automated access and downloads need a web
    form. EEA CO2 monitoring (EU-wide, includes Greek registrations): servers returned 503 during
    the build; retried in M4. ADEME (France): kept as a fallback (no cc in most years).
31. **Gearbox:** from the type approval (codes M = manual, A = automatic, C = CVT). If the exact
    version is missing but every version of the same approval variant has one gearbox, that one is
    used (provenance "type-approval-variant"). For pre-1998 cars only the name is available: "AUT",
    "AUTOMAAT", "ATM", "CVT" etc. mean automatic; a plain name counts as manual **only** when an
    automatic of the same model, cc and year exists alongside it (provenance "inferred-sibling").
    Otherwise the gearbox stays unknown and the record goes to missing_cars.csv.
32. **Curated facts** in the model configs may fill an empty field only, and must cite a source URL
    (stored in provenance). First use: Mitsubishi Outlander and Eclipse Cross PHEV use a single-speed
    GKN Multi-Mode eTransmission (Wikipedia, citing Green Car Congress).
33. **Hybrid power** is the combustion engine's net power as type-approved, not the marketing system
    output (e.g. Corolla 1.8 Hybrid: 72 kW engine, 90 kW system). The app labels it "engine power".
34. **Petrol + LPG** on a plate is treated as an aftermarket conversion (very common in the
    Netherlands) unless the type approval itself lists a gas fuel.
35. **CO2 is stored as a range** (lowest and highest value seen for the variant: wheels and trims
    differ). The tax estimate shows a range when the two ends give different amounts.
36. **Doors** are the most common count, plus one for the tailgate on hatchbacks, wagons, SUVs and
    MPVs (the Dutch register counts side doors only). Doors do not split variants.
37. **Variant merging:** versions within 2 kW are the same engine tune; records with unknown power,
    drive or body join the most common matching sibling; thin edge years (under 3% of the peak year)
    are trimmed as late registrations of old stock.
38. **Names:** "{Model} {litres} {fuel}" (e.g. "Corolla 1.8 Hybrid"); Lexus and Mercedes use their
    own designations ("NX 300h"). The registered commercial names, which hold 1990s trim names (XLi,
    GLi, GTS-i), are added to the search text.
39. **Grey-import model names** (Skyline, Silvia, Chaser, Cappuccino, Miata...) are not mapped to any
    model, so they fall out as out of scope rather than "missing".
40. **Raw source data is streamed into one SQLite file per brand** (`tools/raw/rdw/<brand>.sqlite`)
    and keeps only the fields the build uses. Type-approval rows are fetched only for versions that
    were actually registered. Mercedes-Benz alone has millions of type-approval rows; holding them in
    memory crashed the build machine once (2026-12-01).
41. **Build-machine safety:** heavy steps run through `tools/guard.sh` (3 of 4 cores, low priority,
    stops the job if RAM use passes ~88% or free disk drops below 1.5 GB). Gradle is capped at a
    2 GB heap with Kotlin compiled in-process. The HTTP cache is off for bulk RDW pages; the
    machine's disk was ~98% full.
42. **Generation codes are not filled in pass 1.** Wikidata rarely links generations, and Wikipedia
    infoboxes were too inconsistent to parse reliably (overview boxes span whole model histories),
    so publishing them would mean guessing. Listed in the known gaps.

## M5: core UI (defaults)

43. **Search** uses FTS4 prefix matching on every word, ANDed, with all filters as SQL parameters.
    Results are paged (Paging 3, 40 per page). Sort: most common (by registrations) by default, also
    newest, name and power. The filter sheet shows a live "Show N variants" count before applying.
44. **Registration year for the tax** defaults to the variant's last model year (capped at the
    current year), and the car page has a year stepper limited to the variant's own years.
45. **When the CO2 range gives two different amounts, the tax shows a range** (for example
    "€99.12 – €116.62 per year") and explains both ends.
46. **Hybrid power** is labelled "Engine power (combustion engine)", with a note that it is not the
    combined system output (see decision 33).
47. **No photos yet:** a car outline on a soft gradient stands in everywhere a photo will appear.

## M4: data fill (defaults)

48. **Variants are split by EU type-approval family** (approval number without its revision), so a new
    generation starts a new variant even when the engine carried over. Exception seen: Toyota kept one
    approval family for the Aygo 2005–2019.
49. **EU body code AF ("multi-purpose") yields to the register's body** when that says hatchback,
    saloon, wagon or SUV; Yaris, Aygo and iQ are fixed to hatchback in the Toyota config.
50. **Mercedes internal chassis codes used as names** ("202 018" = W202 C-Class, "170 447" = R170 SLK,
    "906 …" = Sprinter) are mapped to their class; most Sprinter-code registrations are campers and
    ambulances and stay out of scope.

## M6: lists and compare (defaults)

51. **Lists export format** (`car-catalogue-lists.json`): `{app, format: 1, exportedAt, favourites,
    lists: [{name, cars: [{variantId, label}]}]}`. Import merges: favourites are added, lists with the
    same name (ignoring case) get the missing cars, nothing is deleted.
52. **Compare ranks** power (higher), CO₂, consumption, weight and road tax (lower); engine size, fuel,
    gearbox, drive and body are shown but not ranked. CO₂ and consumption are compared only within the
    same test cycle. Tax uses each car's latest model year.

## M7: car.gr (defaults)

53. **Link pattern** `https://www.car.gr/used-cars/<brand>/<model>.html` (lower case, spaces as
    underscores, hyphens kept), taken from car.gr's public search pages. car.gr blocks automated
    access with a human check, which was not bypassed. Mercedes-Benz links to `/used-cars/mercedes.html`
    because its model pages use internal codes. All URL logic is in `domain/links/CarGr.kt`; brand
    spellings are data (`brands.json`: `car_gr`, `car_gr_model_pages`).

## M8: logos (defaults)

54. **Logos are public-domain SVGs from Wikimedia Commons** (the brand's Wikidata logo or its emblem
    version), bundled in assets and drawn with Coil's SVG decoder on a white rounded tile in both themes
    (several logos are black). Credits are in `brands.json` and Settings → About.

## M9: photos (defaults)

55. **One photo per photo group** (model + body + type-approval family, split if it spans more than
    6 years), not per variant. Chosen automatically from Wikimedia Commons with strict rules (brand and
    model and a year inside the group's years in the file title; open licence; no interiors, rear
    views, details, race/rally, crashes, toys, or China-market versions; longer sibling models such as
    "Yaris Cross" rejected for "Yaris"). Saved as 1024 px WebP (quality 72).
56. **Hosting:** Cloudflare R2 bucket `car-catalogue-photos`, paths `v1/<group>.webp`, long cache
    lifetime. The public base URL is one Gradle property (`carCatalogue.photoBaseUrl`); empty = no
    downloads. Uploads use `wrangler` under Kostas's own login.
57. **Photo cache:** Coil disk cache capped at 150 MB in the app's cache folder; Settings → Photos can
    turn downloads off and clear the cache. Each photo's author, licence and Commons page are shown.

## Device tests (defaults)

58. **Instrumented Compose tests run on the real phone over adb** (`tools/devicetest/run.sh`). MIUI
    blocks shell taps, `pm clear` and an app starting its own screen from the background, so each test
    starts the app with a shell `am start` and drives it from inside. Screenshots are taken only while
    the app is in front.

59. **Photo hosting changed from Cloudflare R2 to GitHub + jsDelivr** (Kostas, 2026-12-02: R2 asks for
    a payment card). Photos and `CREDITS.md` live on the public repo's orphan `photos` branch; the app
    loads them from `https://cdn.jsdelivr.net/gh/ThanosZappas/car-catalogue@<commit>/`, pinned to a
    commit so cached copies never go stale. The set is re-encoded to stay under jsDelivr's ~50 MB
    limit per repository version.

## Look and feel (Kostas, 2026-12-02)

60. **Two palettes, switchable in Settings → Colours:** *Sport* (asphalt/carbon greys, steel, chalk,
    racing yellow #FFC20E; the agent's proposal) and *Grape* (coffee bean, midnight violet, deep
    purple, grape soda, with lilac #EDE4F5 in place of honeydew). Both have light and dark schemes.
    Default: Sport, matching the black-and-yellow direction Kostas asked for the icon. In Sport light
    mode yellow stays on buttons and tiles but yellow text becomes dark gold (#7A5A00) for contrast;
    in Grape dark mode grape text uses a lighter tint (#DB86C4). "Use wallpaper colours" overrides both.
61. **App icon:** Kostas's Civic Type R (EK9) image, cut out and only recoloured to racing yellow, above
    the word CATALOGUE (Inter Display SemiBold, tracked to the car's body length, chalk on a carbon
    gradient). Adaptive icon with foreground, background and monochrome (themed icon) layers.
    Alternatives kept in `design/app-icons/`: Impreza in racing yellow and in its original blue.
    Generator: `tools/icon/make_icon.py`.
62. **README screenshots from the real phone:** `tools/devicetest/readme_shots.sh` runs an instrumented
    tour (`ReadmeScreenshots`) that captures only the app's own window (no status bar, notifications
    or other apps' chat bubbles), so private content cannot end up in the repository. For that run the
    debug and test APKs are signed with the release key (opt-in Gradle property
    `carCatalogue.signDebugWithReleaseKey`), so they install over the release build without wiping
    Kostas's data; the tour restores the settings and compare slots it changes, and the script puts
    the release build back. Images: 540 px WebP with rounded corners in `docs/images/screens/`.
