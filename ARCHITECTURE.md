# How CheeseCosmetic is built

Russian version: [ARCHITECTURE.ru.md](ARCHITECTURE.ru.md)

This document is for people who change the mod. It describes what is actually in the repository: the package layout, network and encryption, the render path, the thread model and the limits.

## Stack

- Minecraft 1.21.1, NeoForge 21.1+ (built and checked against 21.1.268), Java 21.
- NeoForge ModDev 2.0.151, no MixinExtras and no other runtime dependencies.
- Gson comes from Minecraft; the mod does not bundle it.
- Client only: one `@Mod` entry point, two `@EventBusSubscriber` classes, six mixins.

```
src/main/java/dev/cheesecosmetic
  CheeseCosmetic.java          @Mod entry point, mod id, version
  CheeseCosmeticConfig.java    config file, env variables, local mode resolution
  Log.java                     logger "cheesecosmetic" and warnOnce
  data/                        CatalogItem, CosmeticCatalog, CosmeticSet, CatalogParser
  model/                       Geometry, Rig, Cover, Animation, Molang, Atlas, Pixels
  net/                         HttpTransport, ApiClient, Epa, Envelope, ApiException, SkinUrls, UserAgent
  client/                      CosmeticClient, CosmeticService, AssetLoader, LocalDev,
                               ModelRepository, TextureRepository, MaskRepository,
                               SkinMaskService
  render/                      CosmeticRenderLayer, CosmeticPainter, RenderHides
  mixin/                       PlayerModelMixin, HumanoidArmorLayerMixin, CustomHeadLayerMixin,
                               CapeLayerMixin, ElytraLayerMixin, PlayerRendererMixin
src/main/resources
  META-INF/neoforge.mods.toml  mod metadata and dependencies
  cheesecosmetic.mixins.json   client mixin list
```

The `data`, `model` and `net` packages have no Minecraft client classes in their main logic, so they can be unit tested on a plain JVM. `client`, `render` and `mixin` need the game.

## Startup and session

1. `ClientModEvents.onClientSetup` queues `CosmeticClient.init()` on the main thread.
2. `init` reads `config/cheesecosmetic.json`, resolves env variables, picks the initial state and creates the repositories once.
3. States: `DISABLED` (config off, no token, bad token format or invalid API root), `ACTIVE` (remote API or local mode), `REJECTED` (HTTP 401 during the session).
4. `ClientPlayerNetworkEvent.LoggingIn` starts the single worker thread. `LoggingOut` stops it, drops outfits and releases textures and masks.
5. `ClientTickEvent.Post` calls `CosmeticClient.onClientTick`. It detects login and dimension changes, sends immediate polls and calls `CosmeticService.tick`.
6. While the state is not `ACTIVE` there is no worker thread and no network traffic.

Env variables keep the launcher names `EPOCH_COSMETICS_TOKEN`, `EPOCH_API_BASE`, `EPOCH_COSMETICS_DIR`; `CHEESECOSMETIC_TOKEN`, `CHEESECOSMETIC_API_BASE`, `CHEESECOSMETIC_DIR` are aliases and win if both are set. The launcher contract is intentionally unchanged.

## Network

Default root: `https://api.cheesestd.xyz/v2`.

| Request | Auth | Response |
| --- | --- | --- |
| `GET /cosmetics/catalog?lang=<lang>` | Bearer scoped token | `{items:[...]}`, `ETag` / `304` |
| `POST /cosmetics/equipped` `{"players":[uuid,...]}` | Bearer scoped token | `{players:{uuid:[{id,slot,variant}]}}` |
| `GET /cosmetics/models/<modelId>` | Bearer scoped token | `{geometry, geometrySlim, animations}` |
| `GET /cosmetics/assets/<assetId>/envelope` | Bearer scoped token | envelope with URL, hashes and wrapped data key |
| `GET <envelope.url>` on CDN | none | binary EPCA container |

`HttpTransport` rules:

- HTTPS only in production; plain HTTP is allowed only for localhost when the game runs outside production (`!FMLEnvironment.production`).
- No redirects, no user info in URLs, no query or fragment in the API root.
- Max response sizes: JSON 4 MiB, asset 8 MiB. Connect timeout 5 s, request timeout 15 s.
- The bearer token is sent only to the API host. CDN requests never carry it.
- CDN URLs must be HTTPS, public, on the API host, its parent domain or a subdomain of it. `cdn.cheesestd.xyz` passes for `api.cheesestd.xyz`.
- User-Agent: `CheeseCosmetic/1.0.0 MC/1.21.1 NeoForge/21.1.268`.

Why the catalog sends the token: staff accounts get staff-only items in the catalog, and the server returns the staff view only when a staff token is present. Regular accounts get the same public list as before.

