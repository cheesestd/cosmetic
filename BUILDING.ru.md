# Как собрать CheeseCosmetic самому

[English version: BUILDING.md](BUILDING.md)

Мод собирается на Windows, Linux и macOS с Java 21. Gradle wrapper скачивает Gradle 8.14.3 и NeoForge ModDev, поэтому первая сборка занимает несколько минут, а следующие идут инкрементально.

## 1. Что поставить

- **JDK 21** (подойдут Temurin, Microsoft Build of OpenJDK, Zulu или любая другая Java 21). `JAVA_HOME` должен указывать на неё.
- Git.
- Отдельный Gradle не нужен: используй `gradlew.bat` в Windows или `./gradlew` в Linux и macOS.

Проверка:

```powershell
java -version
```

## 2. Сборка и тесты

```powershell
cd D:\cosmetic-mod
.\gradlew.bat build        # jar, sources jar и тесты
.\gradlew.bat test         # только юнит-тесты
```

В Linux и macOS — `./gradlew build` и `./gradlew test`.

Результат:

| Что | Где |
| --- | --- |
| Jar мода | `build/libs/cheesecosmetic-neoforge-1.21.1-<версия>.jar` |
| Jar с исходниками | `build/libs/cheesecosmetic-neoforge-1.21.1-<версия>-sources.jar` |
| Отчёт тестов | `build/reports/tests/test/index.html` |

Версия берётся из `mod_version` в `gradle.properties`. Сейчас там `1.0.5`.

## 3. Запуск dev-клиента

```powershell
.\gradlew.bat runClient
```

Первый запуск создаёт рядом с проектом папку `run`. Положи в `run/config/cheesecosmetic.json` конфиг, чтобы проверять мод без лаунчера.

Локальные ассеты из чекаута лаунчера:

```json
{
  "enabled": true,
  "demoCosmetics": "D:/launcher/cosmetic-source/assets/epoch"
}
```

Или через переменную окружения в PowerShell:

```powershell
$env:EPOCH_COSMETICS_DIR = "D:/launcher/cosmetic-source/assets/epoch"
.\gradlew.bat runClient
```

Демо-режиму токен не нужен. Зайди в одиночный мир, и через секунду в логе клиента появится:

```
cheesecosmetic: local dev mode, assets from ...\cosmetic-source\assets\epoch
cheesecosmetic: local catalog loaded (N items) from ...
```

Демо-набор: `KING_CROWN`, `ANGEL_WINGS`, `FIRE_SWORD` и `ASTRAL_MAGIC`. Чтобы проверить конкретный набор, положи `equipped.json` рядом с `catalog.json` или укажи на него `demoEquippedFile`; формат описан в [README.ru.md](README.ru.md#dev-режим-без-бэкенда).

Для проверки на реальном API задай `EPOCH_COSMETICS_TOKEN` со scoped-токеном аккаунта Epoch и выключи демо-режим.

## 4. Проверка на реальных ассетах

`RealAssetsSmokeTest` запускается сам, если есть `D:/launcher/cosmetic-source/assets/epoch`, и пропускается, если папки нет. Он разбирает все модели, собирает риги и конвертирует реальный каталог. Путь менять не нужно, если у тебя есть чекаут лаунчера; тест только читает папку.

## 5. Релиз

1. Обнови `mod_version` в `gradle.properties`, `VERSION` в `CheeseCosmetic.java` и `UserAgent.VALUE`, а также версию в документации.
2. Запусти `.\gradlew.bat clean build`.
3. Проверь, что в jar есть `META-INF/neoforge.mods.toml`, `cheesecosmetic.mixins.json` и `dev/cheesecosmetic/`.
4. Поставь тег на коммит (`v<версия>`) и запушь его.
5. Создай GitHub-релиз для тега и прикрепи `build/libs/cheesecosmetic-neoforge-1.21.1-<версия>.jar`.

Jar не подписывается. Не загружай `-sources.jar` как мод.

## 6. Использование в обычном профиле

Скопируй `cheesecosmetic-neoforge-1.21.1-<версия>.jar` в папку `mods` профиля Minecraft 1.21.1 NeoForge 21.1+. Переименовывать jar не нужно: NeoForge читает метаданные внутри, но лаунчер и инструменты обновления ждут релизное имя.

## Частые проблемы

- **`Unsupported class file major version` или ошибка toolchain** — Gradle запущен не на Java 21. Проверь `JAVA_HOME`.
- **Не скачивается артефакт NeoForge** — проверь доступ к `maven.neoforged.net`; после первой удачной сборки артефакты лежат в `~/.gradle/caches`.
- **Клиент запустился, но ничего не рисуется** — смотри строки `cheesecosmetic:` в `run/logs/latest.log`. Чаще всего нет токена, пустой каталог или демо-режим без подходящей локальной папки.
- **Ошибка применения миксина после смены Minecraft или маппингов** — цели привязаны к сигнатурам 1.21.1; обнови дескрипторы в `src/main/java/dev/cheesecosmetic/mixin`.
