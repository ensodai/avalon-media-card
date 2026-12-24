# Project Contract: Avalon Media Card

## Authoritative Standards
- Follow `CODESTYLE.md` in the repository root for architecture, typing, coroutines, Exposed 1.x, Ktor, and Compose Multiplatform rules.
- Decomposition limits enforced by `config/detekt/detekt.yml`:
  - `LargeClass <= 300` lines
  - `LongMethod <= 40` lines
  - `CyclomaticComplexMethod <= 10`, `CognitiveComplexMethod <= 12`
  - `LongParameterList <= 6`, `NestedBlockDepth <= 4`
  - `TooManyFunctions <= 12`
- Custom domain rules enforced by `:build-logic:detekt-rules` (on `**/domain/**`):
  - `NoDefaultParameterValues`: pass all constructor/function parameters explicitly (no hidden defaults).
  - `NoNullableTypesInDomain`: prefer explicit `sealed interface` states over `?`.
  - `NoRawStringInDomain`: wrap raw `String` identifiers/values in `@JvmInline value class` (with `@Serializable` when serialized).
- Anti-bypass rules:
  - `style.ForbiddenSuppress`: NEVER add `@Suppress(...)` for restricted detekt/compiler rules to silence errors. Fix the root cause.
  - `style.ForbiddenComment`: no `TODO`, `FIXME`, `HACK`, `TEMP`, `WORKAROUND`, or `STOPSHIP`.
  - `style.MagicNumber`: extract numeric literals into named constants/config (only `-1`, `0`, `1`, `2` allowed).
  - `config/detekt/baselines/`: legacy debt only. NEVER add new violations to baselines or regenerate baselines to hide errors in code you wrote or touched.

## Mandatory Verification Gate
Before reporting any code task complete, run:
```bash
./scripts/verify.sh
```
For changes touching shared contracts, plugins, or multiple targets, run:
```bash
./scripts/verify.sh --full
```
Fix all reported errors and warnings properly. Never weaken `config/detekt/detekt.yml` or expand baselines as a shortcut.