HTTP status handling:

- `401` on any request switches the session to `REJECTED`: cosmetics stop, caches are released on the next tick.
- `403` is a per-item answer in normal operation: the server grants asset envelopes only for items the viewer can wear. A paid cosmetic on another player, or a staff-only item, gives 403 for that model or texture. The model repository tries the encrypted `modelAsset` path, then counts a failure; after three failures the model is skipped for the session. The session stays alive.
- Network errors back off 5, 10, 20, 40, 60 seconds.

## Asset encryption (EPCA v1)

1. `HKDF-SHA256(ikm = token UTF-8, salt = wrapSalt, info = wrapInfo) -> 32-byte session key`.
2. `AES-256-GCM` decrypt `wrappedKey` (base64) with `wrapNonce` (hex, 12 bytes) and AAD = lowercase asset id. Result is the 32-byte data key.
3. Container: `EPCA` + version byte 1 + 3 reserved bytes = 8-byte header, 12-byte nonce, ciphertext, 16-byte tag. Decrypt with the data key and AAD = the 8-byte header.
4. `SHA-256(plain)` must equal `envelope.sha256`.

`AssetLoader` checks decrypted size again, keeps bytes in a 96-entry LRU and writes them to `config/cheesecosmetic/cache/assets/<assetId>.bin` with a `.sha` side file. Corrupted cache files are deleted. Models are cached separately in `config/cheesecosmetic/cache/models/<id>.json`.

## Catalog and outfits

- `CatalogParser` accepts API items (`modelAsset`, `textureAsset`, `glowAsset` / `emissiveAsset`, `maskAssets`, `hides`, `hidesHelmet`, `hidesArmor`, `variants`, `side`, `baseId`, `development`) and Millida-style items for local mode.
- `CosmeticSet` keeps one item per slot; the last valid item wins; max 64 items.
- `equipped` is polled for yourself every 5 s and for nearby players every 60 s. At most 100 UUIDs per request: self plus up to 99 players within 64 blocks.
- A catalog refresh happens when the TTL expires. On 304 the fetched timestamp is updated. On network failure the stale catalog is kept and the next attempt waits 60 s. An empty catalog is cached for the TTL instead of being requested every tick.
- Cache files: `catalog.json`, `catalog.etag`, `catalog.fetched`.

## Geometry, rig and animation

- `Geometry.readMesh` handles Bedrock `minecraft:geometry` in array and wrapped forms, per-face UV, box UV, inflate (plus extra slot inflate and skin layer clearance), mirror, cube rotation, `bbox_` exclusion and out-of-texture face skipping.
- Coordinates are flipped in Y with `24 - y`; Z stays as in the model, like vanilla player model space.
- `Rig.build` maps top-level bones to player anchors. Anchors: `root`, `head`, `body`, `cape`, `leftArm`/`rightArm`, `leftLeg`/`rightLeg`. The mapping and offsets match Millida's `MeshBuilder` and `MeshPose`.
- Rest positions: head `(0,0,0)`, body `(0,0,0)`, cape `(0,0,2)`, arms `(±5,2,0)`, legs `(±1.9,12,0)`. Offsets are model pixels relative to these rests.
- Anchor transforms come from the live vanilla `PlayerModel` parts: each part's translate, ZYX rotation and scale are copied into the pose stack. Body uses the vanilla `body` part transform, so a model body pivot at `y=12` lands 12 px below the neck and rotates with the torso around its vanilla pivot. Cape is the body transform followed by `z + 2 px`.
- Geometry cube rotation without an explicit `pivot` uses the cube centre, as in Bedrock and Millida.
- `Animation.readAnimations` reads clips, keyframes, pre/post values, `catmullrom` and `linear` modes, expressions through `Molang`, and falls back to the longest keyframe time when `animation_length` is missing.
- `Atlas` detects vertical frame strips and width share. `CosmeticPainter` advances frames at 20 FPS.
- Rotation order for joints is ZYX in degrees; position and rotation follow the angles from `poseOf` (X and Z negated for rotation, Y negated for position).

## Render path

