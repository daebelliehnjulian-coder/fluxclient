# BaseScout (Fabric, MC 1.21.11)

Base-finding-only client mod. Scores every chunk the server sends by the player-built
block entities in it (chests, barrels, shulkers, furnaces, beds, beacons...). Chunks at or above
the threshold are reported in chat, shown in the GUI/HUD, and logged to `.minecraft/basescout/hits.csv`.

## Build
Needs JDK 21 and Gradle 9.x for Loom 1.14:

    gradle wrapper --gradle-version 9.2.1
    ./gradlew build          # jar in build/libs/

Versions are in `gradle.properties` - check fabricmc.net/develop if one fails to resolve.

## Use
- Right Shift: open the click GUI (drag headers, right-click header to collapse,
  left/right click rows to change values, click a possible base to copy its coords).
- B: toggle scanner.
- `/basescout gui | list | clear | reload | threshold <n> | server list/add/remove <host>`
- The scanner only runs on allowlisted hosts (default: localhost) or in singleplayer. Add your server with `/basescout server add <host>`.
- Config: `.minecraft/config/basescout.json`

## Notes
- Only sees chunks within render distance, and only block entities the server sends.
- Only use on servers that allow it (e.g. anarchy servers).

## Get the .jar without installing anything
1. Create a new GitHub repo and upload this folder's contents (keep `.github/`).
2. Open the repo's **Actions** tab -> the `build` run -> download the `basescout-jar` artifact.
3. Put the jar (plus Fabric API for 1.21.11) in `.minecraft/mods/`.
