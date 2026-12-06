# ProofCommit migration plan

Project: **payment-investigation**

This plan is derived from declared evidence. It is a review checklist, not proof that the migration will succeed.

## 1. Establish the baseline

- Confirm the effective build configuration and dependency versions.
- Run the existing build and tests outside Foundry; record the results.
- Work on a clean version-control branch with authorization to modify the project.
- Review the evidence gaps in the inspection report.

## 2. Java migration

- Declared Java: **17**
- Target Java: **25**
- Select a Java migration execution path whose license permits the intended use.
- Foundry does not execute Java-version recipes; preview the selected path using the project's own migration setup.
- Review the preview and its prerequisites before applying any transformation.
- Review compiler, runtime, dependency, and deployment compatibility.

## 3. Spring Boot migration

- Declared Spring Boot: **3.5.16**
- Target Spring Boot: **4.2**
- Confirm that Arconia Migrations supports this exact source and target path.
- Preview with Arconia CLI:

  ```bash
  arconia update spring-boot --to-version=4.2 --dry-run
  ```

- Review the proposed changes and manual follow-ups before applying any recipe.

## 4. Validate and capture the result

- Build and test the changed project using its own toolchain.
- Review changed dependencies, configuration, APIs, and deployment behavior.
- Re-run `proofcommit inspect` after validation and compare the before/after evidence with `proofcommit diff`.
- Do not treat a completed recipe as proof of a complete migration.
