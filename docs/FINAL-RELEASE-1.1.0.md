# Final public release 1.1.0

Changes in this pass:
- Settings > Display > EDIT HUD POSITION opens a visual editor using the live HUD and existing scale.
- Left drag moves it; Save commits only X/Y through existing storage, Cancel/Escape discards movement, Reset Position previews the default (8,8).
- The editor previews hidden HUDs and captures gameplay input. Editor-only bounds keep the HUD on screen where it fits.
- Compact title is now DONUT PROFIT. Its other content and detailed HUD styling are unchanged.
- Final metadata version is exactly 1.1.0; description is exactly: Track your DonutSMP balance, spending, revenue, and daily net earnings with a clean, customizable HUD.
- Original 512x512 icon and Mod Menu integration are preserved.
- Sidebar diagnostics are disabled unconditionally. No account identifiers or scoreboard dumps are emitted by that helper.

Validation:
- gradlew.bat build
- gradlew.bat runClient -Psmoke
- gradlew.bat runClient -Psmoke -PeditorRestartSmoke (after the main smoke run)
- validation/final-1.1.0/verify-scale.ps1

Existing tests are retained. Development fixtures remain in src/smoke and are never packaged in the production JAR. The restart smoke reads the fixture marker created by the main smoke run and checks saved editor coordinates in a new Minecraft process.

Compatibility: Minecraft 1.21.11, Fabric Loader 0.18.4, Fabric API 0.141.3+1.21.11, Java 21. Mod Menu 17.0.0 is an optional separately installed mod. No API key or external balance request is required or introduced.

Limitations: Position uses existing logical GUI coordinates. A HUD larger than the available window may be partially clipped instead of rescaled; its anchor remains visible. Validation uses synthetic local-client data, not a live DonutSMP connection. Save in the editor commits position immediately; other pending settings require Save in the parent settings screen.
