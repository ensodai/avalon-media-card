# Avalon Media Card — Antigravity Workspace Rules

Always follow `AGENTS.md` and `CODESTYLE.md` in the repository root.

## 1. Strict Quality & Type Safety
- Enforce `config/detekt/detekt.yml` (`warningsAsErrors: true`, `failOnSeverity = Warning`) and custom rules from `:build-logic:detekt-rules`:
  - `NoDefaultParameterValues` in `**/domain/**` (no default values in domain models/methods; exclude factories/tests).
  - `NoNullableTypesInDomain` in `**/domain/**` (use `sealed interface` instead of `?`).
  - `NoRawStringInDomain` in `**/domain/**` (wrap raw `String` in `@JvmInline value class`).
  - `MagicNumber`, `LargeClass` (300 lines), `LongMethod` (40 lines), `ForbiddenComment`, `ForbiddenSuppress`.
- Never use `@Suppress(...)` to bypass rules listed in `style.ForbiddenSuppress`.
- Never add new violations to `config/detekt/baselines/`. Baselines exist strictly for untouched legacy code.

## 2. Verification Gate
- Before reporting a task done, run `./scripts/verify.sh` (or `./scripts/verify.sh --full` when touching multiplatform/plugin/contract code).
- Do not report completion while `:build-logic:detekt-rules:test`, `:architecture-tests:test`, or `detektAll` fails.
