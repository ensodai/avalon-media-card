<h1 align="center">Avalon MediaCard</h1>

<p align="center">
  Self-hosted медиасервер и мультиплатформенный клиент для фильмов, сериалов и аниме.
</p>

<p align="center">
  <a href="../README.md">English</a> · <strong>Русский</strong>
</p>

<p align="center">
  <a href="https://github.com/ensodai/avalon-media-card/pkgs/container/avalon-media-card"><img src="https://img.shields.io/badge/Docker-ghcr.io-009688?style=flat-square&logo=docker&logoColor=white" alt="Docker ghcr.io" /></a>
  <a href="https://github.com/ensodai/avalon-media-card/releases"><img src="https://img.shields.io/github/v/release/ensodai/avalon-media-card?style=flat-square&color=4285F4" alt="Последний релиз" /></a>
  <a href="../LICENSE"><img src="https://img.shields.io/badge/License-PolyForm%20Shield-blue?style=flat-square" alt="Лицензия ядра: PolyForm Shield 1.0.0" /></a>
  <a href="https://opensource.org/licenses/MIT"><img src="https://img.shields.io/badge/Plugin%20SDK-MIT-green?style=flat-square" alt="Лицензия SDK плагинов: MIT" /></a>
</p>

<p align="center">
  <img src="../assets/screenshots/avalon_media_card_hero.png" alt="Интерфейс Avalon MediaCard на разных устройствах" width="900" />
</p>

Avalon MediaCard — self-hosted медиатека и клиент для стриминга. Сервер написан на Kotlin/Ktor и отвечает за каталог, профили, комнаты Watch Party и запуск плагинов. Тяжёлого транскодирования видео на сервере нет, поэтому бэкенд спокойно живёт на дешёвом VPS, домашнем сервере или Raspberry Pi. Декодирование происходит на стороне клиента: в браузере, на ПК или на Android / Android TV.

## Возможности

- **Стриминг через плагины без хранения файлов**: воспроизведение из внешних HTTP/HLS/P2P-источников без предварительной загрузки видео на диск сервера.
- **Watch Party**: синхронный совместный просмотр с координацией буферизации, чатом и лобби готовности перед стартом.
- **Локальные рекомендации**: расчёт предпочтений на сервере по вашей истории просмотров и оценкам, без отправки данных в облако.
- **Отдельные профили**: у каждого пользователя своя лента, история, прогресс по сериям, списки, оценки и опциональная синхронизация с Trakt.
- **Один интерфейс под все экраны**: общий клиент на Compose Multiplatform для ПК (мышь и клавиатура), браузера и Android TV (управление с пульта / D-Pad).
- **Плагинная система**: динамическая подгрузка JAR-плагинов в изолированных `ClassLoader` с поддержкой hot-reload.

## Быстрый старт (Docker)

Через Docker Compose база SQLite и папка с плагинами сохраняются между обновлениями контейнера.

```bash
mkdir -p avalon && cd avalon
curl -fsSL https://raw.githubusercontent.com/ensodai/avalon-media-card/main/docker-compose.yml -o docker-compose.yml
docker compose up -d
```

Если разворачиваете через Portainer, Dockge или вручную, достаточно такого `compose.yaml`:

```yaml
services:
  avalon-server:
    image: ghcr.io/ensodai/avalon-media-card:latest
    container_name: avalon-media-card
    restart: unless-stopped
    ports:
      - "8080:8080"
    volumes:
      - ./data:/app/data
      - ./plugins:/app/plugins
```

После запуска откройте `http://localhost:8080` (или локальный IP сервера). При первом запуске откроется мастер настройки: он поможет создать администратора, подключить токен TMDB (при необходимости через прокси) и настроить источники видео.

## Клиенты

