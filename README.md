# PIXY Death Body

A client-side Fabric mod for **Minecraft Java 1.21.11**. When a player dies, a blocky body wearing **their own skin** falls and stays where they died.

![Pose preview](docs/pose_preview.png)

## Build status (read first)

**This package contains no compiled JAR.** The environment it was written in could not download Minecraft or Fabric, so `gradle build` has not succeeded and nothing has been tested in game.

| Checked | Result |
|---|---|
| Config, saving, lifetime, duplicate protection, pose geometry | Compiled and run: 681 checks passed |
| Minecraft class and method names | Looked up in Fabric's 1.21.11 mappings and docs |
| Compile against Minecraft | **Not done** |
| In-game test | **Not done** |

Treat the first build as the real compile test. If it fails, send back the full error text.

## Get the JAR

### Option A: on your PC
1. Install **JDK 21** (for example from adoptium.net).
2. Extract this ZIP.
3. Windows: double-click `BUILD_ON_WINDOWS.bat`. macOS/Linux: `./gradlew build`.
4. The first build needs internet and takes several minutes.
5. Your mod is `build/libs/pixy-death-body-1.0.0.jar` (not the `-sources` one).

### Option B: on GitHub, nothing to install
1. Create a repository and upload the contents of the `PIXY_Death_Body_Mod` folder, including the hidden `.github` folder.
2. Open the **Actions** tab and let **build** run.
3. Download the `pixy-death-body-jar` artifact.

## Install
1. Install [Fabric Loader](https://fabricmc.net/use/) 0.18.0 or newer for 1.21.11.
2. Put **Fabric API** for 1.21.11 and `pixy-death-body-1.0.0.jar` in your `mods` folder.
3. Launch the Fabric 1.21.11 profile.

## Playing with a friend

| Situation | Who needs the mod | Which deaths make bodies |
|---|---|---|
| Your world (single player or opened to LAN) | You | Every player, at any distance |
| Your friend also wants to see bodies | Your friend too | Only players near enough to be loaded on their screen |
| Someone else's server | Whoever wants to see them | Only players near enough to be loaded on your screen |

* Bodies are drawn on your screen only. They are not entities: you cannot hit or loot them, and they do not change the world.
* For recording from your own PC, only you need the mod. "Open to LAN" works between computers on the same network; over the internet you need a tunnel or VPN of your choice.
* A client cannot know about a death it was never sent. On other people's servers, seeing every death would need a server-side companion.

## Commands

| Command | Effect |
|---|---|
| `/pixybody status` | Show settings and body count |
| `/pixybody test` | Place a body of yourself without dying (camera setup) |
| `/pixybody clear` | Remove all bodies in this world |
| `/pixybody enabled true\|false` | Turn body spawning on or off |
| `/pixybody parts true\|false` | Spread-out separate parts, or one rigid body (new bodies) |
| `/pixybody persist true\|false` | Save bodies between sessions |
| `/pixybody shadows true\|false` | Soft shadow under bodies |
| `/pixybody lifetime <seconds>` | 0 means forever |
| `/pixybody max <count>` | Oldest are removed past this (1 to 500) |
| `/pixybody reload` | Re-read the config file |

## Config: `config/pixydeathbody.json`

| Key | Default | Meaning |
|---|---|---|
| `spawnBodies` | true | Master switch |
| `separateParts` | true | Natural spread pose with individually grounded parts |
| `persistBodies` | true | Save and restore bodies |
| `bodyLifetimeSeconds` | 600 | Play time before removal, 0 = never |
| `maxBodies` | 50 | Cleanup limit |
| `snapToGround` | true | Rest the body on the ground below the death position |
| `shadows` | true | Soft shadow |
| `hideVanillaDeathAnimation` | true | Hide the other player's vanilla falling corpse so you don't see two |
| `renderDistanceBlocks` | 96 | Draw distance |
| `collapseTicks` | 14 | Fall animation length, 0 = instant |

Saved bodies: `<world folder>/pixydeathbody_bodies.json` for your own worlds, `config/pixydeathbody/<address>.json` for servers.

## Known limits
* Armour, capes and held items are not drawn on bodies. Armour may show briefly during the vanilla death moment.
* The body keeps the exact death X/Z. On slopes and stairs it lies level and may clip into a step or overhang an edge.
* Deaths in unloaded areas or another dimension keep the exact death height (no ground snapping).
* Skins are Mojang's. Accounts without one (offline mode) get the same default skin the game shows for them. Skin-changer mods that only change the picture locally may not carry over after a restart.

## Test checklist after your first build
1. `/pixybody test`: body appears in your skin.
2. `/kill`, respawn: one body remains.
3. Friend with the slim (Alex) model dies: correct arms and skin.
4. Save and quit, reopen: bodies return.
5. `/pixybody clear`: all gone.

## Source layout
* `core/`: plain Java with no Minecraft imports (mesh, pose, storage, config, detection state).
* `client/`: Fabric glue (events, skins, rendering, commands). A future server version can reuse `core/` and send `BodyRecord` data to clients.

Run the core checks: compile `core/` and `src/test/java` with Gson on the classpath, then `java -ea com.pixy.deathbody.CoreCheck`.
