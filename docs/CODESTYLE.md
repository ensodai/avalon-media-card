# Инженерный стандарт архитектуры и кодстайла Avalon Media Card

Настоящий документ задаёт единый нормативный стандарт проектирования, типизации, декомпозиции, работы с данными и конкурентности для мультиплатформенной кодовой базы **Avalon Media Card** (`avalon-media-card-core-contract`, `:server`, `:client`, `:core:designsystem`, `:desktopApp`, `:androidApp`, `:web`, `:basePlugins:*`).

Стек проекта: **Kotlin 2.4.20+ (K2)**, `kotlinx.coroutines` 1.11+, `kotlinx.serialization`, `kotlinx-rpc` 0.10+, **Ktor 3.6** (Netty), **Koin 4.2** + Koin Compiler Plugin, **Exposed 1.5.1+** (SQLite / PostgreSQL) + **Flyway**, **Compose Multiplatform 1.12** (Android, Android TV, Desktop JVM, WasmJs).

Четыре несущие опоры стандарта:
1. **Невалидные состояния непредставимы на уровне системы типов** (*Make Illegal States Unrepresentable*).
2. **Бинарный ABI контракта между хостом и JAR-плагинами защищён компилятором**.
3. **Блокирующий JDBC / File / Plugin I/O жёстко изолирован** от Netty event loop и корутинного планировщика.
4. **Бизнес-ошибки выражаются в типах результата**, а не через проглатывание исключений или тихие `null`.

Каждое правило сформулировано в нотации:
- **`MUST` / `MUST NOT`** — строгое требование, нарушение считается дефектом и блокирует ревью.
- **`SHOULD` / `SHOULD NOT`** — рекомендуемый стандарт, отступление требует явного обоснования в комментарии или PR.

---

## Оглавление