- `EntityRenderersEvent.AddLayers` adds one `CosmeticRenderLayer` to every `PlayerRenderer` skin model.
- `RenderPlayerEvent.Pre` calls `CosmeticClient.prepareHides`, which computes the outfit, cape hiding, armor/helmet hiding, skin masks and covered skin parts for the current player and stores them in a `ThreadLocal<RenderHides.Hides>`. `RenderPlayerEvent.Post` clears it.
- Spectators and invisible players are skipped both by the layer and by `prepareHides`.
- `CosmeticRenderLayer` draws the cosmetics for visible players; exceptions are caught. After three failed draws an item is hidden for the session, and each bone pop is protected by `finally`.
- `CosmeticPainter` draws in one pass per render type. It takes the base `entityTranslucent` buffer, draws every visible bone (anchor transform from the live `PlayerModel` part, then the bone chain, offsets, rotations, scale, and quads scaled from model pixels to blocks by `1/16`), and only then asks for the glow buffer. Taking a second buffer from `MultiBufferSource` finishes the previous builder, so base and glow must never be interleaved vertex by vertex. The glow pass uses `entityTranslucent` with full bright light (`0xF000F0`), like Millida does. Each bone push is paired with a `finally` pop, so a failed quad can not leave the pose stack unbalanced and crash the level renderer.
- Mixins:
  - `PlayerModelMixin` hides skin base and overlay parts covered by masks in `PlayerModel.setupAnim`. `PlayerRenderer.setModelProperties` calls `setAllVisible(true)` at the start of every render, so these flags reset naturally on the next frame.
  - `HumanoidArmorLayerMixin` cancels `renderArmorPiece` for hidden armor slots.
  - `CustomHeadLayerMixin` cancels blocks and items on the head when `hidesHelmet` is set.
  - `CapeLayerMixin` cancels the vanilla cape when a `CAPE`-slot cosmetic is worn.
  - `ElytraLayerMixin` cancels the elytra in the same case, like Millida does for its cape anchor.
  - `PlayerRendererMixin` swaps `getTextureLocation` to the masked skin while a mask is active for that player.
- Mixin config uses `defaultRequire: 1`, so a missing target fails at startup instead of silently doing nothing.

## Skin masks

1. `Cover.maskAssetsForOutfit` picks one mask asset per item: `steve`/`alex`, optional `.<side>`, fallback to the other model and sorted prefix keys; `EMOTE` is skipped.
2. `MaskRepository` decodes mask PNGs on the worker (up to 1024x1024) into RGBA `Pixels`, 64-entry LRU.
3. `SkinMaskService.resolve` runs on the render thread. It waits until every mask is ready, cuts the skin with `Cover.cutSkin`, builds a `DynamicTexture` under `cheesecosmetic:skin/<hash>` and caches it per player UUID + skin + masks + slim flag.
4. Skin pixels:
   - Built-in skins (`textureUrl == null`) are read from the resource manager on the render thread.
   - Custom skins are downloaded on the worker from `PlayerSkin.textureUrl()` (max 1 MiB, 5 s connect / 15 s request, no token, no redirects). Only public HTTPS URLs are allowed; known `http://textures.minecraft.net` and `http://textures.mojang.com` URLs are upgraded to HTTPS. Loopback, private hosts, user info and non-443 ports are rejected in `SkinUrls`.
   - 64x32 legacy skins are expanded to 64x64 and alpha-fixed the same way as vanilla `HttpTexture`; 64x64 and square HD multiples up to 512 are accepted.
5. Texture LRU is 64 entries. When a masked texture is evicted, its cached `Look` entries are dropped as well, so a released texture location is never handed out again.
6. Mask failure for an asset is cached for the session. Skin download failure is cached per skin location + URL.

## Thread model and caches

- One daemon worker per session: `cheesecosmetic-worker-N`. Network, disk and PNG decoding for cosmetics/masks/skins run there.
- Render thread only: reading volatile maps, uploading textures, building masked skins, applying hides.
- Outfits: `ConcurrentHashMap<UUID, CosmeticSet>`.
- Model LRU 128, texture LRU 128, mask LRU 64, masked skin LRU 64, resolved look LRU 256, asset memory LRU 96.
- On logout: worker shutdown, outfit and asset memory cleared, all repositories and dynamic textures released.

## Tests

`src/test/java/dev/cheesecosmetic`:

- `GeometryTest`, `AnimationTest`, `RigTest`, `CoverTest` — parser, rig, atlas, Molang, masks and hide rules.
- `CatalogTest`, `ConfigTest`, `LocalDevTest` — catalog/equipped parsing, env/config resolution, local layout and path checks.
- `EpaTest` — fixed EPCA vector from the server side, bad container/key/checksum cases.
- `SkinUrlsTest` — URL policy and HTTP upgrade for Mojang texture hosts.
- `RealAssetsSmokeTest` — optional check against `D:/launcher/cosmetic-source/assets/epoch`: parses all 1000+ models and builds the local catalog and demo outfit; skipped when the folder is missing.

## Limits and known gaps

- Emotes, particles, HUD, wardrobe UI and purchases are out of scope.
- First person hand is not decorated.
- Only players are rendered.
- The server enforces asset access: you cannot see a paid or staff-only cosmetic you have no grant for on another player, even if it is equipped.
- The launcher currently does not install the mod or pass the token in its release flow; the mod and its docs use the same env names, so enabling it on the launcher side needs no mod changes.
