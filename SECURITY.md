# Security

Russian version: [SECURITY.ru.md](SECURITY.ru.md)

Thank you for taking the time to report a problem. CheeseCosmetic runs inside Minecraft, receives a scoped cosmetics token, downloads models and assets, decrypts them and draws them in the game. A bug in any of these places can expose an account token, run untrusted code or crash the client, so we handle such reports first.

## Where to report

**security@cheesestd.xyz**

Please do not open a public issue. Do not describe the vulnerability in a pull request, discussions or chats until it is fixed. A public description before the update is out gives a ready attack scenario against users who have an old build. Give us time to fix it and ship a release. After that we do not mind a publication, and we will credit you if you want that.

Copyright and DMCA notices are not security reports. Send them to [dmca@cheesestd.xyz](mailto:dmca@cheesestd.xyz); see [DMCA.md](DMCA.md).

What helps us understand faster:

- the mod version, Minecraft and NeoForge versions, and how the game was started;
- steps to reproduce, or a minimal proof of concept;
- the practical impact: what exactly the attacker gets;
- logs or files, if they are needed to understand the problem. Never send a real scoped token or account session.

## Timing

We give the first answer within **72 hours**. In it we confirm that we got your report and say whether we reproduced the problem. After that we keep you updated during the review and tell you when the fix is in a release.

## In scope

The mod itself: the code in this repository and official jars built from it:

- token handling: the scoped cosmetics token from env or config, its use in `Authorization`, log output, cache files and crash reports;
- network checks: API host allowlist, CDN host rules, redirects, timeouts, response size limits, no token on CDN requests;
- skin downloads: `SkinUrls` host and scheme checks, size limit, no redirects, no credentials, local-only files;
- asset decryption: HKDF, AES-256-GCM, AAD, container parsing, checksum checks, cache poisoning through `config/cheesecosmetic/cache`;
- local mode: `loc:` path handling and path traversal through `catalog.json`, `equipped.json`, model ids or asset ids;
- parsing of untrusted catalogs, models, animations and PNG files: crashes, hangs, memory blowups, exceptions that escape into the render thread;
- mixins and render code: conflicts that break the game or leak data from other players;
- the release jar and the build scripts: injected files, wrong mod metadata, broken dependency metadata.

## Out of scope

- Our servers and services: `api.cheesestd.xyz`, `auth.cheesestd.xyz`, `cdn.cheesestd.xyz`, `k7.cheesestd.xyz`, `cheesestd.xyz`, their sites and panels. Testing them is not agreed at this address. Report problems in them to the same address, but in a separate message and without active scanning.
- Vulnerabilities in Minecraft, NeoForge, Java, Gson, the launcher, other mods or the Epoch server plugin.
- Server-side access rules: the mod intentionally cannot render a paid or staff-only cosmetic that the server refuses to give to the current account.
- Cheating, cape or cosmetic spoofing through modified local files, or modifying your own client.
- Reports from automatic scanners and linters without confirmed exploitation: a list of "vulnerable" dependencies, scores without a working scenario, antivirus detections on an unsigned jar.
- Scenarios where the attacker already has administrator rights or access to the user's account and machine.
- A missing protection that we never promised. For example, cache files under `config/cheesecosmetic/cache` are not encrypted at rest and can be read by anyone who can already read the game folder.

## Supported versions

Fixes ship only in the latest release. Check the version in the mod list or in the jar name before sending a report.

| Version | Support |
| --- | --- |
| 1.0.x | Supported |
| older / renamed forks | Not supported |

## Safe harbor

We will not pursue legal action or ask a platform to ban you for good-faith research on this repository that follows this policy, avoids privacy violations, avoids destroying data and gives us reasonable time to fix the issue before publication. If a third party takes action against you for such research, we will say publicly that the work followed this policy.

## What we do with your report

We confirm receipt, reproduce the issue, prepare a fix and a release, and credit the reporter in the release notes unless they prefer to stay anonymous. Please do not include third-party personal data in your report.