- **Web**: раздаётся самим сервером на `http://<IP_СЕРВЕРА>:8080`.
- **Android / Android TV**: скачайте `avalon-android.apk` в разделе [Releases](https://github.com/ensodai/avalon-media-card/releases/latest).
- **Desktop**: сборки для Windows (`.exe` / `.msi`) и Linux (`.deb` / AppImage) в [Releases](https://github.com/ensodai/avalon-media-card/releases/latest).

При первом запуске укажите адрес сервера `http://<IP_СЕРВЕРА>:8080` и войдите под своей учётной записью.

<details>
<summary>Опционально: интеграция с Lampac / Accsdb</summary>

Плагин `lampac-adapter-plugin` подключает Avalon к шлюзу [Lampac](https://github.com/lampac-nextgen/lampac). Если на стороне Lampac включён Accsdb, заведите аккаунт в Lampac и передайте его параметры через переменные окружения.

#### 1. Настройка Lampac (`init.conf`)

Отдельный аккаунт:
```json
"accsdb": {
  "enable": true,
  "accounts": {
    "avalon": "2040-10-17T00:00:00"
  }
}
```
(Или добавьте пользователя `avalon` через Lampac Admin -> Users.)

Вариант с общим паролем (`shared_passwd`):
```json
"accsdb": {
  "enable": true,
  "shared_passwd": "your_shared_secret"
}
```

#### 2. Переменные окружения

Добавьте нужные переменные в секцию `environment` файла `docker-compose.yml`:

| Переменная | Когда нужна | Описание |
|---|---|---|
| `LAMPAC_HOST` | Рекомендуется | URL Lampac, например `http://192.168.1.10:9118` (по умолчанию `http://localhost:9118`) |
| `LAMPAC_UID` | Если включён Accsdb | ID аккаунта или персональный пароль Accsdb (передаётся как `?uid=`) |
| `LAMPAC_TOKEN` | Опционально | Передаётся как `?token=` |
| `LAMPAC_ACCOUNT_EMAIL` | Опционально | Передаётся как `?account_email=` (используется и с `shared_passwd`) |

```yaml
    environment:
      - LAMPAC_HOST=http://lampac:9118
      - LAMPAC_UID=avalon
```

Если Accsdb в Lampac отключён, `LAMPAC_UID`, `LAMPAC_TOKEN` и `LAMPAC_ACCOUNT_EMAIL` задавать не нужно.

</details>

## Стек

- **Сервер**: Kotlin, Ktor 3 (Netty), `kotlinx-rpc` поверх WebSockets, Exposed ORM (SQLite по умолчанию, поддерживается PostgreSQL), Flyway, Koin.
- **Клиенты**: Compose Multiplatform с общим UI и стейтом для Desktop (JVM), Web (WasmGC/JS) и Android / Android TV.
- **Видеоплееры**: LibMPV через JNA на Desktop; AndroidX Media3 (с FFmpeg-декодером и опциональным MPV) на Android; браузерный плеер (PlaysVideo / HLS / DASH) в Web.
- **Интерфейс**: Server-Driven UI (SDUI), сервер и плагины отдают структуру полок и экранов, клиент рендерит их реактивно.
- **Плагины**: рантайм с изоляцией через `URLClassLoader` на базе контракта [`avalon-media-card-core-contract`](https://github.com/ensodai/avalon-media-card-core-contract).

Подробнее про устройство модулей, плееры и плагинный рантайм смотрите в [ARCHITECTURE.ru.md](ARCHITECTURE.ru.md).

## Сборка из исходников

Потребуется JDK 21+ (и Android SDK, если собираете Android-клиент).

```bash
git clone https://github.com/ensodai/avalon-media-card.git
cd avalon-media-card
cp .env.example .env

# Сервер
./gradlew :server:run

# Desktop-клиент (JVM)
./gradlew :desktopApp:run

# Релизный Android APK
./gradlew :androidApp:assembleRelease

# Сборка Web (Wasm)
./gradlew :web:wasmJsBrowserDistribution
```

## Лицензия

- **Сервер и клиенты**: [PolyForm Shield License 1.0.0](../LICENSE) (бесплатно для личного использования, self-hosting и модификации; с ограничением на прямое коммерческое конкурирование).
- **Plugin SDK и базовые плагины**: [`avalon-media-card-core-contract`](https://github.com/ensodai/avalon-media-card-core-contract) и каталог `basePlugins/` распространяются под [MIT](https://opensource.org/licenses/MIT).

## Отказ от ответственности

Avalon MediaCard — расширяемый каркас для каталогизации и воспроизведения медиафайлов: контента в общественном достоянии (например, Blender Foundation Open Movies) и легально приобретённых личных медиа на вашей собственной инфраструктуре.

Репозиторий не содержит, не индексирует, не скрейпит и не распространяет защищённый авторским правом контент или средства обхода DRM. Все внешние плагины, P2P-коннекторы и источники метаданных устанавливаются и настраиваются пользователем самостоятельно. Авторы проекта не несут ответственности за сторонние плагины и сценарии использования API на частных серверах.
