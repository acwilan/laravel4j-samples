# Laravel4j Samples development guidelines

This repository contains standalone applications that teach one Laravel4j
workflow each. Use the [catalog](README.md) to find the owning issue, app
README, and prerequisites.

## Make changes in the sample

- Check `git status` before editing and preserve work already in the checkout.
  Read the owning issue, the sample's README, and the affected entry points and
  tests before making changes.
- Use the public Laravel4j APIs available at the pinned preview. Keep routes
  explicit, use constructor injection where applicable, and favor straightforward
  Java types. Keep framework changes in the framework repository.
- Keep every app independently buildable under `samples/<name>/`. Include a
  standalone POM, checked-in Maven wrapper, README, and `verify.sh`. Update the
  catalog when the sample lands or its workflow or prerequisites change.
- Keep setup, build and run commands, the walkthrough and expected result,
  verification, and cleanup in the sample README. Document configuration with
  example values. Keep credentials and generated output out of version control.

## Build against the preview

- Use Java 25 and the sample's `./mvnw`. Follow the root README to install the
  exact revision in `framework-commit.txt` into a fresh local Maven repository.
  Use that same repository for the sample build and preserve inherited
  `MAVEN_OPTS` in scripts.
- Use Node.js 24 where needed. Commit the npm lockfile and update it when
  dependencies change. Use `npm ci` for repeatable installs.
- Update the shared pin deliberately. Choose a framework commit that passed
  Verify, update the sample POMs if the Maven version changed, and verify every
  sample against the new pin.

## Verify locally and in CI

- Run `bash verify.sh` from the affected sample directory. Keep it aligned
  with the README and make failures exit nonzero. CI discovers apps by
  `samples/*/pom.xml` and runs each sample's script from its directory.
- Use PostgreSQL 18 where required. Have the script start disposable local
  services, wait for readiness, and tear them down on exit. Apply migrations to
  a clean test database and use deterministic fixtures. Use local fakes for
  external providers so required checks run without vendor credentials.
- Use JUnit Jupiter with AssertJ for Java tests and Playwright's `expect` for
  browser checks. Label setup, action, and assertions with `Given`, `When`,
  and `Then` comments. Exercise the documented workflow through its normal
  entry point and cover failure cases called out in the issue.
- When troubleshooting CI, start with the first failing step in the
  [Verify workflow](.github/workflows/verify.yml). Report the checks you ran
  and any gaps. Use Conventional Commits for commit subjects and PR titles.
