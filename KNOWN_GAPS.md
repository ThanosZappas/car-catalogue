# Known gaps

What the catalogue does not cover yet, and why. Each line is something a later pass can improve.

## Data

- **1990–1997 gearboxes.** Before EU type approval (1998) the only gearbox information is the registered
  name ("AUT"). Cars without it are listed in `missing_cars.csv` (about 1,100 model-year rows), so many
  1990s variants are absent from the app rather than shown with a guessed gearbox.
- **Market = Netherlands as a stand-in for Europe.** Models sold in Greece but not in the Netherlands are
  missing (e.g. Toyota Corolla Cross). The EU-wide EEA CO₂ dataset, which includes Greek registrations,
  was unreachable (HTTP 503) during the build; adding it is the best next step.
- **Generation codes** (E210, W204…) are not filled. Variants are split by EU type-approval family,
  which follows generations in most cases; a few manufacturers kept one approval across generations
  (e.g. Toyota Aygo 2005–2019 appears as one span).
- **Trim levels and special editions** are not stored as such. 1990s trim names (XLi, GLi, GTS-i…)
  are searchable because they are in the registered names; modern trims (Active, Luxury, Nardi
  Torino…) are not in the source.
- **Hybrid power** is the combustion engine's type-approved power, not the marketing system output.
- **Body type** follows the registration data: a few tall hatchbacks are registered as MPVs.
- **Model years = first-registration years.** A car registered later than its production (old stock,
  imports) can stretch a variant's span by a year.

## Road tax

- **2010:** every 2010 car is estimated by engine size (Kostas's choice); cars registered from
  November 2010 are really taxed by CO₂. The app flags this on every 2010 estimate.
- **Pickups** show "tax unavailable": in Greece they are usually registered as trucks (taxed by weight).
- **Electric cars before November 2010** show "tax unavailable" (the engine-size table does not fit them).

## Photos

- Photos are chosen automatically from Wikimedia Commons by strict rules (brand, model and a year in
  the file title, open licence, no interiors/rear/details, no China-market versions). Some groups have
  no photo, and an occasional pick may show a different body style or facelift.
- Photos are served by jsDelivr from the repository's `photos` branch (free; no service level). If jsDelivr
  is unreachable the app keeps showing placeholders; everything else stays offline.

## Links

- **car.gr** blocks automated access with a human check, so the link pattern
  (`/used-cars/<brand>/<model>.html`) was taken from car.gr's public search pages and not opened in a
  live browser session. Mercedes-Benz links to car.gr's brand page because its model pages use internal codes.

## App

- English only; all text is in string resources, ready for a Greek translation.
- **App icon artwork rights:** the icon and its Impreza alternatives are made from car images Kostas
  supplied (they appear to be other artists' illustrations and show makers' marks such as the Type R
  badge). Confirm the right to use them before publishing the app outside personal use.
