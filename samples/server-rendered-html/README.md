# Server-rendered HTML

Submit a name using a plain HTML form and see the server render a personalized
greeting. The Java routes pass data to a FreeMarker template, following the
separation of request handling and templates described in the
[Laravel views guide](https://laravel.com/docs/13.x/views).

## Prerequisites

- Java 25 and Bash for the Maven wrapper and verification script.
- The [pinned Laravel4j preview](../../README.md#install-the-pinned-framework-preview)
  installed into a local Maven repository. Keep the same shell so the wrapper
  inherits its `MAVEN_OPTS`.

## Build and run

From the repository root:

```sh
cd samples/server-rendered-html
./mvnw package
./mvnw exec:java
```

The server listens on `127.0.0.1:8080`.

## Walkthrough

1. Open [the greeting form](http://127.0.0.1:8080) in a browser. You should see
   a styled form labeled **Your name**. Opening
   [the stylesheet](http://127.0.0.1:8080/assets/greeting.css) directly shows
   the CSS served from the application's classpath.
2. Enter **Léa & Jo** and select **Say hello**. The browser posts the form to
   `/greeting` and receives a new HTML page with **Hello, Léa & Jo!**
   FreeMarker escapes the submitted value when inserting it into HTML.
3. Select **Try another name** to return to the form. Submit only spaces to
   see the form again with an inline error and an HTTP 422 response.

The submission only computes a greeting for the current response. It uses
no database, credentials, or session.

## Verify and clean up

Run `bash verify.sh` from `samples/server-rendered-html` in the same shell
you used to install the preview. The tests start Jetty on an ephemeral loopback
port, fetch the rendered form and its linked CSS, and submit valid and invalid
URL-encoded form data over HTTP.

Stop the walkthrough server with Ctrl+C. Run `./mvnw clean` from the sample
directory to remove the build output.
