# Repository Guidelines

## Project Structure & Module Organization

SimpleClans is a Maven-based Java plugin for Spigot/Paper. Main source lives in `src/main/java/net/sacredlabyrinth/phaed/simpleclans`, grouped by feature areas such as `commands`, `managers`, `listeners`, `storage`, `hooks`, `ui`, and `utils`. Runtime assets are in `src/main/resources`, including `plugin.yml`, `config.yml`, and `messages_*.properties` translations. Unit tests mirror the package layout under `src/test/java`. User-facing GitBook content is stored in `wiki`; keep documentation changes there unless the change belongs in `README.md`.

## Build, Test, and Development Commands

- `.\mvnw.cmd test` runs the Maven Surefire test phase on Windows.
- `.\mvnw.cmd package` compiles, tests, creates Javadocs, and produces the shaded plugin jar at `target/SimpleClans.jar`.
- `./mvnw -B -U package --file pom.xml` matches the GitHub Actions CI build on Unix-like runners.
- `mvn install` is the legacy Travis-style local install command, useful only when the Maven wrapper is unavailable.

The `package` phase can copy the built jar to `%TEST_SERVER%\plugins` when `TEST_SERVER` is defined.

## Coding Style & Naming Conventions

Target Java 8 language features; the compiler is configured with `<release>8</release>`. Use 4-space indentation, package-private helpers when appropriate, and clear Java naming: `PascalCase` classes, `camelCase` methods and fields, and uppercase constants. Keep new classes inside the existing package groups rather than introducing new top-level areas. Resource keys and translation files should stay compatible across all `messages_*.properties` files.

## Testing Guidelines

Tests use JUnit 5 and Mockito. Name test classes with the `*Test` suffix and place them under the same package path as the code they cover, for example `src/test/java/.../utils/WordWrapperTest.java`. Prefer focused unit tests for utilities, migration logic, placeholders, and hook adapters. Run `.\mvnw.cmd test` before opening a PR when touching Java code.

## Commit & Pull Request Guidelines

Recent history uses short conventional-style subjects such as `fix: kills table prefix`, `build: updated XSeries`, and `feat(lang): new crowdin updates`. Keep commits scoped and imperative. PRs should describe the behavior change, list test results, link related issues, and include screenshots or server notes only for UI, command, or gameplay-visible changes.

## Security & Configuration Tips

Do not commit server data, credentials, or generated jars from `target`. Treat `config.yml`, `plugin.yml`, storage code, and permission checks as compatibility-sensitive because deployed servers may carry old configs and databases forward.
