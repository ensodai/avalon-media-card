# План послойного рефакторинга Avalon Media Card (`REFACTOR_PLAN.md`)

> Рабочий дорожный план по приведению всей кодовой базы к чистоте, строгой типизации и предсказуемой расширяемой архитектуре.

## Зачем и на что опираемся

Проект прошёл этап быстрого прототипирования и накопил типовые проблемы роста: сырые строковые/числовые идентификаторы, размытые границы ответственности (God-классы на 700–1400 строк), дублирующиеся SQL-предикаты в репозиториях, голые `runCatching`, инлайн-инстансы `Json {}` и гонки в тестах.

Нормативная база рефакторинга:
- **Архитектура и кодстайл:** [`CODESTYLE.md`](CODESTYLE.md) (на основе проведённого Deep Research под стек Kotlin `2.4.20+`, Ktor `3.6`, Exposed `1.5`, Koin `4.2`, `kotlinx-rpc` `0.10`, Compose Multiplatform `1.12`).
- **Визуальные и UX-правила UI:** [`DESIGN.md`](DESIGN.md) и [`core:designsystem`](core/designsystem).
- **Принцип внедрения (Strangler & Ratchet):** мы не переписываем весь проект за один гигантский PR. На нулевом этапе включаем автоматические предохранители с `baseline` (храповик: новый код пишется только по стандарту, старый долг не растёт), а затем последовательно зачищаем кодовую базу **снизу вверх по слоям**.

---

## Текущая диагностика кодовой базы (Baseline аудита)

| Модуль / Слой | Объём | Основные проблемы по результатам аудита |
| :--- | :--- | :--- |
| **`avalon-media-card-core-contract`** | `83` файла | `3` крупных файла (`EpisodeMatcher.kt` — 721, `Plugins.kt` — 372, `SlotData.kt` — 325); `1` `CoroutineScope(`; нет `explicitApi()`, `abiValidation`, `ReturnValueChecker` |
| **`:server`** | `146` файлов + `24` теста | `16` файлов `>300` строк (топ: `WatchRoomSession.kt` 1218, `MediaRepository.kt` 998, `TraktDataSyncProvider.kt` 826, `UserStatsRepository.kt` 807, `UserMovieRepository.kt` 736); `33` голых `runCatching`; `9` `CoroutineScope(`; `8` `runBlocking`; `11` прямых `Dispatchers.IO`; `9` инлайн `Json {}`; `5` `System.currentTimeMillis()`; общие имена тестовых БД |
| **`:basePlugins`** | `180` файлов | `15` файлов `>300` строк (топ: `DashboardBlueprints.kt` 1488, `SearchRutubeStreamsUseCase.kt` 806, `HomeFeedPlugin.kt` 739, `AffinityVectorCalculator.kt` 522); `39` `runCatching`; `20` инлайн `Json {}`; `2` `System.currentTimeMillis()` |
| **`:client` + `:core:designsystem`** | `407` + `12` файлов | `55` файлов `>300` строк в `:client` (`WebTvSeasonsSection.kt` 1186, `AdminActionsHandler.kt` 1021, `AdminIntegrationsTab.kt` 847, `Sidebar.kt` 765, `MediaSourceCards.kt` 708) и `6` в `:core:designsystem`; `46 + 6` `runCatching`; `6` `CoroutineScope(` |

---

## Этап 0 — Предохранители сборки и автоматический контроль (Ratchet)

Цель: сделать так, чтобы ни один новый файл или отредактированный класс больше не нарушал [`CODESTYLE.md`](CODESTYLE.md).

