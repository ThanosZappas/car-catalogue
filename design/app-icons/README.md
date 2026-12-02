# App icons

The app icon is the Civic Type R (EK9) with the CATALOGUE lockup in the Sport palette
(`civic_yellow`). Two alternatives are ready for later: `impreza_yellow` and `impreza_blue`
(original paint). Each folder holds the adaptive-icon layers for every density and a preview.

To switch the app icon, regenerate it straight into the app resources:

```bash
python3 tools/icon/make_icon.py tools/icon/cars/impreza_blue.png app/src/main/res --res
```

The car images in `tools/icon/cars/` were cut out of images supplied by Kostas and only recoloured.
Check you have the right to use the source artwork before publishing (see KNOWN_GAPS.md).
