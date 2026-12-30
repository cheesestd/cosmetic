# How to build CheeseCosmetic yourself

Russian version: [BUILDING.ru.md](BUILDING.ru.md)

The mod builds on Windows, Linux and macOS with Java 21. The Gradle wrapper downloads Gradle 8.14.3 and NeoForge ModDev, so the first build takes a few minutes and later builds are incremental.

## 1. Install the tools

- **JDK 21** (Temurin, Microsoft Build of OpenJDK, Zulu or any other Java 21 works). `JAVA_HOME` must point to it.
- Git.
- No separate Gradle install: use `gradlew.bat` on Windows or `./gradlew` on Linux and macOS.

Check:

```powershell
java -version
```

## 2. Build and test

```powershell
cd D:\cosmetic-mod
.\gradlew.bat build        # jar, sources jar and tests
.\gradlew.bat test         # unit tests only
```

On Linux and macOS use `./gradlew build` and `./gradlew test`.

Result:

| What | Where |
| --- | --- |
| Mod jar | `build/libs/cheesecosmetic-neoforge-1.21.1-<version>.jar` |
| Sources jar | `build/libs/cheesecosmetic-neoforge-1.21.1-<version>-sources.jar` |
| Test report | `build/reports/tests/test/index.html` |

The version comes from `mod_version` in `gradle.properties`. At the moment of writing it is `1.0.5`.

## 3. Run the dev client

```powershell
.\gradlew.bat runClient
```

The first launch creates a `run` folder next to the project. Put a config into `run/config/cheesecosmetic.json` to test without the launcher.

Local assets from the launcher checkout:

```json
{
  "enabled": true,
  "demoCosmetics": "D:/launcher/cosmetic-source/assets/epoch"
}
```

Or through env variables in PowerShell:

```powershell
$env:EPOCH_COSMETICS_DIR = "D:/launcher/cosmetic-source/assets/epoch"
.\gradlew.bat runClient
```

Demo mode needs no token. Join a singleplayer world, and after a second the client log gets:

```
cheesecosmetic: local dev mode, assets from ...\cosmetic-source\assets\epoch
cheesecosmetic: local catalog loaded (N items) from ...
```

The demo outfit is `KING_CROWN`, `ANGEL_WINGS`, `FIRE_SWORD` and `ASTRAL_MAGIC`. To test a specific set, add `equipped.json` next to `catalog.json` or point `demoEquippedFile` to it; see [README.md](README.md#dev-mode-without-the-backend).

To test the real API locally, set `EPOCH_COSMETICS_TOKEN` to a scoped token from your Epoch account and leave demo mode off.

## 4. Check against real assets

`RealAssetsSmokeTest` runs automatically when `D:/launcher/cosmetic-source/assets/epoch` exists and is skipped otherwise. It parses every model, builds the rigs and converts the real catalog. Keep the folder path as is if you have the launcher checkout; the test only reads it.

## 5. Release

1. Update `mod_version` in `gradle.properties`, `VERSION` in `CheeseCosmetic.java` and `UserAgent.VALUE`, plus the version mentioned in the docs.
2. Run `.\gradlew.bat clean build`.
3. Check that the jar contains `META-INF/neoforge.mods.toml`, `cheesecosmetic.mixins.json` and `dev/cheesecosmetic/`.
4. Tag the commit (`v<version>`) and push it.
5. Create a GitHub release for the tag and attach `build/libs/cheesecosmetic-neoforge-1.21.1-<version>.jar`.

The jar is not signed. Do not upload `-sources.jar` as the mod.

## 6. Use it in a normal profile

Copy `cheesecosmetic-neoforge-1.21.1-<version>.jar` into the `mods` folder of a Minecraft 1.21.1 NeoForge 21.1+ profile. Do not rename the jar; NeoForge reads the metadata inside it anyway, but the launcher and update tools expect the release name.

## Common problems

- **`Unsupported class file major version` or toolchain error** — Gradle is not running on Java 21. Set `JAVA_HOME`.
- **NeoForge artifact download fails** — check access to `maven.neoforged.net`; the artifacts are cached in `~/.gradle/caches` after the first successful build.
- **Client starts but nothing renders** — check `run/logs/latest.log` for `cheesecosmetic:` lines; most often the token is missing, the catalog is empty or the game is in demo mode without a valid local folder.
- **Mixin apply error after changing Minecraft or mappings** — targets are pinned to 1.21.1 signatures; update the mixin descriptors in `src/main/java/dev/cheesecosmetic/mixin`.