- [x] Подключить **Detekt 2.0** в root `build.gradle.kts` и настроить [`config/detekt/detekt.yml`](config/detekt/detekt.yml):
  - Пороги размеров и сложности: `LargeClass` (300 строк), `LongMethod` (40 строк), `CyclomaticComplexMethod` (10), `LongParameterList` (6 параметров).
  - Корутины и ошибки: `GlobalCoroutineUsage`, `SleepInsteadOfDelay`, `InjectDispatcher`, `SwallowedException`, `TooGenericExceptionCaught`.
  - Встроенный `ForbiddenMethodCall` / `ForbiddenImport`: запрет `kotlin.runCatching` в пользу `suspendRunCatching`, `System.currentTimeMillis`, `newSuspendedTransaction`, `kotlinx.datetime.*`, legacy `org.jetbrains.exposed.sql.*`.
  - Сгенерировать стартовые baseline-файлы в `config/detekt/baselines/*-baseline.xml` (чтобы сборка была зелёной с первого дня, а новые нарушения сразу падали).
- [x] Создать JVM-модуль **`:architecture-tests` (Konsist)** для архитектурных правил между модулями и слоями:
  - `commonMain` клиента не содержит `Dispatchers.IO`.
  - Все `*UiState` не содержат `var`-свойств.
  - В production-коде нет `GlobalScope`, `org.jetbrains.exposed.sql.*` и legacy `kotlinx.datetime.Instant`/`Clock`.
  - (Расширение по мере Этапов 1–3: проверка `exposed`/`ktor` вне `infrastructure`, `@SerialName` на `@Serializable` подтипах в контракте, Koin-правила.)
- [ ] В `avalon-media-card-core-contract` включить `explicitApi()`, `abiValidation {}` и `ReturnValueCheckerMode.Full` (при старте Этапа 1).

---

## Этап 1 — Слой контракта (`avalon-media-card-core-contract`)

Цель: закрепить чистую систему типов и бинарно совместимый SPI для сервера, клиента и плагинов.

- [x] **Типизация ID и кодов стандартов:**
  - Провести инвентаризацию сырых `String`/`Int` идентификаторов, статусов и ISO-кодов в `contract/model/`, `contract/slot/`, `contract/rpc/`.
  - Ввести `@JvmInline value class` для доменных ID (`MediaId`, `UserId`, `WatchRoomId`, `PluginId`, `SlotId`), `Iso639LanguageCode`, `Iso3166CountryCode` и `sealed interface ExternalMediaId` (с проверками в `init` и `parseOrNull`).
- [x] **Nullability и дефолты:**
  - Заменить группы взаимосвязанных `T?` полей в доменных состояниях на `sealed interface`.
  - Вычистить хардкодные дефолты из доменных моделей (оставляя дефолты только в wire-моделях для совместимости плагинов с явным комментарием).
- [x] **SDUI, полиморфизм и ошибки RPC:**
  - Перевести полиморфные иерархии `SlotData`, `LayoutNode`, `Action` на `@JsonClassDiscriminator("kind")` + `polymorphicDefaultDeserializer` (`Unsupported` fallback).
  - Ввести общий `ContractJson` и `@Serializable sealed interface RpcOutcome<out T, out E>` для `@Rpc`-методов (безопасность на `WasmJs`).
- [x] **Декомпозиция крупных файлов контракта:**
  - Разбить `EpisodeMatcher.kt` (`721` строка) и `Plugins.kt` (`372` строки) на компактные логические файлы/интерфейсы; убрать неконтролируемый `CoroutineScope(`.
- [x] Верифицировать `:checkKotlinAbi` и полную совместимость со всеми плагинами/клиентом/сервером (`./gradlew compileAll :server:build`).

---

## Этап 2 — Серверная инфраструктура (`:server` core & database)

Цель: закрыть инфраструктурные риски (SQLite locks, блокировки Netty, утечки скоупов, ошибки, тестовые гонки).

- [x] **Обновление Exposed до `1.5.1+`** (закрытие SQL-инъекций `EXPOSED-1093` и утечек соединений при отмене `suspendTransaction` `EXPOSED-790`).
- [x] **Изоляция диспетчеров (`AppDispatchers`):**
  - Выделить `dbWrite` (`limitedParallelism(1, "sqlite-writer")`), `dbRead`, `pluginIo`, `mediaIo` и вычистить `11` прямых `Dispatchers.IO`.
