# webjars-locator-lite

A small, dependency-free Java library (`org.webjars:webjars-locator-lite`) that locates assets inside
WebJars on the classpath (`WebJarVersionLocator`). Published to Maven Central.

This file records only project-specific facts and exceptions; see the `zen-of-projects` Skill for
general conventions.

## Skills

Follow the `zen-of-projects` Skill for general conventions, build/maintenance conventions, and the
maintenance routine. For design, domain modeling, effects and testing strategy, follow `zen-of-james`.
Both come from the `skills` MCP server; read the relevant ones before working.

## MCP

- `javadocs` (https://www.javadocs.dev/mcp): its `get_latest_version` for version lookups and its
  source/doc tools for API questions.
- `skills` (https://www.skillsjars.com/mcp?skill=com.jamesward:skills): serves the Skills above as
  resources.

Configured in `.mcp.json` / `.kiro/settings/mcp.json`. In Claude Code these tools are deferred; load
them with ToolSearch (search for the server name). Scheduled routines don't load MCP skills as
Skills; read them as resources with `ListMcpResourcesTool` / `ReadMcpResourceTool` (also deferred).

## Build & test

- `./mvnw -B -ntp verify` (CI currently runs `mvn -B -ntp test` on Java 8).

## Maintenance routine

`.factory/MAINTENANCE.md`, run automatically on a schedule configured outside this repo.

## Exceptions to zen-of-projects

- **Strict javac only on JDK 9+:** JDK 8's javac always warns `unknown enum constant
  ElementType.MODULE` for jspecify's annotations, and no `-Xlint` option suppresses it. So
  `-Xlint:all,-options -Werror` lives in the `strict-javac` profile, activated on JDK `[9,)`. CI builds
  on JDK 8; validate locally on JDK 8 as well as on a current JDK.
- **Java 8 bytecode:** this library targets Java 8 (`<source>`/`<target>` 1.8, CI on JDK 8) so it stays
  usable by old applications. Don't raise the target or use APIs newer than Java 8. Keep using
  `<source>`/`<target>` rather than `<release>8</release>`: with `--release 8`, javac checks annotations
  against the restricted Java 8 `ElementType` enum, which lacks `MODULE` — and `jspecify`'s `@NullMarked`
  targets `ElementType.MODULE`, so `--release 8` turns into an unsuppressable `-Xlint:all -Werror`
  failure ("unknown enum constant ... MODULE"). `<source>`/`<target>` compiles against the full modern
  JDK API instead, so the mismatch doesn't surface.
- **Strict compilation:** `-Xlint:all,-options -Werror` on `maven-compiler-plugin`. `-options` is
  suppressed because `<source>`/`<target>` 1.8 (see above) makes javac emit an unsuppressable-otherwise
  "source/target value 8 is obsolete" warning.
- **JUnit stays on 5.x:** `junit-bom` is pinned to the latest JUnit **5** release, not JUnit 6 (6.1.3 as
  of 2026-10-01). JUnit 6 raises its baseline to Java 17, which is incompatible with this project's
  Java 8 CI (`.github/workflows/test.yml` sets `java-version: 8`, so the whole Maven process — not just
  compiled bytecode — runs on JDK 8). Re-evaluate only if the Java 8 exception above is ever dropped.
- **Pinned WebJar test fixtures:** `bootstrap`, `bootswatch-yeti`, `js-base64`, `jquery`, `react`,
  `qrcodejs`, and `jquery-ui` test-scope dependencies are intentionally pinned to specific old versions.
  Each exercises a distinct version-string edge case that `WebJarVersionLocatorTest` asserts against
  verbatim (e.g. `qrcodejs`'s commit-hash version, `react`'s `-rc.3` suffix, `jquery-ui`'s `+1` build
  metadata, `bootstrap`'s `-1` WebJar-revision suffix). Don't bump them in the maintenance routine; a version
  bump would just need the hardcoded assertions updated for no behavioral benefit, and could silently
  drop the edge case the fixture exists to cover.
- **Releases:** `maven-release-plugin` plus `central-publishing-maven-plugin` (profile
  `sonatype-oss-release`, GPG signing). Never run a release or deploy in the maintenance routine.
