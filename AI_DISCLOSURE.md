# AI-Assisted Development Disclosure

Per the shared specification's submission requirements, this document discloses
the use of third-party and AI-assisted development in this project.

## AI assistance used

This project was developed with the assistance of an AI coding assistant
(WorkBuddy). The AI was used for:

- Drafting boilerplate and scaffolding (Spring Boot project structure, entity and
  repository classes).
- Implementing and iterating on the service/controller logic against the supplied
  OpenAPI contract and business rules.
- Writing and debugging the automated tests (`OrderFlowIntegrationTest`,
  `ConcurrencyRaceTest`).
- Producing documentation (README, this note, the design note, the async-payment
  architecture discussion).

## Third-party libraries

Standard open-source stack, all via Maven Central:

| Dependency | Purpose |
|---|---|
| Spring Boot 3.3.5 (web, data-jpa, validation, security, test) | HTTP API, persistence, validation, auth |
| H2 Database 2.2.224 | Embedded transactional database |
| Jackson | JSON (de)serialization |
| JUnit 5 + MockMvc | Testing |
| (build) Maven 3.9.x | Build |

No third-party AI *services* or proprietary code were incorporated. All business
logic was written against the assignment's own rules and verified locally.

## Accountability

All code has been reviewed and verified by the author. The full test suite
(`mvn test`, 10 tests) passes locally, and the service was smoke-tested end to
end. The author understands and can explain every design decision documented in
`DESIGN.md` and `README.md`.
