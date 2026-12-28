# MS4 water-demand calculation

MS4 is the only service that calculates water demand. For a dated estimate it requests:

1. Plot area and irrigation efficiency from MS1.
2. A daily ET₀ snapshot for every requested date from MS2.
3. The planted crop and selected Kc stage from MS3.

The implemented unit conversion is:

```text
ETc (mm) = ET₀ (mm) × Kc
Net volume (m³) = ETc (mm) × area (m²) ÷ 1000
Gross volume (m³) = net volume (m³) ÷ irrigation efficiency
```

`1000` is the millimetre-to-metre unit conversion. The implementation does not subtract effective rainfall or add another agricultural constant. Irrigation efficiency must be supplied in the range `(0, 1]`. A daily ET₀ row is matched against its technical `forDate` field; fetched time and source are retained. A missing, null, or stale observation blocks estimate creation and returns a clear error.

Kc and ET₀ values must come from a source entered by the team. No Kc catalogue seeds or live provider claims are included. The formula is a transparent planning estimate, not a claim of locally validated agricultural advice. The presentation’s example near 181 m³ is illustrative only.

The approved UML `DailyEstimate(date, etcMm, grossM3)` remains unchanged. Technical persistence stores the inputs used (`areaM2`, `kc`, efficiency, crop ID/name/stage, ET₀, source, net volume) for explainability and reproducibility.
