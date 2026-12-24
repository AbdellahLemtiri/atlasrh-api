# AtlasRH acceptance checks

From atlasrh-api run `bash mvnw -B clean verify` on Java 17. Surefire discovers EmployeeEmailRepositoryTest and PortalSecurityTest automatically. The tests use the in-memory H2 test configuration. Review target/surefire-reports and target/site/jacoco/index.html.

## Integration dependencies

- Login and JwtFilter share JwtServiceImpl. Configure JWT_SECRET privately with a random key of at least 32 characters. JWT_EXPIRATION_MS defaults to one hour. Tokens require sub, employeeId, role and exp.
- Manager lookups use the signed email. Employee paths must match the signed employee ID. Cancellation also checks the stored owner and pending status before writing.
- Hibernate creates the H2 test tables. BRF-8 adds role and password_hash through Liquibase on PostgreSQL. See [demo instructions](DEMO.md).
- See [CI setup](../ci/README.md) for the agent, credentials and webhook. Successful syntax validation does not exercise a live Quality Gate.

## Local integration run

Java 17 and the Maven wrapper completed clean verify with 68 tests, zero failures, errors or skips. The portal login test uses the production JWT issuer. This local run does not establish a Jenkins Quality Gate result.

- JaCoCo line coverage 384/416 (92.31%)
- JaCoCo instruction coverage 2006/2272 (88.29%)
- JaCoCo branch coverage 115/156 (73.72%)
