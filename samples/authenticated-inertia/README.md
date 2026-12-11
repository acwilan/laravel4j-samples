# Authenticated Inertia

Sign in to a React reading list, then submit an Inertia form protected by
session authentication, an authorization policy, and a CSRF token. The demo
accounts and the shared title live in memory. The saved title is visible to
both accounts until the app restarts.

## Prerequisites

- Java 25 and Node.js 24 with npm.
- The [pinned Laravel4j preview](../../README.md#install-the-pinned-framework-preview)
  installed in an isolated local Maven repository. Keep the same `MAVEN_OPTS`
  when building this sample.
- Chromium via Playwright for browser verification. The verification script installs it.

## Build and run

From the catalog root, use the shell where you installed the preview.

```sh
cd samples/authenticated-inertia
npm ci
npm run build
./mvnw -B -ntp package
java -jar target/authenticated-inertia-1.0-SNAPSHOT.jar
```

Open <http://127.0.0.1:8080>. Set `HTTP_PORT=8081` before the Java command
to use a different port. The application listens on the loopback interface.

## Walkthrough

1. Sign in as `editor@example.test` with `demo-password`. The app rotates the
   session ID and opens the reading list.
2. Select **Save title** with an empty field. The server redirects back with
   a flashed validation error beneath **Book title**.
3. Enter `The Left Hand of Darkness` and save. The page shows
   **Saved title: The Left Hand of Darkness**. Refresh to see the same title.
4. Sign out and use `viewer@example.test` with the same demo password. The
   viewer sees **Saved title: The Left Hand of Darkness** and **Only editors
   can save a title.** The server enforces the same policy on the POST route.

The React forms send Inertia's session token through `X-CSRF-Token`. Inertia
middleware checks the token before a POST handler runs. The save handler
checks the account and policy before it validates and stores the title.

## Verify

Run the same command as CI from this sample directory.

```sh
bash verify.sh
```

Playwright starts and stops a separate app instance on port 18080, configurable
with `PLAYWRIGHT_PORT`. Expect five Chromium tests to pass. They cover sign-in
and a valid save visible to both accounts, validation feedback, rejection of a missing CSRF token,
server-side denial for a viewer with a valid token, and sign-out.

## Cleanup

Stop the manually started app with Ctrl+C. Remove generated files with
`./mvnw clean` and `rm -rf node_modules test-results playwright-report` from
the sample directory.

## References

- [Laravel starter kits](https://laravel.com/docs/13.x/starter-kits)
- [Laravel session authentication](https://laravel.com/docs/13.x/authentication)
- [Laravel CSRF protection](https://laravel.com/docs/13.x/csrf)
- [Laravel validation](https://laravel.com/docs/13.x/validation)
- [Tracking issue](https://github.com/acwilan/laravel4j-samples/issues/3)
