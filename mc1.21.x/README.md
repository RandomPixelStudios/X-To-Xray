# X To Xray for Minecraft 1.21 to 1.21.11

One source for all versions, one jar per group of versions. `./build-all.sh` writes them to `jars/`; `./gradlew build -Ptarget=1.21.4` builds only one.

- Requirements: JDK 21 or newer to build, Java 21 to play, Fabric Loader 0.16.10 or newer.
- What differs between the versions is switched with comments: `//#if >=1.21.9`, `//#else`, `//#endif`. Lines of the branch that is not used on 1.21.11 start with `//$ `. The groups and simple renames are in `build.gradle`.
- Game tests with the finished jar: `./gradlew prodClientTest -Ptarget=1.21.4`, with Sodium `-PsodiumJar=<file>`. Real servers: `XTOXRAY_SERVERS=25565:true,25566:false` (port and whether Xray must work).
