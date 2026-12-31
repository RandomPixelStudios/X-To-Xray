![title](https://cdn.modrinth.com/data/cached_images/049be141d08297f59c5db885b9842dfdb9abf063.png)

### Welcome to the official X To Xray GitHub repo!

Here you can:

1. Get the source code
2. Download the mod
3. Report issues
4. Help with development

### Info

X To Xray is a Fabric mod that lets you see ores, chests, spawners and other blocks through the ground, so you can gather resources much faster.
We (Random Pixel Studios) update the mod regularly.

Tutorials and trailers: https://www.youtube.com/@RandomPixelStudios

### Installation

Requirements:

- Minecraft 26.1.x to 26.4.x (one jar for all of them)
- [Fabric Loader](https://fabricmc.net/use/)
- [Fabric API](https://modrinth.com/mod/fabric-api) 0.145.1 or newer
- Java 25

Put the X To Xray jar and Fabric API into your `mods` folder.

### Usage

- Press **X** to switch Xray on or off (the key can be changed under Options → Controls → Key Binds → X To Xray).
- Settings: Pause menu → **X To Xray Settings**, or bind the key "Open X To Xray Settings" (unbound by default). All tools are in one list: Xray at the top, Bug Report at the bottom, each with a picture, an on/off button and a **Configure** button.
- Every tool has its own **profiles**: open Configure → **Profile** to create, copy, rename, delete or switch them. The profiles of Xray hold the whitelist, those of the other tools all their settings.
- **Xray**:
  - **Render Distance**: how far (in chunk sections) Xray hides blocks around you.
  - **Render While Moving**: when off, the normal world is shown while you move and Xray only while you stand still.
  - **Night Vision**: gives you night vision while Xray is on (a Night Vision potion you drank is never removed by the mod).
  - **Whitelist**: the blocks that stay visible. Type a block ID (e.g. `diamond_ore` or `create:zinc_ore`, Tab completes, Enter adds), click a slot to remove it.
  - **Show YouTube Messages**: the support message is shown at most once per game start; click **[hide]** in chat to turn it off.
- **19 more tools**. All are off by default.
  - **Made for mining**:
    - **Ore Compass**: a needle to the vein that is worth the way the most.
    - **Tunnel Planner**: a tunnel through the best veins nearby that avoids lava. You choose which ores it goes to.
    - **Vein Scanner**: the size of the vein you look at, and its drops with your tool.
    - **Depth Profile**: at which height the ores around you are.
    - **Mining Quests**: random tasks against the clock, with a streak.
    - **Missed Ores**: the ores you walked past.
  - **In the world**: Ore Finder, Storage Finder, Mob Radar, Item Finder and Lava Finder (through walls), Death Marker, Fullbright.
  - **Helpers**: Health Alert, Creeper Alert.
  - **HUD**: Info HUD, Mob Health, Inventory HUD, Mining Stats.
  - **Move & Scale HUD**: drag the HUD elements to any place, change their size with the mouse wheel, right-click to reset one.
  - All of these tools follow the same server rule as Xray (see below).
- The settings are stored in `config/xtoxray.json`.

### Servers

X To Xray is **not** a way to cheat on servers:

- In singleplayer Xray and all tools always work.
- On a server Xray and **all tools** only work when the **server also has X To Xray installed**. The mod checks this with a handshake when you join. If the server does not have it, Xray and the tools do nothing, even if they are switched on in the menu.
- Server owners who install X To Xray on their server therefore allow Xray and the tools for all players who have the mod.

**What does "server side" mean, and how do I install it?** The mod must also be on the server itself, not only in your game.

1. The server must run [Fabric](https://fabricmc.net/use/server/) (not Vanilla, Paper or Spigot).
2. Put the X To Xray jar and [Fabric API](https://modrinth.com/mod/fabric-api) into the `mods` folder of the server. It is the same jar as in your game.
3. Restart the server and join again.

If it is not your server, only its owner can install the mod.

### Compatibility

- **Sodium** (and Iris, which uses Sodium's renderer) is supported. If X To Xray cannot hook into your Sodium version, you get a message in chat with a link to report it.

### Building from source

```sh
./gradlew build
```

The mod jar is written to `build/libs/`. A JDK 25 is required.

### Plugins (planned)

A plugin system is planned but **not part of this version**. The screenshots in `screenshots/planned-plugins/` show the planned feature.

**Disclaimer:** Plugins will be created by third parties and are used at your own risk. Random Pixel Studios does not guarantee that any plugin is safe, correct or free of errors, even after review. To the extent permitted by law, Random Pixel Studios is not responsible for damage caused by plugins, including lost worlds, lost data or problems with your computer.
