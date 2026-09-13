# V1.1.1 build verification

- Full suite: 135 tests passed, zero failures/errors.
- Minecraft 1.21.11 startup/UI smoke: passed.
- Fresh Minecraft process: editor position, saved reconnect delta and active manual period all restored correctly.
- Manual reset UI: confirmation required; Cancel leaves data unchanged; Reset archives the old period and starts from the current balance; missing balance is blocked.
- Period regressions: exact boundaries, multiple resets, history preservation, custom schedules, reconnect deduplication, reconciliation, schema migration, changed accounts and failed saves.
- HUD scale measurements at 1.0, 0.9, 0.8, 0.7 and 0.6 remain unchanged, within one raster pixel.
- Renderer, HUD editor, reader/parser, Mod Menu integration and icon match their pre-pass source/asset hashes.
- Release metadata: 1.1.1, Minecraft 1.21.11, client, MIT, approved public description and original 512x512 icon.
- Production JAR resource allowlist verified: metadata, icon, key translations, license and manifest only. No test classes, logs, private data or diagnostic output.

Commands:

    gradlew.bat test
    gradlew.bat build runClient -Psmoke
    gradlew.bat runClient -Psmoke -PeditorRestartSmoke
    powershell -File src/smoke/verify-scale.ps1
    gradlew.bat build

Artifact: build/libs/donut-profit-tracker-1.1.1.jar
Project archive: ../DonutProfitTracker-1.1.1-final-project.zip
Runtime: Fabric Loader 0.18.4, Fabric API 0.141.3+1.21.11, Java 21; Mod Menu 17.0.0.

The tests use synthetic local scoreboard objects. Offline balance changes spanning an automatic reset still use the first valid new-day reading as the baseline. Older history preserves its totals; missing period timestamps are derived from the saved reset/date information. Manual reset requires a currently available balance. Existing oversized HUD clipping behavior is unchanged.

Changed repository files (A = added, M = modified, D = removed, R = moved):

    M	.gitignore
    M	BUILD-RESULTS.md
    A	CHANGELOG.md
    M	README.md
    M	build.gradle
    D	docs/FINAL-RELEASE-1.1.0.md
    A	gradle/wrapper/gradle-wrapper.jar
    M	gradlew
    M	src/main/java/com/lvntix/donutprofit/ConfigScreen.java
    M	src/main/java/com/lvntix/donutprofit/Ledger.java
    A	src/main/java/com/lvntix/donutprofit/ResetTodayScreen.java
    M	src/main/java/com/lvntix/donutprofit/SidebarDebug.java
    M	src/main/java/com/lvntix/donutprofit/StatisticsScreen.java
    M	src/main/java/com/lvntix/donutprofit/Tracker.java
    M	src/main/resources/fabric.mod.json
    M	src/smoke/java/com/lvntix/donutprofit/SmokeClient.java
    R100	validation/final-1.1.0/verify-scale.ps1	src/smoke/verify-scale.ps1
    A	src/test/java/com/lvntix/donutprofit/ManualPeriodTest.java
    A	src/test/java/com/lvntix/donutprofit/ReconnectAccountingTest.java
    M	src/test/java/com/lvntix/donutprofit/ScoreboardFlowTest.java
    M	src/test/java/com/lvntix/donutprofit/TrackerTest.java
    D	validation/final-1.1.0/TEST-com.lvntix.donutprofit.ScoreboardFlowTest.xml
    D	validation/final-1.1.0/TEST-com.lvntix.donutprofit.SidebarRegressionTest.xml
    D	validation/final-1.1.0/TEST-com.lvntix.donutprofit.TeamPrefixRegressionTest.xml
    D	validation/final-1.1.0/TEST-com.lvntix.donutprofit.TrackerTest.xml
    D	validation/final-1.1.0/editor-drag-hidden-hud.png
    D	validation/final-1.1.0/editor-edge.png
    D	validation/final-1.1.0/hud-scale-100.png
    D	validation/final-1.1.0/hud-scale-60.png
    D	validation/final-1.1.0/hud-scale-70.png
    D	validation/final-1.1.0/hud-scale-80.png
    D	validation/final-1.1.0/hud-scale-90.png
    D	validation/final-1.1.0/hud-v12-1280x720-compact.png
    D	validation/final-1.1.0/modmenu-configure.png
    D	validation/final-1.1.0/modmenu-settings.png
    D	validation/final-1.1.0/scale-measurements.txt