- [x] **SQLite read/write пулы и схема Exposed:**
  - Раздельные `writePool` (`maximumPoolSize = 1`, `TransactionMode.IMMEDIATE`) и `readPool`, однократная активация `WAL` на старте, глобальный `queryTimeout`.
  - Перевести строковые/примитивные колонки в таблицах (`MediaCountryTable`, `MediaTable`, `UserMovieTable`, `WatchRoomTable` и др.) на переиспользуемые `ColumnTransformer` (`MediaId`, `UserId`, `Iso3166CountryCode`, `DbCodeEnumTransformer`).
  - Исключить внешний HTTP/Plugin I/O внутри транзакций БД.
- [x] **Корутины, ошибки и время:**
  - Внедрить `BackgroundWorkerSupervisor` вместо `9` локальных `CoroutineScope(` и упорядочить остановку в `Application.kt` (`ApplicationStopping` -> дренирование воркеров; `ApplicationStopped` -> закрытие плагинов и пулов без `ClosedScopeException`).
  - Заменить `33` голых `runCatching` на `suspendRunCatching` + `DomainResult` + единый маппинг в `StatusPages`.
  - Вычистить `9` инлайн `Json {}` на `ContractJson` / `ExternalApiJson` и `5` `System.currentTimeMillis()` на внедряемый `kotlin.time.Clock`.
- [x] **Тестовый контур (`server/src/test`):**
  - Перевести `testApplication` на `install(KoinIsolated)`.
  - Заменить общие жёсткие имена тестовых БД (`test_widget_avalon.db` и аналоги) на уникальные временные файлы/пулы с очисткой в `@AfterTest`.

---

## Этап 3 — Серверные фичи (вертикальная зачистка по одной)

Цель: убрать God-классы на 700–1200 строк и смешение слоёв `Exposed` / `Ktor` / `Domain` / `SDUI`.

Порядок фич (от самого критичного и запутанного к простому):
1. [x] **`watchparty`:** разгрузить `WatchRoomSession.kt` (`1218` строк) — вынести логику состояния/таймеров/синхронизации/TorrServer keepalive в отдельные сфокусированные классы.
2. [x] **`stats`:** разгрузить `UserStatsRepository.kt` (`807` строк) и вынести расчётную логику в `UserStatsService`; зафиксировать единый источник истины (Single Source of Truth) для критерия просмотренного тайтла.
3. [x] **`catalog` / `tmdb`:** разгрузить `MediaRepository.kt` (`998` строк) — разделить чтение/запись метаданных, сезонов/эпизодов и персон; вынести общие `RowMapper`.
4. [x] **`sync`:** декомиссионировать неиспользуемую Trakt-синхронизацию (`TraktDataSyncProvider`, `SyncWorker`, `IntegrationSyncService`, `processors/*`), убрать фоновый запуск и UI-секцию Trakt при сохранении миграций БД и плагина `trakt-metadata-plugin`.
5. [x] **`library`:** разгрузить `UserMovieRepository.kt` (`736` строк) — разбить фильтрацию, синхронизацию и прогресс, убрать дублирование запросов.
- [x] Перенести фичи в структуру `feature/<name>/{api, application, domain, infrastructure, sdui, di}` с `internal` по умолчанию для `infrastructure` и `sdui`.

---

## Этап 4 — Плагины (`:basePlugins`)

Цель: привести плагины к единому контракту, убрать дубли JSON и нестабильные `runCatching`.

- [x] Заменить инлайн `Json {}` на `ContractJson` / `ExternalApiJson` (`10` вхождений в `:basePlugins`).
- [x] Вычистить `39` голых `runCatching`, `2` `System.currentTimeMillis()` и прямой `Dispatchers.IO`.
- [x] Декомпозировать крупные классы:
  - `DashboardBlueprints.kt` (`1488` строк) — оставлен цельным DSL-реестром по согласованию с владельцем проекта;
  - `SearchRutubeStreamsUseCase.kt` (`806` строк) -> `RutubeVideoMatcher` + `RutubeQueryBuilder` + `RutubeSeasonSearchCoordinator` + `RutubeSeasonReleaseBuilder` (baseline вычищен);
  - `HomeFeedPlugin.kt` (`739` строк) -> `HomeFeedActions` + `DynamicFeedStateManager` + `HomeFeedMapper` + `HomeFeedSlotFactory` + `SearchSlotFactory` (baseline обнулён);
  - `AffinityVectorCalculator.kt` (`522` строки) -> `AffinityMediaCache` + `AffinityScoreAccumulator` + `AffinityVectorCalculator` (убран из baseline).
