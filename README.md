# Bot Fight Menu - VexBot addon (Minecraft 1.21.11, Fabric)

Type `/botfight` to open a menu of bots to fight. Each button spawns one or more
VexBot bots in front of you, kits them and sets them on you.

Needs on the server: Fabric Loader 0.19.3+, Fabric API, VexBot 3.x (1.21.11).
Players do NOT need it on their client. Also works in singleplayer.

## Build the jar

Option A - GitHub (no setup): create a free repo, upload everything in this
folder, open the "Actions" tab, wait for "build" to finish, download the
`botfightmenu-jar` artifact. Put the jar in `mods/` next to VexBot.

Option B - locally (Java 21 + Gradle): run `gradle build`; the jar is in `build/libs/`
(use the one without `-sources`).

If Gradle complains about a version, copy the current numbers for Minecraft
1.21.11 from https://fabricmc.net/develop into `gradle.properties` (and the Loom
version into `build.gradle`).

## Configure

First launch creates `config/botfightmenu.json`. Edit it, then `/botfight reload`.

- `bots[].kitId` - in game, run `/vexbot getkitid <kit>` and paste the result.
  Leave it empty and set `randomGear: true` to use VexBot's random gear.
- `difficulty` - easy / normal / hard / expert / professional / perfect.
  VexBot's difficulty preset is global, so it applies to all bots.
- `commands` - extra console commands, `%player%` = the player who clicked.
- `/botfight <id>` runs a preset directly, e.g. `/botfight veteran`.
