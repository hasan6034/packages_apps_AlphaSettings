# AlphaSettings

AlphaDroid's Compose settings library, hosted by Settings through SPA. This is the A17
integration skeleton; the style-specific hub compositions and feature pages follow separately.

`AlphaSettingsPages.create()` takes section descriptors with host callbacks. Settings owns
legacy destinations; this library does not depend on Settings-core or its R class. The current
Visuals destination opens the existing Display appearance section without changing its owner.
The same available sections feed the page and per-row SPA search.

The first hub uses the shared grouped layout and the selected style's materials. It has no
settings writes, custom theme root, separate APK or placeholder feature controls.

This repository is local on `alpha-17.0` pending remote publication and manifest registration.
Do not add an unavailable remote branch to the shared manifest. Implementation plan:
`/mnt/data/workdir/a17/alphasettings-redesign.md`.

Model-only host fixtures (copies and output stay outside the ROM tree):

```
python3 /mnt/builds/alpha/packages/apps/AlphaSettings/tests/host/run.py /mnt/builds/alpha /mnt/data/workdir/temp/alphasettings-host
```

These exercise the production section registry with stub Android/Compose boundary types.
They do not validate Compose rendering, activity navigation or Settings search on a device.
