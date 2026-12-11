# Spring Boot 2.7 → 4.2 migration checklist

One page, in the order you use it. Every line is here because something broke without it while upgrading
StockFlow (this repo) or a large legacy system. ⚠ = no compile error: it only shows at startup, or when you compare
the output of the old and the new version.

The full StockFlow upgrade, one commit per problem: tag `v3.5` ([`docs/upgrade-3.5.md`](https://github.com/nguyenhuuduchn/stockflow-spring-boot-upgrade/blob/upgrade/3.5/docs/upgrade-3.5.md)),
branch `upgrade/4.2` (direct 3.5 → 4.2) and branch `upgrade/4.0-to-4.2` (4.0 → 4.2).

## 1. Before the first bump

- [ ] **The old code runs on the database you have.** If it doesn't, you can't record what it does, and you have
      nothing to compare the new version against.
- [ ] **The versions that really resolve:** `mvn dependency:list`, not the numbers in the pom (BOMs mix versions,
      the first one declared wins).
- [ ] **The parent of every module:** a module with its own `spring-boot-starter-parent` is left behind by the bump.
- [ ] **Pins:** every `<version>` and `*.version` property. Pins are the most common source of breakage at every bump.
- [ ] **Self-installed jars** (`install-file`, `<systemPath>`).
- [ ] **Tests?** Often there are none: then the proof rests entirely on comparing old and new (section 5).
- [ ] **Noise in comparisons:** `@Async`, `@Scheduled`, Quartz.
- [ ] **Generated code** (swagger, JAXB, wsimport): thousands of files that make an OpenRewrite run out of memory.

### Greps to run before every hop

```bash
# pinned versions / a module with its own parent
grep -rn "<version>\|\.version>" --include=pom.xml .
for f in */pom.xml; do echo "$f"; grep -m1 -A3 "<parent>" "$f"; done
# a profile file that sets spring.profiles.active (an error since Boot 2.4)
grep -n "profiles:" -A2 src/main/resources/config/application-*.yml
# JDK internals / Java EE modules removed from the JDK
grep -rn "import sun\." --include=*.java .
grep -rhoE "import javax\.(annotation|xml\.bind|xml\.ws|jws|activation)[A-Za-z.]*" --include=*.java . | sort | uniq -c
# removed classes referenced from XML/YAML (the compiler never sees them)
grep -rn "CommonsMultipartResolver\|Oracle[0-9]*[gci]\?Dialect\|SpringPhysicalNamingStrategy" --include=*.xml --include=*.yml --include=*.java .
# Spring Batch: tasklet/chunk without a transaction manager (also matches .<I, O> chunk(n))
grep -rnE "\.\s*(<[^()]*>\s*)?(chunk|tasklet)\s*\([^,()]*\)" --include=*.java src
# parameters without names (need -parameters when you don't use spring-boot-starter-parent)
grep -rnE "@(PathVariable|RequestParam|Param)\s+[A-Z]" --include=*.java .
# @Async / scheduled jobs (turn them off while comparing)
grep -rn "@Async\|@Scheduled" --include=*.java .
# auto-configuration files swallowed by .gitignore
find . -path "*/src/main/resources/META-INF/spring/*" -not -path "*/target/*" | xargs -r git check-ignore -v
```

What they find on this repo's 2.7 baseline (`v2.7-baseline`):

| Grep | Result | Where it shows up later |
|---|---|---|
| pins | hibernate-types 2.21.1, mapstruct 1.5.5, lombok-mapstruct-binding 0.2.0, springdoc 1.7.0, testcontainers 1.19.8 | hibernate-types removed (Hibernate 6), springdoc 1.7 → 2.x → 3.x, Testcontainers → 2.x module names |
| Batch without transaction manager | `LowStockJobConfig.java:47` `.<StockItem, LowStockLine>chunk(100)` | Batch 5 |
| `@Scheduled` | `LowStockJobScheduler.java:24` | turn off during comparisons |
| parameters without names | 7 hits | harmless here: `spring-boot-starter-parent` enables `-parameters` |
| auto-configuration | `META-INF/spring.factories` | → `AutoConfiguration.imports` |
| `javax` | 107 imports in 22 files | → `jakarta` |
| `sun.*`, Java EE modules, removed classes in XML | 0 | — |

## 2. The route

```
2.7.x latest → JDK 17 (still Boot 2.7) → 3.0 → 3.5.x latest → 4.0 → 4.x latest → Jackson 3
```

- [ ] **Move the JDK on its own, in two notches:** build with JDK 17 keeping the old bytecode, then `release 17`.
      Rollback = point `JAVA_HOME` back.
- [ ] **Stop at x.0, then jump to the latest minor.** x.0 is where things break, and APIs about to be removed are
      still only deprecated there. On the legacy system, 3.4 → 3.5 changed no lines and 4.0 → 4.2 changed no Java.
- [ ] Can't tell which of several minors broke something? Step through them one at a time **to find it**, not to stop.
- [ ] **Jackson 3 is its own step after 4.x** (Boot 4 still supports Jackson 2, deprecated).
- [ ] **OpenRewrite only for 2.7 → 3.0**, the hop with thousands of mechanical changes. Don't run the composite
      recipe as is: build your own list, drop the cosmetic and behaviour-changing branches, read the patch.
- [ ] **Don't mix anything else in:** no cleanup, no war → jar, no new features. Separate commits, separate tickets.
- [ ] **Keep behaviour, including existing bugs.** Fix only what the new version breaks; deprecated-only APIs become debt.

## 3. The loop, every hop

1. [ ] Bump everything: BOM, plugins, the parent of **every** module, pins that only follow Boot.
2. [ ] `mvn clean verify`. Always `clean` after moving classes or changing the JDK: old classes in `target/` hide errors.
3. [ ] Check the versions **inside the jar you built**, and the bytecode level:
       ```bash
       jar tf target/app.jar | grep -E "spring-core-|hibernate-core-|jackson-databind-|spring-batch-core-"
       od -An -j6 -N2 -tu1 target/classes/.../X.class     # 52 = Java 8, 55 = 11, 61 = 17, 65 = 21
       ```
       This repo: `v2.7-baseline` ships spring-core 5.3.31, hibernate-core 5.6.15, jackson-databind 2.13.5,
       spring-batch-core 4.3.10 (bytecode 55); `v4.2` ships 7.1.0, 7.4.15, 3.1.8, 6.1.0 (bytecode 61).
4. [ ] Start **every** app, with `spring-boot-properties-migrator` on the classpath. Read its report.
5. [ ] Compare old and new on the same data (section 5). Every difference is a bug to fix or a decision written down.
6. [ ] Build with `-Dmaven.compiler.showDeprecation=true`: the to-do list for the next hop. (This repo's 4.0 code built
       against Boot 4.2: BUILD SUCCESS, 10 warnings in 5 files, all marked for removal: `KafkaProperties.build*Properties()`,
       `RestTemplate`/`RestTemplateBuilder`, `TestRestTemplate`.)
7. [ ] Commit: one step, one commit, automated changes apart from manual ones, with the evidence.

## 4. The silent ones (⚠) and the check for each

| Trap | What you see | Check |
|---|---|---|
| `@WebMvcTest` stops loading your security config (Boot 3) | a 403 test passes for the wrong reason | assert status **and** body; test the real config |
| Batch 5: `.chunk(n)` / `.tasklet()` without a transaction manager | old overloads still compile | the grep above; use the bean Batch 4 used |
| Boot 4: `spring-boot-starter-batch` / `DefaultBatchConfiguration` | job COMPLETED, 0 rows in `BATCH_*` | count `BATCH_JOB_EXECUTION` rows after a run; use `spring-boot-starter-batch-jdbc` / `JdbcDefaultBatchConfiguration` |
| Batch metadata written by the old version | missing column, old dates run again, `Illegal base64 character 7b` | start the new version on a copy of the old database |
| Hibernate 6: `GenerationType.AUTO` | new sequence per entity | schema validation at startup |
| Jackson 3 getter names (`getECommerce()` → `ECommerce`, `getxSource()` dropped) | renamed/missing JSON fields | old vs new mapper over **every** class |
| Jackson 3 `JacksonException` is unchecked | `catch (IOException)` stops catching JSON errors | scan every `try` that calls Jackson |
| Renamed property key | old key ignored, no warning | properties migrator report; `--debug` condition report |
| `.gitignore` like `*.spring*` | `AutoConfiguration.imports` never committed | `git check-ignore`, check the file is in the jar |
| `maven-compiler-plugin` < 3.6 | `release 17` ignored, bytecode stays 52 | `od` on a class file |
| Tests on an empty database (Testcontainers) | all green; 500 on the old database | start Testcontainers from a `pg_dump` of the old version's database |
| Pins that follow Boot (4.0 → 4.2) | build green, app starts, old jar inside | `jar tf` |

## 5. Proof: old and new on the same data

- [ ] One database snapshot, a fresh copy per run (`CREATE DATABASE x TEMPLATE snapshot`).
- [ ] Runs: **A** (old), **A'** (old again), **B** (new). Each with its own database, Kafka topic, consumer group, output folder.
- [ ] The same requests, **one at a time** (sequences then give the same ids). Then dump the tables and output files.
- [ ] **Run the old version twice:** what differs between A and A' is noise. Ignore exactly that, nothing more.
- [ ] **Self-check:** A vs A' must match 100% after the noise rules.
- [ ] **Negative check:** a known bug in B must show up.
- [ ] Never add an ignore rule because A and B differ.
- [ ] Cover every module: every API transaction type and its error cases, batch input → output files and rows,
      every report, admin screens. For a serialization library, also compare old and new mappers directly.

## 6. Handover

1. [ ] A branch per step, one commit per change (automated and manual apart).
2. [ ] An upgrade log: for every break, symptom → cause → fix → the grep that finds it early.
3. [ ] Evidence per hop: comparison report (steps and tables matched), noise rules with reasons, self-check and negative check.
4. [ ] **What was not covered** (modules not built, flows without a script, external systems).
5. [ ] Database scripts to run before deploy, with rollback (for example Batch 6 renamed its sequences).
6. [ ] The deprecation debt for the next major.
7. [ ] Existing bugs found on the way: behaviour kept, a separate ticket each.

---

Need it done with proof?
[LinkedIn](https://www.linkedin.com/in/duc-nguyen-huu-163b4510b/) · [Upwork](https://www.upwork.com/freelancers/~0143a9efe7bb1c8377)
