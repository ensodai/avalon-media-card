<h1 align="center">Avalon MediaCard</h1>

<p align="center">
  Self-hosted media server and multiplatform client for movies, series, and anime.
</p>

<p align="center">
  <strong>English</strong> · <a href="docs/README.ru.md">Русский</a>
</p>

<p align="center">
  <a href="https://github.com/ensodai/avalon-media-card/pkgs/container/avalon-media-card"><img src="https://img.shields.io/badge/Docker-ghcr.io-009688?style=flat-square&logo=docker&logoColor=white" alt="Docker ghcr.io" /></a>
  <a href="https://github.com/ensodai/avalon-media-card/releases"><img src="https://img.shields.io/github/v/release/ensodai/avalon-media-card?style=flat-square&color=4285F4" alt="Latest Release" /></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-PolyForm%20Shield-blue?style=flat-square" alt="Core License: PolyForm Shield 1.0.0" /></a>
  <a href="https://opensource.org/licenses/MIT"><img src="https://img.shields.io/badge/Plugin%20SDK-MIT-green?style=flat-square" alt="Plugin SDK License: MIT" /></a>
</p>

<p align="center">
  <img src="assets/screenshots/avalon_media_card_hero.png" alt="Avalon MediaCard interface across devices" width="900" />
</p>

Avalon MediaCard is a self-hosted media catalog and streaming client. The backend runs on Kotlin/Ktor and handles metadata, user state, Watch Party rooms, and the plugin runtime without doing heavy server-side video transcoding, so it runs comfortably on a small VPS, home server, or Raspberry Pi. Decoding happens on the client: in the browser, on desktop, or on Android / Android TV.

## Features

- **Direct streaming via plugins**: play media from external HTTP/HLS/P2P sources without storing full video files on the server.
- **Watch Party**: synchronized co-viewing rooms with playback state sync, buffering coordination, chat, and a pre-start lobby with readiness statuses.
- **Local recommendations**: vector-based scoring computed on your server from local watch history and ratings, with no external telemetry.
- **Per-user profiles**: isolated home feeds, watch history, episode progress, custom lists, ratings, and optional Trakt sync.
- **Multi-device UI**: shared Compose Multiplatform interface for desktop (mouse/keyboard), web, and Android TV (D-Pad navigation).
- **Plugin system**: runtime JAR plugins loaded in isolated classloaders with hot-reload support.

## Quick Start (Docker)

Docker Compose keeps SQLite data and plugins persisted across container updates.

```bash
mkdir -p avalon && cd avalon
curl -fsSL https://raw.githubusercontent.com/ensodai/avalon-media-card/main/docker-compose.yml -o docker-compose.yml
docker compose up -d
```

Or use this minimal `compose.yaml` (e.g., in Portainer or Dockge):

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

Open `http://localhost:8080` (or your server LAN IP). On first launch, the setup wizard guides you through creating the administrator account, connecting a TMDB Read Access Token (with optional proxy), and adding video sources.

## Clients

- **Web**: served directly by the backend at `http://<SERVER_IP>:8080`.
- **Android / Android TV**: install `avalon-android.apk` from [Releases](https://github.com/ensodai/avalon-media-card/releases/latest).
- **Desktop**: Windows (`.exe` / `.msi`) and Linux (`.deb` / AppImage) builds in [Releases](https://github.com/ensodai/avalon-media-card/releases/latest).

On startup, point the client to `http://<SERVER_IP>:8080` and sign in.

<details>
<summary>Optional: Lampac / Accsdb integration</summary>

`lampac-adapter-plugin` connects Avalon to a [Lampac](https://github.com/lampac-nextgen/lampac) instance. If Lampac has Accsdb enabled, configure an account on the Lampac side and pass its credentials via environment variables.

#### 1. Lampac (`init.conf`)

Dedicated account:
```json
"accsdb": {
  "enable": true,
  "accounts": {
    "avalon": "2040-10-17T00:00:00"
  }
}
```
(Or add user `avalon` via Lampac Admin -> Users.)

Shared password alternative:
```json
"accsdb": {
  "enable": true,
  "shared_passwd": "your_shared_secret"
}
```

#### 2. Environment variables

Add the variables under `environment` in `docker-compose.yml`:

| Variable | When needed | Description |
|---|---|---|
| `LAMPAC_HOST` | Recommended | Lampac base URL, e.g. `http://192.168.1.10:9118` (default: `http://localhost:9118`) |
| `LAMPAC_UID` | Accsdb enabled | Accsdb account ID / personal password (sent as `?uid=`) |
| `LAMPAC_TOKEN` | Optional | Sent as `?token=` |
| `LAMPAC_ACCOUNT_EMAIL` | Optional | Sent as `?account_email=` (also used with `shared_passwd`) |

```yaml
    environment:
      - LAMPAC_HOST=http://lampac:9118
      - LAMPAC_UID=avalon
```

If Accsdb is disabled in Lampac, omit `LAMPAC_UID`, `LAMPAC_TOKEN`, and `LAMPAC_ACCOUNT_EMAIL`.

</details>

## Tech Stack

- **Backend**: Kotlin, Ktor 3 (Netty), `kotlinx-rpc` over WebSockets, Exposed ORM (SQLite by default, PostgreSQL supported), Flyway, Koin.
- **Clients**: Compose Multiplatform sharing UI and state across Desktop (JVM), Web (WasmGC/JS), and Android / Android TV.
- **Video playback**: LibMPV via JNA on Desktop; AndroidX Media3 (with FFmpeg decoder extensions and optional MPV) on Android; browser player (PlaysVideo / HLS / DASH) on Web.
- **UI delivery**: Server-Driven UI (SDUI) slots and screen layouts streamed from the backend and plugins.
- **Plugins**: isolated `URLClassLoader` runtime built on [`avalon-media-card-core-contract`](https://github.com/ensodai/avalon-media-card-core-contract).

Details on system topology and module structure are in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Building from Source

Requires JDK 21+ (and Android SDK for the Android target).

```bash
git clone https://github.com/ensodai/avalon-media-card.git
cd avalon-media-card
cp .env.example .env

# Backend server
./gradlew :server:run

# Desktop client (JVM)
./gradlew :desktopApp:run

# Android release APK
./gradlew :androidApp:assembleRelease

# Web (Wasm) bundle
./gradlew :web:wasmJsBrowserDistribution
```

## License

- **Core server and clients**: [PolyForm Shield License 1.0.0](LICENSE) (free for personal use, self-hosting, and modification; non-compete terms apply).
- **Plugin SDK and base plugins**: [`avalon-media-card-core-contract`](https://github.com/ensodai/avalon-media-card-core-contract) and `basePlugins/` are licensed under [MIT](https://opensource.org/licenses/MIT).

## Disclaimer

Avalon MediaCard is an extensible media catalog and playback framework intended for public domain content (such as Blender Foundation Open Movies) and legally owned personal media hosted on your own infrastructure.

This repository does not host, bundle, index, scrape, or distribute copyrighted content or DRM-circumvention tools. External plugins, P2P connectors, and metadata sources are installed and configured by the user independently. The maintainers assume no liability for how third-party plugins or open API contracts are used on private deployments.
