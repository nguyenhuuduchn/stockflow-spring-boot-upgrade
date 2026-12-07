# Spring Boot upgrade audit prompt

Run this before you change a single version number. Paste it into an AI coding agent (Claude Code, GitHub
Copilot agent mode, Cursor, …) opened at the root of **your** Spring Boot project. The agent only reads and runs
read-only commands. It produces a table of findings, an upgrade route and a list of what it could not check.

## The prompt

```text
Audit this Spring Boot project for an upgrade to the latest Spring Boot 4.x. Do NOT change any file.

1. Resolve real versions with `mvn dependency:list` (Spring Boot, Framework, Hibernate, Security, Batch,
   Kafka, Jackson). Do not trust version numbers written in the pom or the docs.
2. List every hard-coded version, imported BOM and module parent. Flag anything that overrides a
   Boot-managed version.
3. Run these scans and report counts with file:line:
   javax.* imports by package; sun.* imports; WebSecurityConfigurerAdapter/antMatchers/authorizeRequests;
   JobBuilderFactory/StepBuilderFactory/@EnableBatchProcessing; META-INF/spring.factories;
   classes removed in 3.x/4.x referenced from XML or YAML; @PathVariable/@RequestParam without names;
   @Async/@Scheduled; Jackson 2 imports; @MockBean; embedded server type.
4. For each finding give: version where it breaks, kind (compile / startup / silent), and WHY.
   If a finding depends on build config (e.g. -parameters), check the config before calling it a risk.
5. Propose a route with stop points (JDK step separate, x.0 then latest minor, Jackson 3 last).
6. Check whether the current version can start on a copy of the real database. If not, say so first.
Output: one table of findings + the route + what is NOT covered.
```

## How to read the result

- **Every finding needs a file and a line.** No location means the agent guessed.
- **Every risk needs the version where it breaks.** That is what turns the list into a route.
- **"Silent" findings need a test or an output comparison in the plan.** Some changes (for example Jackson 3
  sorting JSON properties alphabetically) cannot be found in the code at all. Compare the real output of the old
  and new version.
- **Expect false alarms.** On this repo the scan finds 7 `@PathVariable` parameters without names. They would
  fail on Spring 6.1+ without the `-parameters` flag, but `spring-boot-starter-parent` already enables it, so
  here they are safe. Without that parent they are real failures.

## What it finds on this repo (`main` = Spring Boot 2.7 baseline)

| Finding | Count | Breaks at | Kind |
|---|---|---|---|
| `javax.*` imports (persistence 77, validation 23, servlet 7) | 107 in 22 files | 3.0 | compile |
| `WebSecurityConfigurerAdapter` | 1 | 3.0 | compile (OpenRewrite's fix compiles but drops passwords and roles) |
| `JobBuilderFactory` / `@EnableBatchProcessing` | 1 | 3.0 | compile + silent |
| `META-INF/spring.factories` auto-configuration | 1 | 3.0 | silent |
| `management.metrics.export.prometheus.*` | 1 | 3.0 | silent |
| hibernate-types-55 `@TypeDef` | 1 | 3.0 | compile |
| shared `hibernate_sequence` | 1 | 3.0 | startup |
| Testcontainers BOM pinned to 1.19.8 | 1 | 3.x | overrides Boot's version |
| `ant_path_matcher` | 1 | 4.0 | config |
| Undertow | 1 | 4.0 | build |
| Jackson 2 serializers | 3 files | 4.0 | compile + silent |
| `@MockBean` | 2 | 4.0 | compile |

Also note: this README says Spring Kafka 2.9, but Boot 2.7.18 actually resolves **2.8.11**. That is why step 1
resolves versions instead of reading them.

## What actually happened

The full upgrade, one commit per problem, with the real error messages:

- 2.7 → 3.5: tag `v3.5`, write-up `docs/upgrade-3.5.md`
- 3.5 → 4.2: branch `upgrade/4.2`, write-up `docs/upgrade-4.2.md`

## Need it done with proof?

Got a long table, many modules, or no tests? I do Spring Boot upgrades with proof: the old and new versions run
side by side on a copy of your data, and every difference is explained before anything goes to production.

- LinkedIn: https://www.linkedin.com/in/duc-nguyen-huu-163b4510b/
- Upwork: https://www.upwork.com/freelancers/~0143a9efe7bb1c8377
