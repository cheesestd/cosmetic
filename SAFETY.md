# What CheeseCosmetic does on your machine

Russian version: [SAFETY.ru.md](SAFETY.ru.md)

CheeseCosmetic is a small client mod. It does not install anything, does not launch other programs and does not touch your worlds. This page lists everything it does outside the game window, so you can check it before dropping the jar into `mods`.

## Files

- Reads `config/cheesecosmetic.json` if it exists.
- Writes the cache to `config/cheesecosmetic/cache`: `catalog.json`, `catalog.etag`, `catalog.fetched`, `models/<id>.json`, `assets/<assetId>.bin` and `.sha`.
- In local dev mode it reads files from the folder you point it to (`demoCosmetics` or `EPOCH_COSMETICS_DIR`). In normal mode it never reads outside its cache.
- Does not touch saves, screenshots, options, resource packs or other mods' configs.
- Does not write logs to separate files; messages go to the normal `logs/latest.log`.

## Network

| Where | Why | Token |
| --- | --- | --- |
| API root (`https://api.cheesestd.xyz/v2` by default) | catalog, equipped outfits, models, asset envelopes | Bearer scoped token |
| CDN host allowed by the API root (`cdn.cheesestd.xyz`) | encrypted asset containers and model assets | No |
| Skin URL from your profile textures | downloading your and other players' skins to cut out pixels under masks | No |

- HTTPS only in normal play; plain HTTP is allowed only for localhost in a dev run.
- Redirects are disabled. The API host must be HTTPS and contain no user info, query or fragment.
- The CDN must be the API host, its parent domain or a subdomain. Other hosts are rejected.
- Skin URLs must be public HTTPS hosts; loopback, private networks, credentials in the URL and non-443 ports are rejected. Known Mojang HTTP texture hosts are upgraded to HTTPS.
- Limits: JSON 4 MiB, asset 8 MiB, skin 1 MiB; request timeout 15 s, connect timeout 5 s.
- The scoped token is never sent to the CDN or to skin hosts and is never printed to logs.

## What it does not do

- No auto-update, no background process after Minecraft exits, no launch hooks.
- No telemetry, analytics or crash reporting.
- No reading of other processes, browser data, password stores or files outside the paths above.
- No code loading from the network. Models and textures are parsed as data only.
- No changes to the server or to other players' clients; only your client draws cosmetics locally.

## If you use the launcher

The launcher starts the game with `EPOCH_COSMETICS_TOKEN` and `EPOCH_API_BASE`. The token is a scoped cosmetics token, not your account password or Minecraft session. It can only read cosmetics endpoints and expires after the period set by the server (30 days by default). You can clear it in the launcher or remove it from `config/cheesecosmetic.json`.

## What to check before installing a jar from elsewhere

- The file name should be `cheesecosmetic-neoforge-1.21.1-<version>.jar` and come from [Releases](https://github.com/cheesestd/cosmetic/releases/latest).
- The jar must contain `META-INF/neoforge.mods.toml` with `modId = "cheesecosmetic"`, author `siiam96` and `displayURL = "https://cheesestd.xyz"`.
- Official jars are not signed; GitHub release checksums and the source in this repository are the reference. Other builds may contain anything, including code that reads your token; do not use them.
