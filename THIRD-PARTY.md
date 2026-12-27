# Third-party components

Russian version: [THIRD-PARTY.ru.md](THIRD-PARTY.ru.md)

CheeseCosmetic is distributed under [GPL-3.0-only](LICENSE). The mod jar contains only the mod's own classes and metadata. It does not shade Gson, NeoForge, Mixin, JUnit or any other library. This page lists what is used at build time, test time or in the game, with licenses.

The data is current as of version 1.0.0. When dependencies in `build.gradle` or `gradle.properties` change, update this file.

## Runtime in the game

| Component | Version | License | How it is used |
| --- | --- | --- | --- |
| Minecraft | 1.21.1 | Proprietary, Mojang Synergies AB / Microsoft | Game classes, models, player renderer; not redistributed by this repository |
| NeoForge | 21.1.268 (built against `21.1.268`, requires `[21.1,)`) | LGPL-2.1-only | Mod loader, event bus, client events; not redistributed |
| Gson | provided by Minecraft | Apache-2.0 | JSON parsing for catalogs, models and config; not bundled in the mod jar |
| SpongePowered Mixin | provided by NeoForge / ModLauncher | MIT | Mixins are compiled into the mod classes; the Mixin runtime comes with the loader |

## Build

| Component | Version | License | How it is used |
| --- | --- | --- | --- |
| Gradle | 8.14.3 via wrapper | Apache-2.0 | Build tool |
| NeoForge ModDev Gradle plugin | 2.0.151 | LGPL-2.1-only | Minecraft artifacts, run configurations, mod metadata expansion |
| NeoForm Runtime | pulled by ModDev | LGPL-2.1-only | Decompiles and merges Minecraft for development |
| Foojay Resolver Convention plugin | 0.8.0 | Apache-2.0 | Java toolchain resolution in `settings.gradle` |
| OpenJDK / Temurin 21 | 21 | GPL-2.0-with-classpath-exception | JDK for compilation and tests |

## Tests only

| Component | Version | License | How it is used |
| --- | --- | --- | --- |
| JUnit Jupiter / Platform | 5.11.4 | EPL-2.0 | Unit tests |
| Gson | 2.11.0 | Apache-2.0 | Test classpath for parser tests |
| SLF4J API | 2.0.16 | MIT | Test logging facade |
| SLF4J NOP | 2.0.16 | MIT | Silent test logger |

None of the test dependencies end up in the release jar.

## Compatibility with GPL-3.0

We checked the direct components. No license incompatible with GPL-3.0 is used in the distributed jar:

- Apache-2.0, MIT and EPL-2.0 are permissive and compatible with GPL-3.0; EPL-2.0 is used only by test tooling and is not linked into the jar.
- LGPL-2.1-only components (NeoForge, ModDev, NeoForm Runtime) are used as separate libraries/tools under their own terms and are not part of the mod jar. GPL-3.0 allows combining with LGPL-2.1 code as long as the LGPL terms are respected; we do not modify or statically embed them.
- Minecraft is not distributed here. Players must own a copy of the game, and the mod interacts with it under Mojang's terms.

## Content from the API

Cosmetic models, textures, names and previews downloaded at runtime belong to Cheese Studio or their respective authors. They are not part of this repository or the mod jar and are covered by [TRADEMARK.md](TRADEMARK.md), not by the GPL.
