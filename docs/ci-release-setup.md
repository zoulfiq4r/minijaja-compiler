# CI, SonarQube, and Nexus setup

## GitLab CI/CD variables

Add these as masked CI/CD variables in the GitLab project settings:

- `SONAR_TOKEN`: token with analysis permission for the `MiniJaja` project.
- Use the university's `MAVEN_ENT_USERNAME` and `MAVEN_ENT_PASSWORD` for Nexus.
  Keep `MAVEN_MASTER_PASSWORD` configured for Maven-encrypted passwords.
  If either `NEXUS_USER` or `NEXUS_PASS` is set, both are required for deployment
  and take precedence over the university pair.
- `GPG_PRIVATE_KEY`: GitLab file-type variable containing the ASCII-armored private signing key.
- `GPG_PASSPHRASE`: passphrase for that key.
- `GPG_KEYNAME`: the key ID or fingerprint used for signing.

The quality job intentionally fails when `SONAR_TOKEN` is missing. The deploy jobs
also fail when their required credentials are missing.

## SonarQube quality gate

Maven reads the [Group 3 project](https://disc.univ-fcomte.fr/cr700-sonarqube/dashboard?id=projet-amv-2026-groupe-3-minijaja)
key and JaCoCo XML path from `pom.xml`. Keep the same values in
`sonar-project.properties` for standalone scans. Generate a Project Analysis
Token for this project with **Execute Analysis** permission. Store it only
in the masked, protected GitLab variable `SONAR_TOKEN`. Ensure the branches
and release tags running these jobs have access to protected variables.

Create or select a SonarQube Quality Gate and assign it to the `MiniJaja` project
with these conditions:

- Coverage is at least 80%.
- Duplicated lines are at most 3%.
- Maintainability, Reliability, and Security ratings are A.
- Blocker and Critical issues are both zero.

GitLab runs the scanner with `sonar.qualitygate.wait=true`, so a failed gate fails
the quality stage and prevents deployment.

## Nexus publication

The default branch publishes the Maven `SNAPSHOT` version. A tag named `vX.Y.Z`
sets the POM version to `X.Y.Z`, signs the artifacts, and publishes them to the
release repository. Maven publishes the modular primary JAR and an optional
`-all` shaded JAR for classpath use. Confirm both uploaded artifacts in the Nexus
UI after the first successful deployment.
