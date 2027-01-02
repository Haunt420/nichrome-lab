# Nichrome Lab

Offline Android app showing how current (or voltage) turns into heat in resistance wire.

- Alloys: NiCr 80/20, NiCr 70/30, NiCr 60/16, Kanthal A1, each with its Ω/ft or Ω/m
- 14-40 AWG round wire or flat ribbon (width × thickness), 1 to 600 in
- Four tabs in the order you work: **Wire**, **Mount** (straight, coil, foam cutter, insulated), **Power**, **Chart**
- Temperature, safety rating, a drawing of the wire and volts/amps/watts/ohms stay on screen
- Set volts, set amps, or set a temperature; at a set temperature it says how long to cut the wire
- Meter reading in plain ohms across your piece replaces the calculated resistance
- Sheets for every size in every alloy, battery and supply current limits, and safety notes with a copy button
- Settings are kept between launches
- Copper and Pine theme; Barlow and IBM Plex Sans (SIL Open Font License, texts in `app/src/main/assets/licenses/`)

## Get the APK

Actions tab → latest **Build APK** run → download `nichrome-lab-apk`, unzip, install `app-debug.apk`.

`app/debug.keystore` is a throwaway debug key, committed so new builds install over old ones.
Don't use it for a release.

## How the numbers are made

| Quantity | Method | Trust |
|---|---|---|
| Resistance, volts, watts | R = ρ(T)·L/A | Good; matches datasheet Ω/ft within 2% |
| Straight wire temperature | Natural convection (Churchill-Chu, scaled 1.22×) + radiation | Within about 6% on current vs a published 80/20 table, 425-1100 °C |
| Coil temperature | Correction fitted to a 1/8" arbor, 2× pitch table | Within about 15%; other pitches are interpolated |
| Insulated | Cylindrical conduction, then convection + radiation | Unvalidated estimate, typical material values |
| Foam cutter | Idle straight wire | Cutting load is not modelled |
| Ribbon resistance | ASTM B344 section allowance: 0.83 if width > 15× thickness, else 0.94 | Good when size is accurate |
| Ribbon temperature | Round wire with the same surface area | Unvalidated. A published design table runs hotter (30-40% less current at 1200 °F), so safety rates that hotter case. Mica card not modelled, no coil setup |

Other alloys reuse the 80/20 fit with their own resistivity and emissivity.
End cooling is ignored, so very short wires really run cooler. No airflow or water.
Below about 400 °C there is no published reference in the fit; treat those as rough.

References: Kanthal resistivity and temperature factors; Omega/Farnell straight and coiled current tables.
