# AtlasRH acceptance checks

From atlasrh-api run `bash mvnw -B clean verify` on Java 17. Surefire discovers EmployeeEmailRepositoryTest and PortalSecurityTest automatically. The tests use the in-memory H2 test configuration. Review target/surefire-reports and target/site/jacoco/index.html.

## Integration dependencies

- The production login service requires a JwtService implementation. Only its generation contract is present on main at 7d03cc3. PortalSecurityTest mocks issuance and uses real signed tokens with an ephemeral key for verification.
- Confirm the issuer supplies sub (email), id (positive numeric employee ID), role (RH, MANAGER or EMPLOYE) and exp. Configure the shared Base64 HMAC key privately via ATLASRH_JWT_SECRET. Without a key, the filter cannot authenticate bearer requests.
- Manager lookups use the signed email. Employee paths must match the signed employee ID. Cancellation also checks the stored owner and pending status before writing.
- Hibernate creates the H2 test tables. The PostgreSQL Liquibase changelog still needs role and password_hash before deployment.
- See [CI setup](../ci/README.md) for the agent, credentials and webhook. Successful syntax validation does not exercise a live Quality Gate.

## December 24 local run

Maven verified 59 tests with zero failures, errors or skips. Jenkins validated the pipeline syntax. The agent image reached Jenkins (HTTP 200) and SonarQube (UP). No live gate was run.

- JaCoCo instruction coverage 1799/2065 (87.12%)
- JaCoCo branch coverage 91/132 (68.94%)
- JaCoCo line coverage 318/350 (90.86%)
