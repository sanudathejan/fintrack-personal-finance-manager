# FinTrack backend dependencies

The Maven Wrapper builds the backend with Java 21 and Spring Boot 4.2.0. Spring Boot manages the versions in this table except for JJWT and Springdoc, which have explicit versions in `backend/pom.xml`.

See [architecture](architecture.md) for current backend responsibilities, [security](security.md) for request protection, and the [testing strategy](testing-strategy.md) for the Maven profiles.

| Dependency | Version | Maven scope | Purpose |
| --- | --- | --- | --- |
| `spring-boot-starter-webmvc` | 4.2.0 | Compile | Spring MVC and the embedded HTTP server. |
| `spring-boot-starter-actuator` | 4.2.0 | Compile | Application health checks and management endpoint support. |
| `spring-boot-starter-security` | 4.2.0 | Compile | Request authorization and CSRF protection. |
| `spring-boot-starter-data-jpa` | 4.2.0 | Compile | JPA, Hibernate, and database connection pooling. |
| `spring-boot-starter-validation` | 4.2.0 | Compile | Jakarta Bean Validation for application data. |
| `org.postgresql:postgresql` | 42.7.14 | Runtime | PostgreSQL JDBC driver for future database configuration. |
| `spring-boot-flyway` | 4.2.0 | Compile | Spring Boot 4 auto-configuration for Flyway. |
| `org.flywaydb:flyway-core` | 12.11.0 | Compile | Database migration engine. |
| `org.flywaydb:flyway-database-postgresql` | 12.11.0 | Runtime | PostgreSQL support for Flyway. |
| `io.jsonwebtoken:jjwt-api` | 0.13.0 | Compile | Public JWT API for future authentication work. |
| `io.jsonwebtoken:jjwt-impl` | 0.13.0 | Runtime | JJWT implementation. |
| `io.jsonwebtoken:jjwt-jackson` | 0.13.0 | Runtime | JJWT JSON serialization adapter. |
| `springdoc-openapi-starter-webmvc-ui` | 3.2.1 | Compile | OpenAPI metadata, generated API descriptions, and Swagger UI. |
| `org.projectlombok:lombok` | 1.18.48 | Provided | Compile-time annotation processor. The executable JAR excludes Lombok. |
| `spring-boot-starter-test` | 4.2.0 | Test | Spring Boot integration testing and assertions. |
| `org.springframework.security:spring-security-test` | 7.2.0 | Test | Spring Security testing support. |
| `com.h2database:h2` | 2.5.252 | Test | In-memory database for backend smoke tests. |

## Endpoint access

`GET /actuator/health` is public. Actuator exposes only health over HTTP. Other application requests require authentication, and CSRF protection remains enabled. The application disables Spring Boot's generated user. Authentication providers and endpoints will be added in a later task.

OpenAPI and Swagger UI are disabled by default. Explicitly activating the `local` Spring profile enables `/v3/api-docs` and `/swagger-ui/index.html` and binds the server to `127.0.0.1`. OpenAPI describes the FinTrack REST API as version `1.0.0` and lists Sanuda Thejan as the contact.

## Database tests and future configuration

Run `./mvnw.cmd clean test` from `backend/` in PowerShell. The tests activate the test-only `test` profile, use a separate H2 in-memory database per application context, and let Hibernate create and drop the schema. Flyway is disabled for these tests. The local documentation tests combine `test` and `local` so they can exercise both documentation endpoints using H2.

To run the backend outside tests, follow the [local PostgreSQL setup](docker-database-setup.md) and supply the datasource URL and credentials through the process environment. Flyway initializes migration history on the local database. Application migrations begin in Task 11, and the authentication task will supply the authentication mechanism and externally managed signing keys.

## Repository access

The Maven Wrapper and Maven Central use HTTPS with certificate verification. The previous certificate-chain failure affected `registry.npmjs.org`. Flyway publishes metadata for additional vendor repositories that may return HTTP 401. Maven's `--ignore-transitive-repositories` option keeps resolution on Maven Central for this project.
