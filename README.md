# Demo fleet: Spring Boot 4.0 → 4.2 across several services

Written for the W12 video ("Migrating Many Microservices Without a Big Bang"). Not a real system: a company
platform parent, an in-house starter and three small services, just enough to reproduce what a 4.0 → 4.2 bump
does to a fleet.

| Module | What it has |
|---|---|
| `platform` | company parent: extends `spring-boot-starter-parent`, versioned (1.0 = Boot 4.0.10, 2.0 = Boot 4.2.0) |
| `audit-starter` | in-house starter, `AutoConfiguration.imports` |
| `catalog-service` | webmvc + security + `spring-boot-autoconfigure-classic` |
| `order-service` | webmvc + data-redis + `jakarta.jakartaee-api` |
| `report-service` | webmvc + janino (conditional `logback-spring.xml`) |

```bash
export JAVA_HOME=<JDK 21>
mvn -f fleet/pom.xml install -DskipTests
./smoke.sh <label>        # starts each service jar, prints "Started ..." or the first failure; logs in runs/<label>/
```

The four failures and their fixes are one commit per step
on this branch (`git log --reverse`).
