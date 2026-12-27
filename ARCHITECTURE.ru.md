# Как устроен CheeseCosmetic

[English version: ARCHITECTURE.md](ARCHITECTURE.md)

Документ для тех, кто меняет мод. Здесь описано фактическое состояние репозитория: пакеты, сеть и шифрование, путь рендера, потоки и лимиты.

## Стек

- Minecraft 1.21.1, NeoForge 21.1+ (сборка и проверка на 21.1.268), Java 21.
- NeoForge ModDev 2.0.151, без MixinExtras и других runtime-зависимостей.
- Gson берётся из Minecraft, мод его не тащит.
- Только клиент: одна точка входа `@Mod`, два класса `@EventBusSubscriber`, шесть миксинов.

```
src/main/java/dev/cheesecosmetic
  CheeseCosmetic.java          @Mod, id мода, версия
  CheeseCosmeticConfig.java    конфиг, env-переменные, локальный режим
  Log.java                     логгер "cheesecosmetic" и warnOnce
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
  META-INF/neoforge.mods.toml  метаданные мода и зависимости
  cheesecosmetic.mixins.json   список клиентских миксинов
```

В `data`, `model` и `net` основная логика не зависит от клиентских классов Minecraft и проверяется юнит-тестами на обычной JVM. `client`, `render` и `mixin` требуют игру.

## Запуск и сессия

1. `ClientModEvents.onClientSetup` ставит `CosmeticClient.init()` в очередь главного потока.
2. `init` читает `config/cheesecosmetic.json`, разбирает env-переменные, выбирает начальное состояние и один раз создаёт репозитории.
3. Состояния: `DISABLED` (выключено в конфиге, нет токена, плохой формат токена или неверный API root), `ACTIVE` (API или локальный режим), `REJECTED` (HTTP 401 во время сессии).
4. `ClientPlayerNetworkEvent.LoggingIn` запускает единственный рабочий поток. `LoggingOut` останавливает его, сбрасывает наборы и освобождает текстуры и маски.
5. `ClientTickEvent.Post` вызывает `CosmeticClient.onClientTick`: ловит вход и смену измерения, запускает немедленный опрос и вызывает `CosmeticService.tick`.
6. Пока состояние не `ACTIVE`, рабочего потока и сетевых запросов нет.

Имена переменных лаунчера сохранены: `EPOCH_COSMETICS_TOKEN`, `EPOCH_API_BASE`, `EPOCH_COSMETICS_DIR`. Псевдонимы `CHEESECOSMETIC_TOKEN`, `CHEESECOSMETIC_API_BASE`, `CHEESECOSMETIC_DIR` побеждают, если заданы оба имени. Контракт с лаунчером специально не менялся.

## Сеть

Корень по умолчанию: `https://api.cheesestd.xyz/v2`.

| Запрос | Авторизация | Ответ |
| --- | --- | --- |
| `GET /cosmetics/catalog?lang=<lang>` | Bearer scoped-токен | `{items:[...]}`, `ETag` / `304` |
| `POST /cosmetics/equipped` `{"players":[uuid,...]}` | Bearer scoped-токен | `{players:{uuid:[{id,slot,variant}]}}` |
| `GET /cosmetics/models/<modelId>` | Bearer scoped-токен | `{geometry, geometrySlim, animations}` |
| `GET /cosmetics/assets/<assetId>/envelope` | Bearer scoped-токен | конверт с URL, хэшами и завёрнутым ключом |
| `GET <envelope.url>` с CDN | нет | бинарный контейнер EPCA |

Правила `HttpTransport`:

- В продакшене только HTTPS; HTTP разрешён только для localhost в dev-запуске (`!FMLEnvironment.production`).
- Без редиректов, user info в URL, query и fragment в корне API.
- Лимиты ответа: JSON 4 МиБ, ассет 8 МиБ. Connect timeout 5 с, запрос 15 с.
- Bearer-токен уходит только на хост API. Запросы к CDN его не получают.
- CDN-URL только HTTPS, публичный хост, на хосте API, его родительском домене или поддомене. Для `api.cheesestd.xyz` проходит `cdn.cheesestd.xyz`.
- User-Agent: `CheeseCosmetic/1.0.0 MC/1.21.1 NeoForge/21.1.268`.

Зачем токен в каталоге: staff-аккаунты получают в каталоге staff-only вещи, и сервер отдаёт staff-вид только при staff-токене. Обычные аккаунты получают тот же публичный список, что и раньше.

Обработка статусов:

- `401` на любом запросе переводит сессию в `REJECTED`: косметика выключается, кэши освобождаются на следующем тике.
- `403` в обычной работе относится к конкретной вещи: сервер выдаёт конверт ассета только на то, что зритель может носить. Платная косметика на другом игроке или staff-only вещь дают 403 на модель или текстуру. Для модели мод пробует зашифрованный `modelAsset`, затем считает ошибку; после трёх ошибок модель пропускается до конца сессии. Сессия при этом живёт.
- Сетевые ошибки дают backoff 5, 10, 20, 40, 60 секунд.

