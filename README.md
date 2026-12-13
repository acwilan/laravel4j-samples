# Laravel4j Samples

Each sample is an independent Java 25 application that demonstrates one
[Laravel4j](https://github.com/acwilan/laravel4j) workflow. The catalog follows
the setup-first structure of the [Laravel starter kits guide](https://laravel.com/docs/13.x/starter-kits).

To create a new application instead of building these samples, install the
`laravel4j` wrapper with `curl` or Homebrew and run `laravel4j new <app>`; see
the [framework README](https://github.com/acwilan/laravel4j#generate-and-run-an-app).
The samples here build the pinned `-SNAPSHOT` artifacts from source, as shown
under [Install the pinned framework preview](#install-the-pinned-framework-preview).

## Catalog

Available samples link to their README. Planned samples link to their tracking issue.

| Sample | Workflow | Prerequisites in addition to Java 25 |
| --- | --- | --- |
| [JSON API](samples/json-api/README.md) | Create and retrieve a JSON resource and check a validation error | None |
| [Authenticated Inertia](samples/authenticated-inertia/README.md) | Sign in and submit a CSRF-protected form in a browser | Node.js 24, Chromium via Playwright |
| [Database application](samples/database/README.md) | Migrate and seed an order catalog, query related records, and commit or roll back a checkout | PostgreSQL 18, Docker for verification |
| [Server-rendered HTML](samples/server-rendered-html/README.md) | Render a FreeMarker view, serve a static asset, and submit a form | None |
| [Background jobs](samples/background-jobs/README.md) | Run a web process and worker, retry a failed job, and invoke a scheduled command | PostgreSQL 18, Docker for verification |
| [Application services](samples/application-services/README.md) | Store a file, cache a result, and verify delivery with a local notification fake | None |
| [AI agent and MCP](samples/ai-agent-mcp/README.md) | Run a deterministic conversation and invoke a tool with a local MCP client | None |
| [Scoped API tokens](samples/scoped-api-tokens/README.md) | Issue, use, and revoke a bearer token on a scope-protected route | PostgreSQL 18, Docker for verification |

## Install the pinned framework preview

[framework-commit.txt](framework-commit.txt) pins the exact framework source
for the `0.1.0-SNAPSHOT` Maven artifacts. Run these commands from this
repository root in Bash or Zsh with Java 25:

```sh
samples_dir="$PWD"
preview_dir=$(mktemp -d)
git clone https://github.com/acwilan/laravel4j.git "$preview_dir/framework"
git -C "$preview_dir/framework" checkout --detach "$(cat framework-commit.txt)"
export MAVEN_OPTS="${MAVEN_OPTS:+$MAVEN_OPTS }-Dmaven.repo.local=$preview_dir/m2"
(cd "$preview_dir/framework" && ./mvnw -B -ntp install -DskipTests)
cd "$samples_dir"
```

Use that shell for the sample's build and verification so its Maven wrapper
uses the same local Maven repository. Verify runs on pull requests, pushes to
`main`, and manual dispatches. With an empty catalog it checks the preview
installation. Each sample matrix job installs the exact
framework commit and verifies one application with an isolated Maven repository.

## Add a sample

1. Put a standalone Maven application in `samples/<name>/`. Include its own
   `pom.xml`, checked-in Maven wrapper, `README.md`, and `verify.sh`.
   Match the framework Maven version at the pinned commit. If the app uses Node,
   include `package.json` and the npm lockfile and use Node.js 24.
2. Give the README a short description of the workflow, prerequisites and
   configuration, commands to build and run it, a walkthrough with expected
   results, and verification and cleanup commands. Use example values for
   configuration and local substitutes for external providers.
3. Make `bash verify.sh` run the documented verification from the application
   directory. Use `./mvnw` and preserve the inherited `MAVEN_OPTS`. Start and
   wait for required local services, such as PostgreSQL 18 via Docker Compose,
   and tear them down on exit, including after a test failure. Install browser
   test dependencies where applicable and keep the required checks independent
   of live vendor credentials.
4. Update the catalog with the sample README link, demonstrated workflow, and
   prerequisites. CI discovers `samples/*/pom.xml` automatically and sets up
   Node.js 24 for apps with a `package.json`.

## Update the preview pin

Choose a framework commit that passed its Verify workflow. Replace
`framework-commit.txt` with the full lowercase commit SHA. If the reactor
version changed, update the sample POMs and the version documented above in the
same PR. Install the new revision into a fresh Maven repository and verify
each sample before merging.
