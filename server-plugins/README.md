# X To Xray: server side for Paper, Spigot, Folia and Sponge

Install one of these plugins if your server does not run Fabric. As on a Fabric server, X To Xray then works for all players who have the mod (2027.1). Players without the mod can join as usual.

| Server | Jar | Folder on the server |
| --- | --- | --- |
| Paper, Purpur, Folia, Spigot (Bukkit) | `xtoxray-server-paper-spigot-purpur-folia-2027.1.jar` | `plugins` |
| SpongeVanilla (API 19 to 22) | `xtoxray-server-sponge-2027.1.jar` | `mods` |

- Paper, Purpur, Folia and Spigot: Minecraft 1.21 to 26.4.x, Java 21 or newer. Sponge: Minecraft 26.1.x to 26.4.x, Java 25.
- There is nothing to configure. Restart the server after installing; do not use `/reload`.
- The 2027.1 client runs on Minecraft 1.21 to 1.21.11 and 26.1.x to 26.4.x. Players normally join with the version of the server; for newer clients on an older server you need ViaVersion as usual.
- Behind a proxy (Velocity, BungeeCord) the question of the server may not reach the client. Xray then stays off.

## Building

```sh
./gradlew build
```

The jars are written to `bukkit/build/libs/` and `sponge/build/libs/`. A JDK 25 is required.

## How it works

At login the server sends the login query `xtoxray:handshake` with the protocol version (an int, currently 1). The client mod switches itself on for this server and answers with its own version. This must stay the same as `HandshakeNetworking` in the client mod.

- **Sponge** has an API for login queries.
- **Bukkit** has none, so `LoginHandshake` writes the packet directly into the connection. It finds the connection with Paper's `ChannelInitializeListener`, or on Spigot at the pre-login event. This uses server internals, so test it with every new Minecraft version.
