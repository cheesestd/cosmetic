<p align="center">
  <a href="https://github.com/cheesestd/cosmetic/releases/latest"><img src="https://img.shields.io/github/v/release/cheesestd/cosmetic?label=version&color=E0A526" alt="Latest version"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0-555" alt="License GPL-3.0"></a>
  <img src="https://img.shields.io/badge/Minecraft-1.21.1-62B47A" alt="Minecraft 1.21.1">
  <img src="https://img.shields.io/badge/NeoForge-21.1%2B-EA7A1F" alt="NeoForge 21.1+">
</p>

*English | Russian version: [README.ru.md](README.ru.md)*

CheeseCosmetic is a client-side Minecraft mod for **1.21.1 / NeoForge 21.1+ / Java 21**. It draws the cosmetics you picked in the launcher on your character, in third person and F5, and on other players around you. There is no wardrobe screen in the game: the outfit comes from the Epoch cosmetics API, or from a local folder in dev mode.

- Mod id: `cheesecosmetic`
- Author: [siiam96](https://t.me/siiam96)
- Website: [cheesestd.xyz](https://cheesestd.xyz)
- Source: [github.com/cheesestd/cosmetic](https://github.com/cheesestd/cosmetic)

## Install

1. Install Minecraft 1.21.1 with NeoForge 21.1 or newer and Java 21.
2. Download `cheesecosmetic-neoforge-1.21.1-<version>.jar` from [Releases](https://github.com/cheesestd/cosmetic/releases/latest) and put it into the `mods` folder of your profile.
3. Sign in through the Epoch launcher so it passes `EPOCH_COSMETICS_TOKEN` and `EPOCH_API_BASE` to the game, or put the scoped cosmetics token into `config/cheesecosmetic.json`.

The mod is client-only. It does not need to be installed on the server. Worlds and vanilla clients are not changed.

> The launcher integration is still being rolled out. If your launcher build does not install CheeseCosmetic or pass the token yet, copy the jar into `mods` by hand and set the token in the config file.

Without a token the mod stays idle: no worker threads, no requests, one warning in the log. A bad or expired token (HTTP 401) disables cosmetics for the current session; restart the game after refreshing it.

## What you get

- Outfits from the API on your player and on other players within 64 blocks.
- Bedrock geometry (`.json` models), PNG textures, emissive layers, atlas strips, keyframe or Molang animations and cosmetic particles.
- Capes without a ready texture: the mod builds a 64×32 texture from the preview.
- Kill effects and auras from the launcher — all 25 kill styles and 11 auras.
- Variants: the worn variant is used when it exists, otherwise the default one (`white` / `default` / `normal` / `classic` / `base` / `light`, or the first variant).
- Skin masks: covered skin pixels are cut out of the skin texture, fully covered parts are hidden, and masks follow the wide or slim model and the item side.
- `hides` rules between cosmetics, `hidesHelmet`, `hidesArmor` (`HEAD`, `CHEST`, `ARMS`, `LEGS`, `FEET` or `true`) and hiding the vanilla cape and elytra for cape-slot items.
- Slim and wide skins, skins with custom URLs and legacy 64x32 skins.
- Cache under `config/cheesecosmetic/cache`: catalog with ETag, models and decrypted assets. The stale catalog is used when the API is down.

## What is not in the mod

- Emotes, emoticons and duo animations.
- In-game wardrobe, purchases, currency, HUD.
- First-person hand decorations: the layer is drawn only in the world player renderer, so your hand in first person stays vanilla.
- Cosmetics on non-player entities and on players outside the tracking radius.

Slots `EFFECT`, `AURA`, `PET` and `EMOTE` are drawn only when the catalog item has a regular model and texture, just like any other slot. Entries without a model or texture are skipped.

## Configuration

`config/cheesecosmetic.json` is optional. Environment variables take priority.

| Variable | What it does |
| --- | --- |
| `EPOCH_COSMETICS_TOKEN` | Scoped cosmetics token, 32 to 256 hex characters. Set by the launcher. |
| `EPOCH_API_BASE` | API root, `https://api.cheesestd.xyz/v2` by default. |
| `EPOCH_COSMETICS_DIR` | Local asset folder. Turns on local mode. |

The same variables are accepted with `CHEESECOSMETIC_` names: `CHEESECOSMETIC_TOKEN`, `CHEESECOSMETIC_API_BASE`, `CHEESECOSMETIC_DIR`. If both names are set, the `CHEESECOSMETIC_*` one wins.

```json
{
  "enabled": true,
  "apiRoot": "https://api.cheesestd.xyz/v2",
  "token": "",
  "cosmeticCacheMinutes": 60,
  "demoCosmetics": false,
  "demoEquippedFile": ""
}
```

| Key | Default | What it does |
| --- | --- | --- |
| `enabled` | `true` | `false` turns the mod off completely. |
| `apiRoot` | `https://api.cheesestd.xyz/v2` | API root, must be HTTPS. HTTP is allowed only for localhost in dev runs. |
| `token` | `""` | Scoped token, used when the env variable is not set. |
| `cosmeticCacheMinutes` | `60` | Catalog cache lifetime. |
| `demoCosmetics` | `false` | `true` for the demo outfit, or a path string to a local asset folder. |
| `demoEquippedFile` | `""` | Path to an `equipped.json` for local mode. |

## Dev mode without the backend

You can run the mod against the asset folder from the launcher:

1. Set `"demoCosmetics": "D:/launcher/cosmetic-source/assets/epoch"` in `config/cheesecosmetic.json`, or set `EPOCH_COSMETICS_DIR` to that folder. `"demoCosmetics": true` also looks for `dev-bundle`, `cosmetic-source/assets/epoch` and `../launcher/cosmetic-source/assets/epoch` near the game folder.
2. Optionally create `equipped.json` in that folder or point `demoEquippedFile` to it:

```json
{
  "players": {
    "11111111-2222-3333-4444-555555555555": [
      {"id": "KING_CROWN", "slot": "HAT", "variant": "gold"},
      {"id": "ANGEL_WINGS", "slot": "WINGS", "variant": null},
      {"id": "FIRE_SWORD", "slot": "BACK", "variant": null},
      {"id": "ASTRAL_MAGIC", "slot": "EFFECT", "variant": null}
    ]
  }
}
```

The UUID is your player UUID with or without dashes. Without `equipped.json`, `demoCosmetics` wears the demo set: `KING_CROWN`, `ANGEL_WINGS`, `FIRE_SWORD`, `ASTRAL_MAGIC`.

Local mode reads the `cosmetic-source` layout directly: `catalog.json`, `cosmetics/models/<model>.json`, `cosmetics/textures/<ID>[_<variant>].png`, `emissive/<ID>[_<variant>].png`, `masks/<ID>_<key>.png`. The bundle layout (`models/<model>.json`, `assets/<assetId>`) is supported too. In local mode, paths starting with `loc:` are resolved inside the asset folder; `..` and absolute paths are rejected.

## If something does not work

- Check `logs/latest.log` for `cheesecosmetic:` lines.
- `cosmetics disabled for this session` means the token is missing, has a bad format or was rejected with 401.
- `catalog response contained no usable items` means the API returned an empty catalog. The mod has nothing to draw until the server database has visible cosmetics; the live `/cosmetics/catalog` endpoint currently returns `{"items":[]}` until the catalog is imported on the server.
- Empty catalog entries or `failed to load` for a model mean the item is skipped; after three failures a model is skipped for the rest of the session.
- If your own skin is not cut under a mask, the skin texture URL could not be downloaded. The log line starts with `skin <id> could not be loaded`.

## For developers

Java 21, Gradle wrapper, NeoForge ModDev. Main code lives in `src/main/java/dev/cheesecosmetic`.

- [How to build](BUILDING.md)
- [Architecture](ARCHITECTURE.md)
- [Contributing](CONTRIBUTING.md)
- [Security](SECURITY.md)
- [What the mod does on your machine](SAFETY.md)
- [Third-party components](THIRD-PARTY.md)
- [Name and brand](TRADEMARK.md)

## License

CheeseCosmetic is free software under [GPL-3.0-only](LICENSE). See [NOTICE](NOTICE) and [TRADEMARK.md](TRADEMARK.md). Minecraft is a trademark of Mojang Synergies AB / Microsoft. This project is not affiliated with, endorsed by or sponsored by Mojang or Microsoft.

Copyright and DMCA notices: [dmca@cheesestd.xyz](mailto:dmca@cheesestd.xyz). See [DMCA.md](DMCA.md).