## Шифрование ассетов (EPCA v1)

1. `HKDF-SHA256(ikm = токен UTF-8, salt = wrapSalt, info = wrapInfo) -> 32-байтный ключ сессии`.
2. `AES-256-GCM` расшифровывает `wrappedKey` (base64) с `wrapNonce` (hex, 12 байт) и AAD = id ассета в нижнем регистре. Получается 32-байтный ключ данных.
3. Контейнер: `EPCA` + байт версии 1 + 3 зарезервированных байта = 8-байтный заголовок, 12-байтный nonce, шифртекст, 16-байтный тег. Расшифровка ключом данных, AAD = 8-байтный заголовок.
4. `SHA-256(plain)` должен совпасть с `envelope.sha256`.

`AssetLoader` ещё раз проверяет размер после расшифровки, держит байты в LRU на 96 записей и пишет их в `config/cheesecosmetic/cache/assets/<assetId>.bin` с файлом `.sha`. Битый кэш удаляется. Модели кэшируются отдельно в `config/cheesecosmetic/cache/models/<id>.json`.

## Каталог и наборы

- `CatalogParser` понимает вещи API (`modelAsset`, `textureAsset`, `glowAsset` / `emissiveAsset`, `maskAssets`, `hides`, `hidesHelmet`, `hidesArmor`, `variants`, `side`, `baseId`, `development`) и вещи в стиле Millida для локального режима.
- `CosmeticSet` хранит одну вещь на слот; последняя валидная побеждает; максимум 64 вещи.
- `equipped` опрашивается для себя каждые 5 с, для игроков рядом — каждые 60 с. В одном запросе до 100 UUID: свой плюс до 99 игроков в радиусе 64 блоков.
- Каталог обновляется по истечении TTL. На 304 обновляется время получения. При сетевой ошибке остаётся устаревший каталог, следующая попытка через 60 с. Пустой каталог кэшируется на TTL и не запрашивается каждый тик.
- Файлы кэша: `catalog.json`, `catalog.etag`, `catalog.fetched`.

## Геометрия, риг и анимации

- `Geometry.readMesh` читает Bedrock `minecraft:geometry` в вариантах с массивом и обёрткой, per-face UV, box UV, inflate (плюс дополнительный inflate слота и зазор skin-слоёв), mirror, поворот куба, исключение `bbox_` и пропуск граней вне текстуры.
- Координаты переворачиваются по Y через `24 - y`; Z остаётся как в модели, как в пространстве модели игрока Minecraft.
- `Rig.build` привязывает верхние кости к якорям игрока: `root`, `head`, `body`, `cape`, `leftArm`/`rightArm`, `leftLeg`/`rightLeg`. Маппинг и смещения совпадают с `MeshBuilder` и `MeshPose` из Millida.
- Позиции покоя: голова `(0,0,0)`, тело `(0,0,0)`, плащ `(0,0,2)`, руки `(±5,2,0)`, ноги `(±1.9,12,0)`. Смещения — в пикселях модели относительно этих позиций.
- Трансформы якорей берутся из живых деталей ванильной `PlayerModel`: сдвиг, ZYX-поворот и масштаб детали копируются в pose stack. Тело использует трансформ детали `body`, поэтому pivot тела `y=12` в модели оказывается на 12 px ниже шеи и вращается вместе с торсом вокруг ванильного пивота. Плащ — это трансформ тела плюс `z + 2 px`.
- Поворот куба геометрии без явного `pivot` считается вокруг центра куба, как в Bedrock и Millida.
- `Animation.readAnimations` читает клипы, кейфреймы, pre/post-значения, режимы `catmullrom` и `linear`, выражения через `Molang`; если `animation_length` нет, длина берётся по последнему кейфрейму.
- `Atlas` определяет вертикальные ленты кадров и долю ширины. `CosmeticPainter` меняет кадр на 20 FPS.
- Порядок поворотов суставов — ZYX в градусах; позиция и поворот используют углы из `poseOf` (X и Z инвертируются для поворота, Y — для позиции).

## Путь рендера

