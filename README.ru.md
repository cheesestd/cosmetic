<p align="center">
  <a href="https://github.com/cheesestd/cosmetic/releases/latest"><img src="https://img.shields.io/github/v/release/cheesestd/cosmetic?label=%D0%B2%D0%B5%D1%80%D1%81%D0%B8%D1%8F&color=E0A526" alt="Последняя версия"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/%D0%BB%D0%B8%D1%86%D0%B5%D0%BD%D0%B7%D0%B8%D1%8F-GPL--3.0-555" alt="Лицензия GPL-3.0"></a>
  <img src="https://img.shields.io/badge/Minecraft-1.21.1-62B47A" alt="Minecraft 1.21.1">
  <img src="https://img.shields.io/badge/NeoForge-21.1%2B-EA7A1F" alt="NeoForge 21.1+">
</p>

*[English version: README.md](README.md) | Русский*

CheeseCosmetic — клиентский мод для **Minecraft 1.21.1 / NeoForge 21.1+ / Java 21**. Он рисует косметику, выбранную в лаунчере, на твоём персонаже (в том числе в F5) и на других игроках рядом. Экрана гардероба в игре нет: набор приходит из API косметики Epoch или из локальной папки в dev-режиме.

- ID мода: `cheesecosmetic`
- Автор: [siiam96](https://t.me/siiam96)
- Сайт: [cheesestd.xyz](https://cheesestd.xyz)
- Исходники: [github.com/cheesestd/cosmetic](https://github.com/cheesestd/cosmetic)

## Установка

1. Поставь Minecraft 1.21.1 с NeoForge 21.1 или новее и Java 21.
2. Скачай `cheesecosmetic-neoforge-1.21.1-<версия>.jar` со страницы [релизов](https://github.com/cheesestd/cosmetic/releases/latest) и положи в папку `mods` своего профиля.
3. Войди через лаунчер Epoch, чтобы он передал игре `EPOCH_COSMETICS_TOKEN` и `EPOCH_API_BASE`, или впиши scoped-токен косметики в `config/cheesecosmetic.json`.

Мод клиентский. На сервере его ставить не нужно. Миры и ванильные клиенты не меняются.

> Интеграция с лаунчером ещё выкатывается. Если твоя сборка лаунчера пока не ставит CheeseCosmetic и не передаёт токен, скопируй jar в `mods` вручную и укажи токен в конфиге.

Без токена мод ничего не делает: не создаёт рабочих потоков, не шлёт запросов и пишет одно предупреждение в лог. Неверный или просроченный токен (HTTP 401) выключает косметику до конца сессии; обнови токен и перезапусти игру.

## Что умеет

- Наборы из API на твоём персонаже и на других игроках в радиусе 64 блоков.
- Bedrock-геометрия (`.json`-модели), PNG-текстуры, emissive-слои, атлас-ленты, анимации по кейфреймам или Molang и партиклы косметики.
- Плащи без готовой текстуры: мод строит текстуру 64×32 из превью.
- Эффекты убийства и ауры из лаунчера — все 25 стилей убийств и 11 аур.
- Варианты: надевается выбранный вариант, а если его нет — вариант по умолчанию (`white` / `default` / `normal` / `classic` / `base` / `light` или первый в списке).
- Маски скина: закрытые пиксели скина вырезаются из текстуры, полностью закрытые части скрываются, маски учитывают wide/slim-модель и сторону вещи.
- Правила `hides` между косметикой, `hidesHelmet`, `hidesArmor` (`HEAD`, `CHEST`, `ARMS`, `LEGS`, `FEET` или `true`) и скрытие ванильного плаща и элитр для вещей слота `CAPE`.
- Широкие и тонкие скины, скины по URL и старые скины 64x32.
- Кэш в `config/cheesecosmetic/cache`: каталог с ETag, модели и расшифрованные ассеты. Если API недоступен, используется устаревший каталог.

## Чего в моде нет

- Эмоций, эмотиконов и парных анимаций.
- Гардероба в игре, покупок, валюты, HUD.
- Украшений на руке от первого лица: слой рисуется только в рендере игрока в мире, поэтому рука в первом лице остаётся ванильной.
- Косметики на не-игроках и на игроках за пределами радиуса отслеживания.

Слоты `EFFECT`, `AURA`, `PET` и `EMOTE` рисуются, только если у вещи есть обычная модель и текстура, как у любого другого слота. Записи без модели или текстуры пропускаются.

## Настройка

Файл `config/cheesecosmetic.json` необязателен. Переменные окружения имеют приоритет.

| Переменная | Что делает |
| --- | --- |
| `EPOCH_COSMETICS_TOKEN` | Scoped-токен косметики, 32–256 hex-символов. Его передаёт лаунчер. |
| `EPOCH_API_BASE` | Корень API, по умолчанию `https://api.cheesestd.xyz/v2`. |
| `EPOCH_COSMETICS_DIR` | Папка локальных ассетов. Включает локальный режим. |

Те же переменные принимаются с именами `CHEESECOSMETIC_`: `CHEESECOSMETIC_TOKEN`, `CHEESECOSMETIC_API_BASE`, `CHEESECOSMETIC_DIR`. Если заданы оба имени, побеждает `CHEESECOSMETIC_*`.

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

| Ключ | По умолчанию | Что делает |
| --- | --- | --- |
| `enabled` | `true` | `false` полностью выключает мод. |
| `apiRoot` | `https://api.cheesestd.xyz/v2` | Корень API, только HTTPS. HTTP разрешён только для localhost в dev-запуске. |
| `token` | `""` | Scoped-токен, если переменная окружения не задана. |
| `cosmeticCacheMinutes` | `60` | Сколько минут жить кэшу каталога. |
| `demoCosmetics` | `false` | `true` для демо-набора или строка-путь к локальной папке ассетов. |
| `demoEquippedFile` | `""` | Путь к `equipped.json` для локального режима. |

## Dev-режим без бэкенда

Мод можно запустить на папке ассетов из лаунчера:

1. Укажи `"demoCosmetics": "D:/launcher/cosmetic-source/assets/epoch"` в `config/cheesecosmetic.json` или задай `EPOCH_COSMETICS_DIR` на эту папку. `"demoCosmetics": true` также ищет `dev-bundle`, `cosmetic-source/assets/epoch` и `../launcher/cosmetic-source/assets/epoch` рядом с папкой игры.
2. По желанию положи `equipped.json` в эту папку или укажи на него `demoEquippedFile`:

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

UUID — это UUID игрока с дефисами или без. Если `equipped.json` нет, `demoCosmetics` надевает демо-набор: `KING_CROWN`, `ANGEL_WINGS`, `FIRE_SWORD`, `ASTRAL_MAGIC`.

Локальный режим читает раскладку `cosmetic-source` напрямую: `catalog.json`, `cosmetics/models/<model>.json`, `cosmetics/textures/<ID>[_<variant>].png`, `emissive/<ID>[_<variant>].png`, `masks/<ID>_<key>.png`. Раскладка bundle (`models/<model>.json`, `assets/<assetId>`) тоже поддерживается. Пути `loc:` разрешаются только внутри папки ассетов; `..` и абсолютные пути отклоняются.

## Если что-то не работает

- Ищи в `logs/latest.log` строки с `cheesecosmetic:`.
- `cosmetics disabled for this session` — токена нет, у него неверный формат или сервер ответил 401.
- `catalog response contained no usable items` — API вернул пустой каталог. Моду нечего рисовать, пока в базе сервера нет видимых вещей; живой `/cosmetics/catalog` сейчас отдаёт `{"items":[]}`, пока каталог не импортирован на сервере.
- Пустые записи каталога или `failed to load` у модели — вещь пропускается; после трёх ошибок модель пропускается до конца сессии.
- Если твой скин не режется под маской, значит текстуру скина не удалось скачать. В логе будет строка `skin <id> could not be loaded`.

## Разработчикам

Java 21, Gradle wrapper, NeoForge ModDev. Основной код лежит в `src/main/java/dev/cheesecosmetic`.

- [Как собрать](BUILDING.ru.md)
- [Устройство](ARCHITECTURE.ru.md)
- [Как прислать правку](CONTRIBUTING.ru.md)
- [Уязвимости](SECURITY.ru.md)
- [Что мод делает на твоей машине](SAFETY.ru.md)
- [Сторонние компоненты](THIRD-PARTY.ru.md)
- [Название и бренд](TRADEMARK.ru.md)

## Лицензия

CheeseCosmetic — свободное ПО под [GPL-3.0-only](LICENSE). См. [NOTICE](NOTICE) и [TRADEMARK.ru.md](TRADEMARK.ru.md). Minecraft — товарный знак Mojang Synergies AB / Microsoft. Проект не связан с Mojang и Microsoft, не одобрен и не спонсируется ими.

Авторские права и DMCA: [dmca@cheesestd.xyz](mailto:dmca@cheesestd.xyz). См. [DMCA.ru.md](DMCA.ru.md).
