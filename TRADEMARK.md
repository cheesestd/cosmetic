# CheeseCosmetic trademarks and brand

Russian version: [TRADEMARK.ru.md](TRADEMARK.ru.md)

The source code of CheeseCosmetic is distributed under the **GPL-3.0-only** license (the file [LICENSE](LICENSE)). This license **does not cover the brand**. Copyright and trademark rights are different things, and the GPL grants rights to the code only.

CheeseCosmetic is part of the Cheese Studio / Epoch project. The name and marks of Millida and other third parties belong to their owners and are not covered by the CheeseCosmetic brand or by the GPL. Do not use them as the name or visual identity of your own builds.

## What the GPL does not cover

The following materials remain the property of Cheese Studio. The code license does not grant rights to them:

- the names **"CheeseCosmetic"**, **"Epoch"**, **"Epoch Launcher"**, **"Cheese Studio"** and any word or graphic marks confusingly similar to them;
- the domain names and the design of Cheese Studio sites and services (`cheesestd.xyz` and its subdomains);
- cosmetic catalogs, models, textures, names, descriptions, previews and other content served by the Epoch API or CDN;
- release notes, screenshots and documentation design, unless they are needed to exercise GPL rights to the code.

These names and services are part of the official product. Having the code in this repository does not give you the right to present a derived build as an official CheeseCosmetic or Epoch release.

## Requirements for forks

If you fork the project and distribute your own builds, you can use and modify the code under the terms of GPL-3.0. But you must also do this:

1. **Change the name.** Your product must not be called "CheeseCosmetic", "Epoch" or anything similar. This applies to the mod name, `modId`, the `mods.toml` metadata, the jar name, the window title of any UI you add and the names in the catalog or launcher entries.
2. **Replace the brand metadata.** Change `authors`, `displayURL`, `issueTrackerURL` and the package name if you publish under your own identity. Do not claim affiliation with Cheese Studio or siiam96.
3. **Do not claim affiliation.** You must not say or hint that your build was released by Cheese Studio, approved by Cheese Studio, supported by Cheese Studio or is "official". A phrase like "a fork of the CheeseCosmetic project" is fine — it is a statement of fact about where the code comes from, and we do not object to it. But "CheeseCosmetic Plus" or the Cheese Studio marks on a download page is not fine.
4. **Use your own endpoints and keys.** Do not point unofficial builds at `api.cheesestd.xyz`, `cdn.cheesestd.xyz` or other Cheese Studio services, and do not use Epoch tokens or asset envelopes from them. Run your own API or use local mode. Requests to the Cheese Studio infrastructure from unofficial builds may be blocked on our side without notice.
5. **Keep the license notices.** The files `LICENSE`, `NOTICE`, `THIRD-PARTY.md` and this file must stay in your fork (the text of `TRADEMARK.md` describes our marks, not yours; you can add a section of your own). Keep the Minecraft disclaimer as well.

## Minecraft

Minecraft is a trademark of Mojang Synergies AB / Microsoft. This project is not affiliated with, endorsed by or sponsored by Mojang or Microsoft. All rights to the game belong to their owners.
