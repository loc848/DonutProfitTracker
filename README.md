# Donut Profit Tracker — V1.1.0

Client-side Fabric mod for **Minecraft 1.21.11**, **Fabric Loader 0.18.4**, **Fabric API 0.141.3+1.21.11**, and **Java 21**. This updates the existing project.

## Install and use

Replace the previous Donut Profit Tracker JAR with **build/libs/donut-profit-tracker-1.1.0.jar** in your Modrinth profile's **mods** folder. Keep only one version installed. Modrinth: open the profile's folder, then open mods. Use %APPDATA%\.minecraft\mods only when that is the game directory of the profile you launch.

- **F8** toggles the HUD.
- With **Mod Menu for Minecraft 1.21.11** installed, open **Mods > Donut Profit Tracker > Configure** to access the same existing settings directly. Mod Menu is optional and is not bundled in this JAR. Development uses Mod Menu 17.0.0 and its documented Java API.
- **F9** opens Today / Previous days; click **Settings** to configure the daily reset, HUD position, scale, opacity, and compact/full formatting.
- **F10 is no longer registered.** There is no session tracker.

V1.2 is a visual update: native pixel text, aligned values, a translucent dark background, restrained teal/orange/green accents and a separate Net Today row. Negative net is red; zero is neutral and retains the existing +$0 formatting. Technical errors are omitted from the HUD; diagnostics remain available in the existing screens/logs.

Detailed HUD is the default. Enable **F9 > Settings > Display > Compact HUD** for DONUT PROFIT, balance and net today only. Compact numbers remains a separate setting. Existing X/Y, scale and opacity controls remain available. Scale applies the exact requested uniform factor to the whole HUD. The top-left anchor remains fixed when scale changes; a panel placed near a window edge can extend beyond that edge. The default background opacity remains 75%.

Join DonutSMP with its sidebar scoreboard visible. No key, account configuration, external request, or command is needed. Balance is checked approximately once per second on DonutSMP only. Check that the HUD matches the sidebar. Play normally: each observed increase adds to Revenue, each observed decrease adds to Spent, and Net Today is Revenue minus Spent.

The default tracking day runs **07:00 to 07:00 in your computer's local timezone**. Change hour and minute in F9 > Settings > Daily reset. The first detected balance in a new day is a baseline, not revenue. Changing the reset time closes the current partial day into history and waits for a new baseline; existing totals are never deleted. Dates identify the day on which the tracking period starts.

## What the figures mean

The five-line HUD shows DONUT PROFIT, Balance, Spent, Revenue and Net Today. Spent and Revenue are positive amounts; Net Today has an explicit plus/minus sign. These are observed scoreboard balance movements, not guaranteed profit or item transaction totals.

- Missing, malformed or ambiguous scoreboard data displays **Balance Not detected**. It never becomes a zero balance.
- Disconnecting, restarting, changing worlds/sidebar objectives, missing readings, or a gap exceeding five seconds breaks observation continuity. The next valid value establishes a fresh comparison baseline while keeping accumulated totals. Unseen changes across that gap are excluded.
- Very large valid changes are counted in full. There is no transaction amount cap.
- Repeated equal readings never add to totals. They extend a stored snapshot's timestamp range and observation count.
- Scoreboard values may be rounded (for example $371M). The mod knows exactly what that displayed number represents; it cannot recover hidden precision or changes that happen between one-second samples.
- Net equals Revenue minus Spent. After an observation gap it may differ from latest balance minus the original starting balance, because unseen movements are intentionally excluded.

## Local storage and upgrade

Settings stay in **config/donut-profit-tracker/config.json** inside your game profile. Existing supported HUD settings are retained. Obsolete settings, including the old credential property, are removed when valid settings are loaded and rewritten. No financial network code remains.

New scoreboard-only data is stored in **scoreboard-balances-<UUID>.json** in the same directory, separately per account. The previous API-era balances-<UUID>.json files and their histories are left untouched for reference; they are not imported into the new scoreboard-only totals because their source, daily boundary and gap rules differ. No existing historical data is deleted.

The ledger retains all completed-day summaries and the latest 10,000 baseline/changed-balance snapshot ranges. Currency uses BigDecimal throughout. Changed balances and completed periods are saved promptly on a background storage worker; duplicate snapshot timestamp updates flush at most every ten seconds and at normal shutdown. A sudden process/power failure can lose unflushed duplicate timestamps, not a new double-counted transaction. An on-screen error reports failed writes.

Corrupt JSON is copied to a timestamped .corrupt-* recovery file before safe defaults are used. Such legacy files may still contain old settings; they are never uploaded. Writes replace JSON through a temporary file with atomic replacement when supported.

## Verification

Run **gradlew.bat build** (or ./gradlew build). The existing Gradle wrapper is included. Unit tests run offline. See **BUILD-RESULTS.md** for the final test count and smoke-test results.

The optional **gradlew.bat runClient -Psmoke** starts a separate development client, tests actual Minecraft scoreboard objects, renders the HUD/screens with synthetic data, saves screenshots, then exits. It does not join a server. Its fixture code is excluded from the release JAR.

A live DonutSMP scoreboard has not been observed in this workspace. The reader supports labelled Balance/Money/Bal lines, common small-cap labels, split label/value lines, a unique standalone dollar amount, team prefixes/suffixes, display-name overrides, team-colored sidebars and formatted dollar values in the right-hand score column. Unknown layouts fail closed as Not detected. See docs/SCOREBOARD.md.


## Historical sidebar diagnostics
Temporary sidebar diagnostics are disabled unconditionally in this final release. docs/SIDEBAR-DEBUG-1.1.1.md is retained only as a historical development note. These are historical investigation notes; the confirmed team-prefix cause was fixed in 1.1.2.


The 1.1.2 patch fixes the confirmed team-prefix/hidden-owner issue; see docs/TEAM-PREFIX-FIX-1.1.2.md. Earlier diagnostic notes describe the preceding investigation.




## Final public release 1.1.0

The public version is intentionally 1.1.0, superseding the development-numbered builds.

Open F9 > Settings > Display > EDIT HUD POSITION (or Mod Menu Configure > Display). Left-click inside the real HUD and drag. The editor shows the HUD even when hidden, uses the existing scale exactly, and captures gameplay input. Save commits only the position immediately and returns to settings. Cancel or Escape discards the editor's pending movement. Reset Position previews the default (8,8); press Save to commit it. Other unsaved settings remain in the settings draft and still require its Save button.

Positions use the existing logical GUI coordinates and storage. Resizing the editor keeps the panel within the available area where it fits. Very large HUDs on small windows remain at the requested scale and may be partly clipped; they cannot be dragged completely off-screen. Outside the editor, the existing fixed-anchor scaling behavior remains unchanged.