- [x] Проверить детерминизм плагинных тестов (`MockEngine` в `lampac`/`recommendation`, `@Ignore` на ручных live-проверках).

---

## Этап 5 — Дизайн-система и Клиент (`:core:designsystem` → `:client`)

Цель: лёгкий, предсказуемый Compose UI по [`DESIGN.md`](DESIGN.md) без лагов на WasmJs и с надёжным фокусом на Android TV.

- [x] **`:core:designsystem`:**
  - Вычистить `6` `runCatching`; разбить крупные файлы (`AvalonOverlays.kt` -> `AvalonModalOverlays` + `AvalonMenus`, `AvalonPrimitives.kt` -> `AvalonTextAndIcon` + `AvalonSurfaceAndCard` + `AvalonFoundationControls`, `AvalonControls.kt` -> `AvalonTabsAndBadges` + `AvalonCarousel`, `AvalonButtons.kt` + `AvalonButtonTokens`, `AvalonInteractive.kt` + `AvalonInputModality`) по компонентам.
  - Проверить все интерактивные компоненты на единый D-Pad фокус (`AvalonSwitch` переведён на `avalonInteractive`, `AvalonCarousel` использует `focusRestorer()` + `focusGroup()`, медиа-карточки и кнопки проверены).
- [x] **`:client`:**
  - Настроен `compose_stability.conf` для стабильности моделей контракта, `Uuid` и `Instant`; сняты и проинспектированы Compose Stability Reports (`*-composables.txt`).
  - Убраны все `runCatching` (заменены на `safeRequestFocus()`) и локальные `CoroutineScope` приведены к `SupervisorJob()` + `release()` / отмене.
  - Вынесена бизнес-логика и преобразования из `@Composable` в хелперы/ViewModel в рефакторинге UI-компонентов (включая `partitionSidebarItems`, `resolveLibraryModeMetrics`, `buildHeatmapWeekModels`).
  - Декомпозированы крупнейшие экраны и хендлеры (`WebTvSeasonsSection.kt`, `AdminActionsHandler.kt`, `AdminIntegrationsTab.kt`, `Sidebar.kt`, `MediaSourceCards.kt`, `LibraryCountersCard.kt`, `ActivityHeatmapCard.kt`, `WebActionToolbar.kt`, `WatchPartyActionsHandler.kt`), `client-baseline.xml` сокращён с `1967` до `1451` `<ID>`.
  - Все 21 экранных `*ViewModel` проверены и соответствуют единому шаблону `BaseViewModel` / `SduiViewModel` (`private val _viewState = MutableStateFlow` -> `val viewState: StateFlow<S>`).

---

## Этап 6 — Финализация

- [x] Добить остатки `*-baseline.xml` и удалить оставшиеся baseline-файлы:
  - Все 16 baseline-файлов (`server-baseline.xml`, `client-baseline.xml` и плагины) полностью вычищены и удалены; каталог `config/detekt/baselines/` пуст.
  - Все модули (`:server`, `:client`, `:core:designsystem`, `:avalon-media-card-core-contract`, все плагины) проходят `detekt` с `0` замечаний без ослабления `config/detekt/detekt.yml`.
- [x] Включить `allWarningsAsErrors = true` для `avalon-media-card-core-contract` и `:server` (включая `koinCompiler { userLogs = false }` и очистку всех предупреждений компилятора Kotlin в `:server`).
- [x] Прогнать полный цикл проверки: `./gradlew compileAll detekt :server:build :architecture-tests:test :client:jvmTest --tests "org.ensodai.avalonmediacard.SharedCommonTest" --tests "org.ensodai.avalonmediacard.SharedLogicDesktopTest" --tests "org.ensodai.avalonmediacard.core.player.*"`.