1. [Базовый профиль компилятора и инструментов](#1-базовый-профиль-компилятора-и-инструментов)
2. [Оформление кода, импорты и локальные правила стиля](#2-оформление-кода-импорты-и-локальные-правила-стиля)
3. [Строгая типизация домена, БД и контрактов](#3-строгая-типизация-домена-бд-и-контрактов)
4. [Работа с nullability, дефолтами и конфигурацией](#4-работа-с-nullability-дефолтами-и-конфигурацией)
5. [Декомпозиция и ответственность классов (Clean Architecture)](#5-декомпозиция-и-ответственность-классов-clean-architecture)
6. [SDUI, контракт с JAR-плагинами и Compose Multiplatform](#6-sdui-контракт-с-jar-плагинами-и-compose-multiplatform)
7. [Корутины, Exposed 1.5 и SQLite/Flyway на сервере](#7-корутины-exposed-15-и-sqliteflyway-на-сервере)
8. [Обработка ошибок, @Rpc и HTTP-граница](#8-обработка-ошибок-rpc-и-http-граница)
9. [Тестирование и изоляция среды](#9-тестирование-и-изоляция-среды)
10. [Иерархия пакетов, антипаттерны и план рефакторинга](#10-иерархия-пакетов-антипаттерны-и-план-рефакторинга)
11. [Чек-лист перед коммитом и PR](#11-чек-лист-перед-коммитом-и-pr)

---

## 1. Базовый профиль компилятора и инструментов

Стандарт опирается на автоматическую верификацию при сборке, а не только на ручной контроль в ходе ревью.

| Компонент / Инструмент | Целевая версия / Режим | Модули | Инженерная гарантия |
| :--- | :--- | :--- | :--- |
| **Kotlin K2 + Gradle** | `2.4.20+` (JDK `17+` для демона сборки) | Все | Стабильные `explicit backing fields`, `kotlin.uuid.Uuid`, `kotlin.time.Instant`/`Clock`, `StackTraceRecoverable`, оптимизации WasmJs |
| **Explicit API Mode** | `explicitApi()` (`ExplicitApiMode.Strict`) | `avalon-media-card-core-contract` | Исключает случайную публикацию `internal`-деталей и неявно выведенных типов возврата в ABI плагинов |
| **KGP ABI Validation** | `abiValidation {}` (`checkKotlinAbi`) | `avalon-media-card-core-contract` | Ловит бинарные поломки сигнатур, включая name mangling `value class`, до релиза плагинов |
| **Unused Return Value Checker** | `ReturnValueCheckerMode.Full` (`main`), `Disabled` (`test`) | `core-contract`, `:server`, `:client` | Запрещает молча игнорировать возвращённые `DomainResult` и `RpcOutcome` |
| **Exposed ORM/DSL** | `1.5.1+` (пакеты `org.jetbrains.exposed.v1.*`) | `:server` | Закрывает SQL-инъекцию CVE-2026-108474 (`EXPOSED-1093`) и утечку соединений при отмене `suspendTransaction` (`EXPOSED-790`) |
| **Koin + Compiler Plugin** | Koin `4.2.2+`, Compiler Plugin `1.2.1+` (`strictSafety`) | `:server`, `:client`, `:desktopApp` | Проверка полного графа DI на точках входа на этапе компиляции |
| **Detekt 2.0 + detekt-rules-koin** | `2.0.0-alpha+` (K2 Analysis API) | Все | Контроль сложности, размера классов, `GlobalScope`, блокировок, глотания исключений, правил Koin |
| **Konsist** | Тесты архитектуры (JVM `:architecture-tests`) | Все исходники KMP | Автоматическая проверка границ слоёв, фиче-пакетов и запрещённых импортов в CI |

> **Примечание по IDE:** при работе с `kotlinx-rpc` в IntelliJ IDEA / Android Studio требуется плагин Kotlin External FIR Support (KEFS). В IDE 2026.1 (сборка 261) зафиксирован дефект `KT-84711` с пропаданием сгенерированных символов после правки файла (актуально до выхода 2026.1.1+); сама Gradle-сборка работает штатно.

---

## 2. Оформление кода, импорты и локальные правила стиля

### 2.1. Импорты и ссылки на типы
- Все `import`-директивы **MUST** располагаться строго в самом верху файла сразу после объявления `package`.
- Использование полных квалифицированных имён (`org.jetbrains.exposed.v1.core...`, `kotlinx.coroutines...`) внутри тел классов, функций или параметров **MUST NOT** допускаться, за исключением редкого разрешения конфликта двух одноимённых классов в одном файле.
- Неиспользуемые импорты удаляются перед коммитом.

### 2.2. Иммутабельность и локальные переменные
- По умолчанию **MUST** использоваться `val`.
- Использование `var` допустимо только для счётчиков/аккумуляторов в узкой локальной области метода или UI-состояния в `@Composable` (`remember { mutableStateOf(...) }`) и **MUST NOT** использоваться в полях доменных моделей и `*UiState`.
- Публичные свойства и возвращаемые значения коллекций **MUST** иметь read-only типы (`List<T>`, `Set<T>`, `Map<K, V>`), но никогда `MutableList`/`MutableMap`/`ArrayList`.

### 2.3. Поток управления и глубина вложенности
- Используйте **ранние возвраты (`guard clauses`)** в начале функции для обработки невалидных входов и пустых состояний.
- Глубина вложенности (`if`/`when`/`for`) в методе **SHOULD NOT** превышать **3 уровня** (никакого «Arrow Code»).
- Для нетривиальных однородных вариантов используйте таблицы отображения (`Map<K, V>`, `when`-маппер), а не каскад из `if / else if`.

### 2.4. Запрет дублирования и принцип единого источника истины (*Single Source of Truth*)
- Если два блока логики внутри одного модуля или в двух соседних методах выполняют одинаковое преобразование или одинаковый SQL-предикат — они **MUST** быть вынесены в одну общую функцию/политику.
- **Один источник истины для доменных критериев:** если понятие «просмотренный тайтл» определяется как `status == COMPLETED || progressSeconds >= WATCHED_PROGRESS_THRESHOLD || hasWatchedEpisode`, этот предикат **MUST** быть определён в одном месте. Запрещено копировать его в разные репозитории (это гарантированно ведёт к расхождению цифр на экране статистики, библиотеки и фильтров).

### 2.5. Документация и комментарии
- Публичные доменные модели, интерфейсы репозиториев/сервисов, воркеры и нестандартные UI-компоненты **SHOULD** иметь краткий KDoc.
- Комментарии внутри кода объясняют **почему** (инвариант, обход бага библиотеки, причина задержки/ограничения), а не пересказывают **что** делает строка кода.
- Все имена классов, функций, переменных и ключей БД пишутся на грамотном английском языке (`camelCase`, константы — `UPPER_SNAKE_CASE`).

---

## 3. Строгая типизация домена, БД и контрактов

### 3.1. Таксономия доменных типов
Сырые примитивы (`String`, `Int`, `Long`) **MUST NOT** использоваться в доменных моделях, контрактах сервисов и сигнатурах репозиториев для идентификаторов, кодов стандартов, статусов, ролей и файловых/сетевых путей.

Использование `typealias` для идентификаторов (`typealias MediaId = String`) **MUST NOT** допускаться — оно не даёт типобезопасности на этапе компиляции.

| Категория данных в Avalon Media Card | Нормативный тип | Инварианты и обоснование |
| :--- | :--- | :--- |
| Внутренние ID (`MediaId`, `UserId`, `WatchRoomId`, `PluginId`, `SlotId`) | `@JvmInline value class` поверх `kotlin.uuid.Uuid` или `String` | Номинальная типобезопасность без аллокаций в мономорфных вызовах; валидация в `init` или фабрике |
| Внешние ID провайдеров (`TMDB`, `IMDb`, `Trakt`, `InfoHash`) | `sealed interface ExternalMediaId` с типизированными подтипами | Исключает отправку IMDb-кода (`tt1375666`) в числовой TMDB-эндпоинт |
| ISO-коды (`Iso639LanguageCode`, `Iso3166CountryCode`) | `@JvmInline value class` с приватным конструктором и нормализацией в `parseOrNull`/`of` | Гарантирует канонический регистр (`"ru"`, `"US"`), исключает смешение форматов |
| Конечные перечисления без уникальных полей (`MediaStatus`, `PartyRole`, `MediaType`) | `enum class` с явным стабильным `val dbCode: String` и `@SerialName` | Исчерпывающий `when`; переименование константы Kotlin не ломает БД и JSON |
| Состояния с разной полезной нагрузкой (`TorrentStreamState`, `SlotState`, `PlaybackState`) | `sealed interface` (по умолчанию) или `sealed class` (только при общем состоянии) | Делает невозможные комбинации полей непредставимыми |
| Файловые и потоковые пути (`StreamUri`, `MediaStoragePath`, `MagnetUri`) | `@JvmInline value class` с проверкой схемы и защитой от path traversal (`..`, `\u0000`) | Исключает передачу относительного/опасного пути в стриминг или файловый прокси |
| Время и физические величины | `kotlin.time.Duration`, `kotlin.time.Instant`, `@JvmInline value class BitrateKbps` | Полный отказ от `timeoutMs: Long`, `System.currentTimeMillis()` и устаревшего `kotlinx.datetime.Instant` |

**Выбор между `sealed interface` и `sealed class`:** по умолчанию в домене и `core-contract` **SHOULD** использоваться `sealed interface` (не навязывает наследование, допускает `data object` и `value class`). К `sealed class` переходят только тогда, когда все подтипы разделяют общее поле с backing field или защищённую базовую логику.

**Правило валидации `value class`:**
- Блок `init { require(...) }` **SHOULD** проверять жёсткие структурные инварианты (тогда они сработают даже при десериализации недоверенного JSON).
- Для пользовательского ввода и внешних API **MUST** предоставляться безопасная фабрика `parseOrNull(raw: String): T?`.

```kotlin
// ПЛОХО: «примитивная одержимость» — аргументы легко перепутать, форматы не проверяются
data class WatchHistoryEntry(
    val id: String,
    val userId: String,
    val mediaId: String,
    val externalProvider: String, // "tmdb", "TMDB" или "imdb"?
    val externalId: String,       // "27205" или "tt1375666"?
    val audioLang: String,        // "ru", "RU", "ru-RU"?
    val status: String,           // "watching" или "IN_PROGRESS"?
    val role: String              // "host" или "viewer"?
)
suspend fun syncExternalItem(provider: String, externalId: String, userId: String, lang: String)
```

```kotlin
// ХОРОШО: номинальные value-классы, закрытая иерархия внешних ID и строгие enum
@Serializable
@JvmInline
public value class MediaId(public val value: Uuid) {
    public companion object {
        public fun generate(): MediaId = MediaId(Uuid.generateV7())
        public fun parseOrNull(raw: String): MediaId? = Uuid.parseOrNull(raw)?.let(::MediaId)
    }
}

@Serializable
@JvmInline
public value class UserId(public val value: Uuid)

@Serializable
@JvmInline
public value class Iso3166CountryCode private constructor(public val value: String) {
    public companion object {
        private val CODE_REGEX = Regex("^[A-Z]{2}$")

        public fun parseOrNull(raw: String): Iso3166CountryCode? {
            val normalized = raw.trim().uppercase()
            return if (CODE_REGEX.matches(normalized)) Iso3166CountryCode(normalized) else null
        }

        public fun of(raw: String): Iso3166CountryCode =
            requireNotNull(parseOrNull(raw)) { "Invalid ISO 3166-1 alpha-2 country code: '$raw'" }
    }
}

@Serializable
@JsonClassDiscriminator("provider")
public sealed interface ExternalMediaId {
    @Serializable
    @SerialName("tmdb")
    public class Tmdb(public val id: Int, public val type: EntityType) : ExternalMediaId {
        init {
            require(id > 0) { "TMDB id must be positive: $id" }
        }
        override fun equals(other: Any?): Boolean = other is Tmdb && id == other.id && type == other.type
        override fun hashCode(): Int = 31 * id + type.hashCode()
    }

    @Serializable
    @SerialName("imdb")
    public class Imdb(public val code: String) : ExternalMediaId {
        init {
            require(code.startsWith("tt") && code.length >= 9) { "Invalid IMDb code: $code" }
        }
        override fun equals(other: Any?): Boolean = other is Imdb && code == other.code
        override fun hashCode(): Int = code.hashCode()
    }
}

@Serializable
public enum class PartyRole(public val dbCode: String) {
    @SerialName("host") HOST("host"),
    @SerialName("moderator") MODERATOR("moderator"),
    @SerialName("viewer") VIEWER("viewer");

    public companion object {
        private val byCode = entries.associateBy(PartyRole::dbCode)
        public fun fromDbCodeOrNull(code: String): PartyRole? = byCode[code]
    }
}
```

### 3.2. Подводные камни `value class` в KMP, плагинах, RPC, R8 и Koin
1. **JVM Name Mangling и JAR-плагины:** на JVM компилятор боксит `@JvmInline value class` при использовании через интерфейс, в generic-коллекциях/обёртках (`List<MediaId>`, `DomainResult<MediaId, ...>`) и в `MediaId?`. Для предотвращения коллизий сигнатур к методам добавляется хеш-суффикс. Замена `String` на `MediaId` или смена внутреннего типа (`String` -> `Uuid`) в публичном SPI ломает ранее скомпилированные JAR-плагины (`NoSuchMethodError`). Любые правки в `avalon-media-card-core-contract` **MUST** проверяться ABI-валидацией (`checkKotlinAbi`).
2. **Ручные `KSerializer` для `value class`:** используйте **только** `encodeInline` / `decodeInline` без бизнес-логики внутри сериализатора (компилятор может обойти сериализатор в unboxed-позиции).
3. **Ключи `Map<K, V>` в JSON:** ключами `Map` в `core-contract` **MUST** быть только `enum class`, `String` или `value class` поверх примитива. Режим `allowStructuredMapKeys` **MUST** оставаться `false`. **MUST NOT** совмещать `value class` поверх `Map` с полиморфной `sealed`-иерархией (баг декодирования дискриминатора).
4. **Ограничения `kotlinx-rpc` 0.10:** потоки в `@Rpc` поддерживают только холодный `Flow<T>` (не `StateFlow`/`SharedFlow`); метод сервера, возвращающий `Flow<T>`, **MUST NOT** быть `suspend`, и `Flow<T>` **MUST** быть типом возврата верхнего уровня, а не полем обёртки.
5. **Android R8 Full Mode:** в `core-contract` **MUST NOT** добавляться широкие `-keep class kotlinx.** { *; }`. Поставляется узкий `consumer-rules.pro` только для пакета `org.ensodai.avalonmediacard.contract.**`.
6. **Koin 4.2 и `parametersOf`:** передача `value class` в `parametersOf` (например, `MediaId` во `ViewModel`) предотвращает коллизию однотипных фабрик (`String -> String`). Однако `value class` **MUST NOT** регистрироваться как самостоятельные Koin-бины конфигурации (`single<ApiKey>`) — конфиги всегда группируются в иммутабельные `data class` (`TmdbConfig`, `SqlitePoolConfig`).

### 3.3. Строгая типизация колонок в Exposed 1.5 и Flyway
- Все таблицы и запросы в `:server` **MUST** использовать пакеты `org.jetbrains.exposed.v1.*` (версии `1.5.1+`).
- **Первичные ключи на `kotlin.uuid.Uuid`:** новые и событийные таблицы используют `UuidTable` / `uuid()` с генерацией `Uuid.generateV7()` до вставки (локальность B-tree индексов), а `Uuid.generateV4()` — только для непредсказуемых токенов и инвайтов.
- **`ColumnTransformer` vs `ColumnType`:**
  - Если доменный тип (`value class`, `enum`) ложится на стандартный SQL-тип (`UUID`, `VARCHAR`, `INTEGER`, `BIGINT`), **MUST** использоваться переиспользуемый `ColumnTransformer` (`.transform(...)`, `.nullTransform(...)`, `.nonNullTransform(...)`).
  - Кастомный `ColumnType` пишется только для нестандартного физического представления БД (например, бинарный `BLOB` для `FloatArray` вкусовых векторов).
- **Перечисления и JSON:**
  - `enumeration(...)` (целочисленный ordinal) **MUST NOT** использоваться — перестановка элемента enum тихо портит данные в БД. Используйте `varchar(...).transform(DbCodeEnumTransformer(...))` со стабильным `dbCode` + `CHECK`-ограничением в миграции Flyway (либо `enumerationByName` для простых внутренних enum).
  - В общих таблицах SQLite + PostgreSQL **MUST** использоваться `json(...)`, но не `jsonb(...)` (в SQLite вызов `jsonb` падает).
- **DSL по умолчанию и запрет утечки сущностей:** репозитории **SHOULD** использовать Exposed DSL (прямой контроль `JOIN` и колонок, массовые вставки через `batchInsert` / `upsert`). DAO-сущности, если применяются, **MUST NOT** покидать слой репозитория.

```kotlin
// ХОРОШО: переиспользуемые трансформеры в Exposed 1.5 для value class и dbCode-перечислений
internal object MediaIdTransformer : ColumnTransformer<Uuid, MediaId> {
    override fun wrap(value: Uuid): MediaId = MediaId(value)
    override fun unwrap(value: MediaId): Uuid = value.value
}

internal class DbCodeEnumTransformer<E : Enum<E>>(
    private val toCode: (E) -> String,
    private val fromCode: (String) -> E?,
    private val typeName: String
) : ColumnTransformer<String, E> {
    override fun wrap(value: String): E =
        fromCode(value) ?: error("Unknown DB code '$value' for enum $typeName")

    override fun unwrap(value: E): String = toCode(value)
}

internal fun Table.mediaId(name: String): Column<MediaId> =
    uuid(name).transform(MediaIdTransformer)

internal fun Table.partyRole(name: String): Column<PartyRole> =
    varchar(name, length = 24).transform(
        DbCodeEnumTransformer(PartyRole::dbCode, PartyRole::fromDbCodeOrNull, "PartyRole")
    )
```

**Правила Flyway и эволюции схемы:**
1. Запрещено изменять уже применённые файлы `V<N>__<description>.sql` — исправления идут только новой версией `V<N+1>__...sql`.
2. Каждая новая таблица или колонка в `AllDatabaseTables` (`DatabaseTablesRegistry`) **MUST** сопровождаться соответствующей Flyway-миграцией — `DatabaseFactory` валидирует совпадение схемы через `MigrationUtils` на старте.
3. Любой SQLite-скрипт с пересборкой таблицы (`_new` -> копирование -> `DROP` -> `RENAME`) или `PRAGMA journal_mode = WAL` **MUST** сопровождаться `<migration>.sql.conf` (`executeInTransaction=false`), переключать `PRAGMA foreign_keys` строго вне транзакции, оборачивать миграцию в `BEGIN IMMEDIATE ... COMMIT` и заканчиваться проверкой `PRAGMA foreign_key_check;`.

---

## 4. Работа с nullability, дефолтами и конфигурацией

### 4.1. Граница между `T?` и `sealed interface`
`T?` выражает строго одно утверждение: **одно независимое свойство** может отсутствовать без влияния на остальные поля. Как только в модели появляются два или более логически связанных nullable-поля, её **MUST** заменить на `sealed interface`.

| Критерий | Допустимо `T?` | Обязательно `sealed interface` |
| :--- | :--- | :--- |
| Характер поля | Независимый опциональный атрибут (`tagline: String?`, `backdropUrl: ImageUrl?`) | Группа коррелирующих полей (состояние буферизации торрента, `SlotState`, статус синхронизации) |
| Слой системы | Внешний REST DTO (TMDB / Trakt), где API может вернуть `null` | Внутренний домен `:server`, `*UiState`, события Watch Party, `SlotState` |
| Семантика отсутствия | Однозначная («слоган у фильма отсутствует») | Двусмысленная (`null` = «загрузка», «ошибка» или «не найдено»?) |

### 4.2. Политика значений по умолчанию и конфигурация `Json`
Хардкод значений по умолчанию в доменных моделях скрывает забытый маппинг при добавлении новых полей, ломает Koin constructor DSL (`singleOf` игнорирует дефолты) и меняет байткод-сигнатуры методов в `core-contract`.

| Зона кодовой базы | Значения по умолчанию | Нормативное условие |
| :--- | :--- | :--- |
| Доменные модели, `Service`, `Repository` | **ЗАПРЕЩЕНЫ (`MUST NOT`)** | Все поля передаются явно; сценарии создания выносятся в именованные фабрики (`WatchRoom.createNew(...)`) |
| Внешние REST DTO и wire-модели `core-contract` | **ТОЛЬКО для wire-совместимости** | Для новых опциональных полей при эволюции контракта; переименование ключей через `@JsonNames` |
| Публичные функции `core-contract` (SPI) | **Только с `@IntroducedAt` или ручным overload** | Не используйте простое добавление дефолта в публичную функцию без версионной перегрузки |
| Compose `@Composable` и тестовые фикстуры | **РАЗРЕШЕНЫ** | `modifier: Modifier = Modifier`, дизайн-токены и фабрики фикстур строго в `test`-сорссетах |

**Два переиспользуемых синглтона `Json`:** создание `Json { ... }` внутри функций/запросов **MUST NOT** допускаться. В проекте используются строго два конфига:
- `ContractJson` (RPC / SDUI / Плагины): `encodeDefaults = true`, `ignoreUnknownKeys = true`, `explicitNulls = true`, `coerceInputValues = false`, `classDiscriminator = "kind"`.
- `ExternalApiJson` (TMDB / Trakt): `encodeDefaults = false`, `ignoreUnknownKeys = true`, `explicitNulls = false` (с обязательным `= null` на nullable-полях, никогда non-null дефолт на `T?`), `coerceInputValues = true`.

### 4.3. Константы, пороги, тайминги и конфигурация
Внутри бизнес-методов, SQL-запросов, воркеров и UI **MUST NOT** использоваться «магические» числа и строки (`delay(5000)`, `ratio >= 0.9`, `take(6)`). Они распределяются по трём слоям:
1. **Runtime Config:** порты, размеры пулов, таймауты плагинов, квоты TMDB, пороги зачёта просмотра — хранятся в конфигурации Ktor / env, мапятся в иммутабельный `data class` с `init { require(...) }` и инжектируются через конструктор.
2. **Время и интервалы:** только `kotlin.time.Duration` и внедряемый `kotlin.time.Clock` (абсолютный запрет `System.currentTimeMillis()`, `java.time.Instant.now()` и прямого `Clock.System.now()` внутри бизнес-логики).
3. **Compile-time инварианты схемы/протокола:** длины колонок, имена дискриминаторов, префиксы ID — объявляются как `internal const val` рядом со схемой/контрактом. Глобальные файлы-свалки `Constants.kt` **MUST NOT** создаваться.

---

## 5. Декомпозиция и ответственность классов (Clean Architecture)

### 5.1. Матрица ролей, зависимостей и регистрации в Koin 4.2

| Роль класса | Единственная ответственность | Разрешённые зависимости | Строго ЗАПРЕЩЕНО внутри | Регистрация в Koin |
| :--- | :--- | :--- | :--- | :--- |
| **`*Repository`** | Чтение/запись в БД через Exposed 1.5 DSL, `withContext(dbDispatcher)` и `suspendTransaction` | `Database`, `AppDispatchers`, таблицы Exposed, `RowMapper` | Бизнес-правила, HTTP-вызовы, сборка SDUI, возврат `ResultRow` / DAO Entity | `@Single` (stateless) |
| **`*Service` / `*UseCase`** | Доменные инварианты, координация репозиториев и политик, расчёт статистики/рекомендаций | Репозитории, политики, `Clock`, адаптеры плагинов | Импорты `exposed.*`, `io.ktor.*`, сборка `SlotData` / `LayoutNode` | `@Factory` (исключает утечку состояния между вызовами) |
| **`*Mapper`** | Чистое детерминированное преобразование `DTO <-> Domain <-> Row / Slot` | Другие чистые мапперы, словари | Любой I/O, `suspend`, `Clock`, глобальное состояние | `internal object` / top-level функции / `@Factory` |
| **`*SlotFactory` / `*Presenter`** | Проекция доменных read-моделей и `ClientCapabilities` в `SlotData` / `LayoutNode` | Сервисы чтения, локализация, токены контракта | Прямой SQL, бизнес-мутации, импорты `androidx.compose.*` | `@Factory` |
| **`*Worker`** | Расписание, батчинг, backoff-паузы, управляемый цикл в фоне | Доменные сервисы, `Clock`, конфиг интервалов | Бизнес-логика и SQL прямо в цикле, `GlobalScope`, `Thread.sleep` | `@Single` под управлением supervisor |
| **`*PluginAdapter` / `PluginManager`** | Изоляция JAR (URLClassLoader), таймауты, буфер `Flow`, перехват падений плагина | `core-contract` SPI, `pluginIo`, конфиг таймаутов | Проброс сырых исключений плагина, доступ плагина к классам `:server` | `@Single` (менеджер) + lifecycle плагина |
| **`*ViewModel`** | Хранение `StateFlow<UiState>`, обработка UI-интентов, одноразовые эффекты, сбор RPC | RPC-клиенты / клиентские репозитории, `AppDispatchers` | Прямые HTTP-вызовы, парсинг сырого JSON, тяжёлая бизнес-логика, `Dispatchers.IO` в `commonMain` | `viewModelOf` / `@KoinViewModel` (**НИКОГДА `@Single`**) |

### 5.2. Измеримые критерии декомпозиции и защита от оверинжиниринга
Решение о выделении нового класса принимается по формальным признакам, а не по интуиции:
1. **Пороги сложности (Detekt 2.0):** класс `> 300` строк (`LargeClass`), метод `> 40` строк (`LongMethod`), цикломатическая сложность `> 10` (`CyclomaticComplexMethod`), более `6` параметров конструктора (`LongParameterList`; для `@KoinViewModel`, `@Composable` и `@Serializable` ограничение не применяется, чтобы `ViewModel` могли инжектировать нужное число `UseCase`).
2. **Разные оси изменения:** класс **MUST** расщепляться, если он одновременно импортирует `exposed.v1.*` и `ktor.client.*`, либо одновременно считает аналитику и собирает `SlotData`.
3. **Изоляция доменов отказов:** любой внешний I/O со своим таймаутом и политикой ретраев (TMDB, Trakt, TorrServer, JAR-плагин) живёт в отдельном адаптере.
4. **`*Service` vs `*UseCase`:** в фиче по умолчанию создаётся один компактный `*Service` (3–6 связанных операций). Отдельный `*UseCase` выделяется только при нетривиальном алгоритме (`> 60–80` строк, например расчёт векторов вкуса или подбор торрент-потока) либо при переиспользовании из нескольких точек входа (RPC + HTTP + Worker).
5. **Запрет «фабрик фабрик» и пустых интерфейсов:** **MUST NOT** создаваться однострочные `UseCase`-прокси и бессмысленные пары `FooService` + `FooServiceImpl` для внутренних классов с одной реализацией. Интерфейсы обязательны только на I/O-границах (`Repository`, внешние клиенты, `Clock`, адаптеры плагинов) и на публичном SPI.

---

## 6. SDUI, контракт с JAR-плагинами и Compose Multiplatform

### 6.1. Бинарная совместимость контракта и изоляция плагинов
- В `avalon-media-card-core-contract` для публичных wire-моделей и структур SPI, конструируемых/принимаемых плагинами, **SHOULD** использоваться обычные финальные `@Serializable class` с явными `equals` / `hashCode` (а не `data class`, у которых добавление поля с дефолтом меняет байткод-сигнатуру конструктора и `copy()`). Внутри приватных модулей `:server` и `:client` обычные `data class` полностью разрешены.
- Каждый JAR-плагин загружается в изолированный `ClassLoader`, родителем которого выступает контракт, без доступа к внутренним классам `:server` (Ktor, Exposed).
- Вызовы методов плагина всегда оборачиваются в `withTimeout(...)` на выделенном диспетчере `pluginIo`, чтобы сбой одного плагина деградировал только его слот.

### 6.2. Graceful Degradation и роутинг `Action -> Screen`
- В `SerializersModule` контракта **MUST** регистрироваться `polymorphicDefaultDeserializer` для полиморфных иерархий `SlotData`, `LayoutNode` и `Action`, чтобы старый клиент при появлении нового слота от свежего плагина возвращал `Unsupported` / `fallback` вместо краша `SerializationException`.
- Поток действий `Action` выражает типизированные доменные намерения (`Action.OpenMedia`, `UserMediaFilter.ByCountry`), а не сырые URL-строки маршрутов. На клиенте их исчерпывающе мапит единый навигатор, а внешние ссылки проходят белый список схем/хостов. На сервере каждое клиентское действие повторно авторизуется.

### 6.3. Локализация на клиенте, дизайн-система и специфика Compose 1.12
- **Локализация справочников на клиенте:** коды стандартов (ISO-коды стран, языков, enum-статусы) передаются и хранятся в БД в каноническом виде; перевод в текст под текущую локаль выполняется на клиенте через `expect/actual` платформенные API (`java.util.Locale` на JVM/Android и `Intl.DisplayNames` на WasmJs) вместо зашитых `when`-словарей в UI.
- **Тонкие `@Composable` и дизайн-токены:** `@Composable`-функции отвечают только за отображение и взаимодействие; в них **MUST NOT** выполняться сортировки/агрегации, сетевые вызовы или расчёты (только лёгкое форматирование готовых DTO из `ViewModel` / `SlotData`). Цвета, отступы, типографика и скругления берутся строго из `AvalonTheme`.
- **Strong Skipping и `compose_stability.conf`:** для действительно иммутабельных классов контракта (в которых не подключён Compose Compiler), `kotlin.time.Instant` и `kotlin.uuid.Uuid` используется `compose_stability.conf`; `kotlin.collections.List` **MUST NOT** добавляться туда глобально.
- **Android TV (10-foot UI):** каждый интерактивный элемент в `:core:designsystem` **MUST** поддерживать `focusable()` (через единый модификатор/поверхность вроде `AvalonSurface`) с явным визуальным индикатором фокуса, а горизонтальные полки оборачиваться в `focusGroup()` / `focusRestorer()`.
- **WasmJs и `Dispatchers.IO`:** в `commonMain` клиента **MUST NOT** использоваться `Dispatchers.IO` (его нет на Wasm-таргете) — все диспетчеры инжектируются через `AppDispatchers` (`expect/actual`).
- **ViewModel State:** разрешены Kotlin 2.4 Explicit Backing Fields (`val uiState: StateFlow<UiState> field = MutableStateFlow(...)`) при подтверждённой совместимости с Koin Compiler Plugin, либо `private val _uiState` + `.asStateFlow()`.

### 6.4. Правила UI-слоя и контроль дизайн-системы (`Konsist` + `Detekt`)
Чтобы экраны (`presentation/screens/**`, `presentation/components/**`) не расходились с дизайн-системой (`:core:designsystem`), в модуле `:architecture-tests` действуют автоматические проверки:
- **Только компоненты `:core:designsystem`:** в UI-экранах **MUST NOT** импортироваться сырые Material3-компоненты (`androidx.compose.material3.Text`, `Button`, `OutlinedButton`, `TextButton`, `IconButton`, `TextField`, `OutlinedTextField`, `Switch`, `Checkbox`, `Surface`, `Card`), а также легаси-компоненты `commonComponents.AvalonButton` / `commonComponents.AvalonTextField` — вместо них используются `designsystem.components.*`.
- **Токены дизайна вместо хардкода:** в `presentation/screens/**` и `presentation/components/**` **MUST NOT** встречаться `Color(0x...)`, `Color.White` / `Color.Black` (за исключением узкого allowlist для полноэкранного плеера и оверлеев), `RoundedCornerShape(...)` и ручные `fontSize = ...sp` — только `AvalonTheme.colors.*`, `AvalonTheme.shapes.*` и `AvalonTheme.typography.*`.
- **Единая интерактивность (TV + Web + Mobile):** в `presentation/screens/**` **MUST NOT** использоваться голый `.clickable(...)` в обход `AvalonButton`, `avalonInteractive` или `tvAndWebHoverEffect` — иначе теряются TV D-Pad фокус и единый Web-hover.
- **Локализация (без хардкода строк):** пользовательские строки (в том числе кириллица) в вызовах `AvalonText` / `AvalonButton` **MUST** приходить из ресурсов `stringResource(Res.string.*)` или DTO, а не зашиваться строковыми литералами.
- **Изоляция `@Composable` от данных:** UI-файлы (кроме `*ViewModel` / `*ActionsHandler` / `*Screen` DI-обвязки) **MUST NOT** импортировать `Repository`, `UseCase` или `*RpcService`.
- **Вложенность и размер:** контролируются через `Detekt` (`LongMethod: 40`, `NestedBlockDepth: 4`, `CyclomaticComplexMethod: 10`).

---

## 7. Корутины, Exposed 1.5 и SQLite/Flyway на сервере

- **Структурированная конкурентность:** `GlobalScope`, неконтролируемые `CoroutineScope(...)` внутри методов, `Thread.sleep` и `runBlocking` внутри корутин **MUST NOT** допускаться. Все фоновые задачи сервера запускаются под единым `BackgroundWorkerSupervisor` (`SupervisorJob` + `CoroutineExceptionHandler` + `CoroutineName`), привязанным к жизненному циклу Ktor (`ApplicationStarted` / `ApplicationStopping`).
- **Изоляция диспетчеров (`AppDispatchers`):** сервер изолирует блокирующие домены через `Dispatchers.IO.limitedParallelism(limit, name)`:
  - `dbWrite` (ограничение `1` для SQLite write-пула);
  - `dbRead` (параллельные читатели);
  - `pluginIo` (песочница JAR-плагинов);
  - `mediaIo` (торрент/стрим/файловый прокси).
- **Exposed 1.5 `suspendTransaction`:** функции `newSuspendedTransaction`, `withSuspendTransaction`, `suspendedTransactionAsync` и блокирующий `transaction` в обработчиках запросов **MUST NOT** использоваться. Каждый вызов БД оборачивается в `withContext(dispatchers.dbRead/dbWrite) { suspendTransaction(...) { ... } }`.
- **Никакого внешнего I/O в транзакции:** внутри `suspendTransaction` **MUST NOT** выполняться HTTP-запросы к TMDB/Trakt или вызовы плагинов (это вызывает `SQLITE_BUSY` и WAL checkpoint starvation).
- **Конфигурация SQLite для сервера:** однократная проверка/включение `PRAGMA journal_mode = WAL` на старте (до пула читателей), `PRAGMA foreign_keys = ON`, `PRAGMA busy_timeout`, `PRAGMA synchronous = NORMAL`, раздельные read/write пулы HikariCP (writer с `maximumPoolSize = 1` и `TransactionMode.IMMEDIATE`).
- **Порядок завершения Ktor + Koin:** контейнер Koin закрывается на `ApplicationStopping`, поэтому колбэки остановки **MUST** использовать заранее полученные ссылки на супервайзор, менеджер плагинов и пулы БД (а не вызывать `inject`/`get()` внутри колбэка остановки), дренировать воркеры на `ApplicationStopping`, закрывать classloader'ы и `DataSource` на `ApplicationStopped`.
- **Backpressure `kotlinx-rpc`:** в `rpcConfig` переопределяются бесконечные `callTimeout` / `waitTimeout` и ограничивается `perCallBufferSize`.

---

## 8. Обработка ошибок, `@Rpc` и HTTP-граница

- **Запрет глотания ошибок:** паттерн `catch (e: Exception) { logger.error(...); return null / emptyList() }` **MUST NOT** использоваться — он скрывает сбои БД/сети под видом «данных нет».
- **Запрет голого `runCatching` в `suspend`-коде:** стандартный `kotlin.runCatching` перехватывает `Throwable`, включая `CancellationException` и `Error`. Используется проектный `suspendRunCatching`, который перехватывает только `Exception` и немедленно пробрасывает `CancellationException` с `currentCoroutineContext().ensureActive()` (проверяется через `ServerArchitectureKonsistTest`).
- **Единый `ContractJson` и отсутствие пользовательских строк на сервере:** создание локальных `Json { ... }` запрещено везде, кроме RPC-транспорта (`RpcConnectionManager`); новые серверные фичи (включая `aiRecommendations`) не зашивают кириллические пользовательские тексты и raw-префиксы wire-ID / `mediaType` в бизнес-логике, передавая коды/enum для локализации на клиенте (`ServerArchitectureKonsistTest`).
- **Три чётких исхода операции:**
  1. Штатное отсутствие данных после успешной операции: `T?` или `emptyList()`.
  2. Ожидаемый бизнес-отказ или сбой внешнего провайдера: `@MustUseReturnValues sealed interface DomainResult<out T, out E : DomainError>`.
  3. Неожиданные сбои/инварианты: пробрасываются до границы процесса (`StatusPages`, `PluginAdapter`, `CoroutineExceptionHandler`).
- **Мультиплатформенный `@Rpc` и `WasmJs`:** методы `@Rpc`-сервисов **MUST NOT** полагаться на проброс кастомных JVM-исключений для бизнес-логики (на WasmJs они приходят как обезличенный `DeserializedException`) — возвращается `@Serializable sealed interface RpcOutcome<out T, out E>`.
- **Восстановление стектрейсов (Kotlin 2.4.20+):** кастомные исключения с собственными полями, пересекающие границы корутин, **SHOULD** реализовывать `StackTraceRecoverable`.
- **HTTP-граница Ktor 3.6:** используйте нативное извлечение `Uuid` из `call.parameters`, `call.receive<T?>()` вместо устаревшего `receiveNullable()`, и единый маппинг ошибок через `StatusPages` без утечки внутренних стектрейсов наружу.

```kotlin
// ПЛОХО: runCatching в suspend ломает отмену и маскирует сбой под пустой результат
suspend fun search(query: String): List<MediaItem> =
    runCatching { tmdbClient.search(query) }
        .getOrElse { emptyList() }
```

```kotlin
// ХОРОШО: явный DomainResult, сохранение CancellationException и единый RpcOutcome
@MustUseReturnValues
public sealed interface DomainResult<out T, out E : DomainError> {
    public data class Success<out T>(public val value: T) : DomainResult<T, Nothing>
    public data class Failure<out E : DomainError>(public val error: E) : DomainResult<Nothing, E>
}

public suspend inline fun <T> suspendRunCatching(crossinline block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        Result.failure(e)
    }
```

---

## 9. Тестирование и изоляция среды

- **Изоляция БД в тестах:** каждый тест репозитория или интеграции **MUST** использовать изолированный временный файл БД (уникальное имя / `Files.createTempFile`) или изолированный in-memory пул, полностью закрывая `DataSource`/соединение и удаляя временные файлы (включая `-wal` и `-shm`) в `@AfterTest`. Запрещено использовать общее жёсткое имя БД вроде `test.db` между тестами (это вызывает гонки и ложные падения при параллельном или пакетном запуске).
- **Изоляция Koin в `testApplication`:** интеграционные Ktor-тесты **MUST** использовать `install(KoinIsolated)` вместо глобального `install(Koin)`, чтобы тесты не перезаписывали глобальный DI-контекст.
- **Изоляция живых сетевых тестов:** тесты, делающие реальные HTTP-запросы к внешним сервисам (TMDB, Trakt, AniLibria, TorrServer), **MUST NOT** ломать офлайн-сборку (`compileAll` / `:server:build`). Они либо используют мок-транспорт (`MockEngine`), либо помечаются `@Ignore` с указанием причины и запускаются вручную при проверке интеграций.
- **Детерминизм времени:** любые тесты аналитики, сроков свежести кеша и таймингов Watch Party инжектируют тестовый `Clock` (никакого `Thread.sleep` или зависимости от системных часов).

---

## 10. Иерархия пакетов, антипаттерны и план рефакторинга

### 10.1. Целевая топология пакетов: Package-by-Feature с тонкими слоями
Внутри базового пакета `org.ensodai.avalonmediacard`:

| Модуль | Целевая структура | Правило инкапсуляции |
| :--- | :--- | :--- |
| **`core-contract`** | `...contract.{common, media, watchparty, analytics, sdui, plugin, rpc}` | `explicitApi()` + `abiValidation`. Ноль имплементаций, SQL, HTTP и Compose |
| **`:server`** | `...server.core.{config, db, coroutines, errors, di}` и `...server.feature.<name>.{api, application, domain, infrastructure, sdui, di}` | `infrastructure` (таблицы Exposed, внешние DTO, мапперы) и `sdui` — `internal`. Межфичевое взаимодействие только через сервисы `domain`/`application` |
| **`:client`** | `...client.core.{network, navigation, dispatchers, di}`, `...client.feature.<name>.{presentation, ui, di}`, `...client.sdui.{registry, renderer}` | Ноль `Dispatchers.IO` в `commonMain`. Нативные экраны и SDUI разделены |
| **`:core:designsystem`** | `...designsystem.{theme, tokens, components, tv, adaptive}` | Не зависит от `feature.*` и RPC; реализует D-Pad/hover/focus |
| **`:basePlugins/*`** | `...plugins.<provider>.{spi, client, mapper, sdui}` | Зависит только от `core-contract` и изолированных зависимостей |

### 10.2. План пошагового рефакторинга (Strangler & Ratchet)
Чтобы не останавливать продуктовую разработку и избежать гигантских конфликтных PR, рефакторинг выполняется поэтапно с фиксацией «храповика» в CI (новый/изменённый код сразу соответствует стандарту, старый переводится вертикально):

1. **Фаза 0 — Включение защитной сетки:** настройка `Detekt 2.0` + `detekt-rules-koin` с baseline, включение `strictSafety` в Koin, создание модуля `:architecture-tests` (Konsist) с базовыми правилами запрета утечки слоёв и `Dispatchers.IO` в `commonMain`.
2. **Фаза 1 — Закрытие критических серверных рисков:** обновление Exposed до `1.5.1+`, перевод всех `newSuspendedTransaction`/`transaction` на `withContext(dispatchers.dbRead/dbWrite) { suspendTransaction { ... } }`, разделение SQLite R/W пулов с `WAL` + `IMMEDIATE`, единый `BackgroundWorkerSupervisor` с корректным shutdown, изоляция тестов (`KoinIsolated` + уникальные БД).
3. **Фаза 2 — Заморозка и защита `core-contract`:** включение `explicitApi()` и `abiValidation`, замена сырых `String`/`Int` ID на `value class` / `sealed interface`, явные `@SerialName` + `polymorphicDefaultDeserializer` для SDUI, перевод `@Rpc`-ошибок на `RpcOutcome`, единый `AppDispatchers` в клиенте.
4. **Фаза 3 — Вертикальный рефакторинг фич по одной:** перевод фич (`watchparty` -> `stats` -> `catalog` -> `streaming` -> `sync`) на пакетную структуру `feature/<name>`, внедрение `ColumnTransformer` для БД, замена коррелирующих `T?` на `sealed interface`, включение `ReturnValueCheckerMode.Full`, вычищение голого `runCatching`.
5. **Фаза 4 — Оптимизация Compose, TV и WasmJs:** снятие отчётов стабильности (`*-composables.txt`), настройка `compose_stability.conf`, проверка D-Pad фокуса на всех карточках/полках, проверка release-сборки Android с R8 Full Mode.
6. **Фаза 5 — Снятие baseline:** удаление остаточных исключений Detekt/Konsist, включение `allWarningsAsErrors` для контракта и сервера, регулярный прогон миграций Flyway в CI.

---

## 11. Чек-лист перед коммитом и PR

- [ ] В изменённом коде нет сырых `String`/`Int` ID, `Long`-таймингов (`Duration` only), `System.currentTimeMillis()` (`Clock` only) и `enumeration()` с ordinal в БД.
- [ ] В доменных моделях нет дефолтных значений, заменяющих явные поля, а коррелирующие группы `T?` выражены через `sealed interface`.
- [ ] Все `import` находятся вверху файла; нет дублирования логики и расходящихся предикатов между репозиториями.
- [ ] Все изменения в таблицах `AllDatabaseTables` сопровождаются новой Flyway-миграцией `V<N+1>__...sql`.
- [ ] Все JDBC-операции выполняются через `suspendTransaction` на изолированном DB-диспетчере без внешнего HTTP/RPC I/O внутри транзакции.
- [ ] В `suspend`-функциях нет голого `runCatching` или пустых `catch (e: Exception)` без проброса `CancellationException`; ошибки `@Rpc` не передаются через JVM-исключения.
- [ ] Код `commonMain` клиента компилируется под `wasmJs` (нет `Dispatchers.IO`), нет тяжёлой бизнес-логики внутри `@Composable`, интерактивные элементы поддерживают фокус/ховер, и соблюдены UI и серверные Konsist-правила (`UiDesignSystemKonsistTest`, `ServerArchitectureKonsistTest`, `AvalonArchitectureKonsistTest` в `:architecture-tests:test`).
- [ ] При изменении `avalon-media-card-core-contract` проверена совместимость клиента, сервера и всех плагинов (`./gradlew compileAll :server:build`).