- `EntityRenderersEvent.AddLayers` добавляет один `CosmeticRenderLayer` каждому `PlayerRenderer` для всех моделей скинов.
- `RenderPlayerEvent.Pre` вызывает `CosmeticClient.prepareHides`: набор, скрытие плаща, брони и предмета на голове, маски скина и закрытые части считаются для текущего игрока и кладутся в `ThreadLocal<RenderHides.Hides>`. `RenderPlayerEvent.Post` его очищает.
- Наблюдатели и невидимые игроки пропускаются и слоем, и `prepareHides`.
- `CosmeticRenderLayer` рисует косметику видимых игроков; исключения ловятся. После трёх ошибок отрисовки вещь скрывается до конца сессии, а каждый pop кости закрыт `finally`.
- `CosmeticPainter` рисует по одному проходу на тип рендера. Сначала берёт буфер `entityTranslucent` для базы, рисует все видимые кости (трансформ якоря из живой детали `PlayerModel`, затем цепочка костей, смещения, повороты, масштаб и quad'ы, переведённые из пикселей модели в блоки через `1/16`), и только потом берёт буфер для glow. Второй `getBuffer` у `MultiBufferSource` завершает предыдущий билдер, поэтому базу и glow нельзя чередовать по вершинам. Glow-проход использует `entityTranslucent` с полной яркостью (`0xF000F0`), как в Millida. Каждый push кости закрыт `finally`-pop, чтобы упавший quad не оставил pose stack разбалансированным и не уронил рендер уровня.
- Миксины:
  - `PlayerModelMixin` скрывает базовые и внешние слои скина, закрытые масками, в `PlayerModel.setupAnim`. `PlayerRenderer.setModelProperties` в начале каждого рендера вызывает `setAllVisible(true)`, поэтому флаги сами сбрасываются на следующем кадре.
  - `HumanoidArmorLayerMixin` отменяет `renderArmorPiece` для скрытых слотов брони.
  - `CustomHeadLayerMixin` отменяет блоки и предметы на голове при `hidesHelmet`.
  - `CapeLayerMixin` отменяет ванильный плащ, когда надет слот `CAPE`.
  - `ElytraLayerMixin` отменяет элитры в том же случае, как Millida для якоря плаща.
  - `PlayerRendererMixin` подменяет `getTextureLocation` на скин с вырезанными пикселями, пока маска активна для этого игрока.
- В конфиге миксинов `defaultRequire: 1`: пропавшая цель падает на старте, а не молчит.

## Маски скина

1. `Cover.maskAssetsForOutfit` выбирает один ассет маски на вещь: `steve`/`alex`, при необходимости `.<side>`, затем маска другой модели или первый ключ с префиксом по сортировке; `EMOTE` пропускается.
2. `MaskRepository` декодирует PNG-маски в рабочем потоке (до 1024x1024) в RGBA `Pixels`, LRU на 64 записи.
3. `SkinMaskService.resolve` работает на потоке рендера. Он ждёт готовности всех масок, режет скин через `Cover.cutSkin`, собирает `DynamicTexture` под `cheesecosmetic:skin/<hash>` и кэширует по UUID игрока + скину + маскам + slim-флагу.
4. Пиксели скина:
   - Встроенные скины (`textureUrl == null`) читаются из resource manager на потоке рендера.
   - Пользовательские скины скачиваются в рабочем потоке с `PlayerSkin.textureUrl()` (до 1 МиБ, 5 с на соединение, 15 с на запрос, без токена и редиректов). Разрешены только публичные HTTPS-URL; известные `http://textures.minecraft.net` и `http://textures.mojang.com` переводятся на HTTPS. Loopback, приватные хосты, user info и порты кроме 443 отклоняются в `SkinUrls`.
   - Старые скины 64x32 разворачиваются в 64x64 и получают альфу так же, как ванильный `HttpTexture`; принимаются 64x64 и квадратные HD-кратности до 512.
5. LRU текстур — 64 записи. При вытеснении замаскированной текстуры связанные `Look` удаляются, чтобы освобождённый `ResourceLocation` больше не выдавался.
6. Ошибка маски для ассета запоминается до конца сессии. Ошибка скачивания скина — по паре «локация + URL».

## Потоки и кэши

- Один демон-поток на сессию: `cheesecosmetic-worker-N`. Сеть, диск и декодирование PNG для косметики, масок и скинов идут там.
- Поток рендера: чтение volatile-мап, загрузка текстур в GPU, сборка масок скина, применение скрытий.
- Наборы: `ConcurrentHashMap<UUID, CosmeticSet>`.
- LRU моделей 128, текстур 128, масок 64, масок скина 64, готовых образов 256, байтов ассетов 96.
- При выходе из мира: остановка воркера, очистка наборов и памяти ассетов, освобождение всех репозиториев и динамических текстур.

## Тесты

`src/test/java/dev/cheesecosmetic`:

- `GeometryTest`, `AnimationTest`, `RigTest`, `CoverTest` — парсер, риг, атлас, Molang, маски и правила скрытия.
- `CatalogTest`, `ConfigTest`, `LocalDevTest` — разбор каталога и equipped, конфиг и env, локальная раскладка и проверки путей.
- `EpaTest` — фиксированный вектор EPCA с сервера, битый контейнер, ключ и контрольная сумма.
- `SkinUrlsTest` — политика URL и перевод Mojang-хостов на HTTPS.
- `RealAssetsSmokeTest` — необязательная проверка на `D:/launcher/cosmetic-source/assets/epoch`: разбирает все 1000+ моделей, собирает локальный каталог и демо-набор; пропускается, если папки нет.

## Ограничения и пробелы

- Эмоции, партиклы, HUD, гардероб и покупки в игре не входят в мод.
- Рука от первого лица не украшается.
- Рисуются только игроки.
- Сервер проверяет доступ к ассетам: чужую платную или staff-only косметику без гранта ты не увидишь, даже если она надета.
- Лаунчер в текущем релизе мод не устанавливает и токен не передаёт; имена env в моде и документации совпадают с лаунчером, так что включение на стороне лаунчера не требует правок мода.
