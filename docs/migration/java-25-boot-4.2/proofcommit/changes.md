# ProofCommit evidence diff

Before: **payment-investigation**  
After: **payment-investigation**

Only captured evidence is compared. No runtime or test-result claims are implied.

## Version and test-count changes

- **Java:** `17` → `25`
- **Spring Boot:** `3.5.16` → `4.2.0`

## Dependencies

- Removed: `org.springframework.boot:spring-boot-starter-web:Not determined (compile)`
- Removed: `org.flywaydb:flyway-core:Not determined (compile)`
- Removed: `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.10.1 (compile)`
- Removed: `org.springframework.security:spring-security-test:Not determined (test)`
- Removed: `org.testcontainers:postgresql:Not determined (test)`
- Added: `org.springframework.boot:spring-boot-starter-webmvc:Not determined (compile)`
- Added: `org.springframework.boot:spring-boot-starter-flyway:Not determined (compile)`
- Added: `org.springframework.boot:spring-boot-starter-data-jpa-test:Not determined (test)`
- Added: `org.springframework.boot:spring-boot-starter-flyway-test:Not determined (test)`
- Added: `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.1 (compile)`
- Added: `org.springframework.boot:spring-boot-starter-validation-test:Not determined (test)`
- Added: `org.springframework.boot:spring-boot-starter-webmvc-test:Not determined (test)`
- Added: `org.springframework.boot:spring-boot-starter-security-test:Not determined (test)`
- Added: `org.testcontainers:testcontainers-postgresql:Not determined (test)`

## Testing dependencies

- Removed: `spring-security-test`
- Added: `spring-boot-starter-data-jpa-test`
- Added: `spring-boot-starter-flyway-test`
- Added: `spring-boot-starter-validation-test`
- Added: `spring-boot-starter-webmvc-test`
- Added: `spring-boot-starter-security-test`
- Added: `testcontainers-postgresql`
