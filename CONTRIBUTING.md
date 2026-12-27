# How to contribute

Russian version: [CONTRIBUTING.ru.md](CONTRIBUTING.ru.md)

CheeseCosmetic is a client-side Minecraft 1.21.1 NeoForge mod. It reads a cosmetic catalog and equipped outfits from the Epoch API and renders them on players. The catalog format and the asset encryption are shared with the launcher and the server, so changes in `data/`, `model/` and `net/` must keep the same input and output.

Thanks for wanting to help. Below is what you need to build the mod, the rules for changes and what to run before a pull request.

## What to install

- JDK 21 and Git.
- The repository has a Gradle wrapper; do not add a separate Gradle.
- An IDE with Java 21 support is optional. NeoForge ModDev can generate run configurations with `./gradlew idea` or `./gradlew eclipse`; for VS Code the Gradle extension is enough.

## Run and test

```powershell
.\gradlew.bat test
.\gradlew.bat runClient
```

For local rendering without the backend, put this into `run/config/cheesecosmetic.json`:

```json
{
  "enabled": true,
  "demoCosmetics": "D:/launcher/cosmetic-source/assets/epoch"
}
```

See [BUILDING.md](BUILDING.md) for details and [ARCHITECTURE.md](ARCHITECTURE.md) for how the pieces fit together.

## What to run before a pull request

```powershell
.\gradlew.bat test
.\gradlew.bat build
```

If you changed rendering, mixins or skin masks, also start `runClient`, join a world in local mode and check `run/logs/latest.log` for mixin errors and `cheesecosmetic:` warnings. A test that only compiles is not enough for render code.

## Code rules

- Java 21, four spaces, no wildcard imports unless the file already uses them.
- No new runtime dependencies without a reason; the mod is downloaded by players and should stay small.
- Keep changes in the existing packages. Pure parsing and math belong in `data`, `model` or `net` so they can be tested without the game.
- Comments: only short notes about a non-obvious decision. Do not paste generated explanations, do not leave commented-out code, do not add a comment that repeats the next line.
- Keep log messages in the form `cheesecosmetic: ...`. Never log tokens, Authorization headers, asset keys or full personal skin URLs.
- Network code goes through `HttpTransport` or `SkinUrls`; do not open extra HTTP clients without timeouts, size limits and host checks.
- UI text, if it ever appears in game, follows the language files. For now the mod has no in-game UI.
- Preserve the env variable names used by the launcher: `EPOCH_COSMETICS_TOKEN`, `EPOCH_API_BASE`, `EPOCH_COSMETICS_DIR`.

## Commits and pull requests

- One change per commit. Messages in English, short, in the style `fix: ...`, `feat: ...`, `docs: ...`. Mention the player-visible result, not the files touched.
- Rebase on `main` before opening a PR.
- In the PR description write what changed for players and how you checked it. Attach a log fragment or a screenshot for render changes. Do not attach tokens or account data.
- Do not bump the version in a feature PR; the maintainer does it in the release commit.

## Reporting bugs

Open an issue with:

- mod version, Minecraft and NeoForge versions;
- whether you use the launcher, a manual jar or local mode;
- relevant `cheesecosmetic:` lines from `logs/latest.log` (remove the token if it somehow got there);
- what you expected to see and what you saw.

Security problems go to **security@cheesestd.xyz**, not to the public issue tracker; see [SECURITY.md](SECURITY.md).

## License

By sending a pull request you agree that your contribution is distributed under [GPL-3.0-only](LICENSE), the same license as the project.
