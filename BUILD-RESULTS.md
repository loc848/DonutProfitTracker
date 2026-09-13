# Final release build — 1.1.0

Full suite: 112 tests passed, zero failures/errors.
Minecraft startup/UI smoke: PASSED on 1.21.11, Fabric Loader 0.18.4, Fabric API 0.141.3+1.21.11, Java 21.
Editor integration checks: open, drag, hidden-HUD preview, Save, Cancel, Reset, bounds and stored-coordinate reload all passed.
Separate Minecraft process restart: PASSED; saved editor position (60,40) loaded correctly.
Existing scoreboard, accounting, history, reset, F8/F9 and Mod Menu checks passed.
Scale framebuffer measurements: unchanged at 1.0, 0.9, 0.8, 0.7 and 0.6; fixed anchor and exact dimensions within one raster pixel.
Screenshots inspected: editor, edge placement, Compact DONUT PROFIT title, final Mod Menu name/icon/description/Configure.

Protected logic source hashes and icon hash unchanged. HUD scale matrix, colors, detailed coordinates and financial content preserved. Sidebar diagnostic entry gate disabled unconditionally; no sidebar dumps emitted.
JAR metadata and 512x512 icon verified. Resource allowlist contains only metadata, icon, key translations, license and manifest. No smoke/JUnit/Mod Menu dependency classes are bundled. No API-key requirement or external balance requests introduced.

Artifact: build/libs/donut-profit-tracker-1.1.0.jar
Project ZIP: ../DonutProfitTracker-1.1.0-final-project.zip
Evidence: validation/final-1.1.0 (local synthetic client runs).
Non-critical limitation: a HUD larger than the window can be partly clipped, preserving the existing exact scale.
