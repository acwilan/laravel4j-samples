# JSON API

Create a book with a JSON request and retrieve it from the URL returned in
the response. The sample registers two explicit Laravel4j routes, decodes the
request into a Java record, and validates it before saving it in memory.
Field errors use the [Laravel JSON validation response format](https://laravel.com/docs/13.x/validation#validation-error-response-format).

## Prerequisites

- Java 25 and a shell for the Maven wrapper and verification script.
- The [pinned Laravel4j preview](../../README.md#install-the-pinned-framework-preview)
  installed into a local Maven repository. Keep the same shell so the wrapper
  inherits its `MAVEN_OPTS`.
- `curl` for the walkthrough.

## Build and run

From the repository root:

```sh
cd samples/json-api
./mvnw package
./mvnw exec:java
```

The server listens on `127.0.0.1:8080`. Books are stored in memory for the
lifetime of the process.

## Walkthrough

In a second terminal, create a book. The title must be a non-blank string of
at most 120 characters.

```sh
curl -i http://127.0.0.1:8080/api/books \
  -H 'Content-Type: application/json' \
  -d '{"title":"The Left Hand of Darkness"}'
```

The first successful request returns `201 Created`, a
`Location: /api/books/1` header, and this JSON body:

```json
{"id":1,"title":"The Left Hand of Darkness"}
```

Retrieve the book using the path from the `Location` header:

```sh
curl -i http://127.0.0.1:8080/api/books/1
```

The response is `200 OK` with the same JSON body. A numeric ID that does
not exist returns `404 Not Found` with `{"message":"Book not found."}`.

Submit an object without a title:

```sh
curl -i http://127.0.0.1:8080/api/books \
  -H 'Content-Type: application/json' \
  -d '{}'
```

The response is `422` with field errors:

```json
{"message":"The given data was invalid.","errors":{"title":["Enter a title."]}}
```

Malformed JSON returns `400` with a JSON error message. A request with an
unsupported content type returns `415`.

## Verify and clean up

Run `bash verify.sh` from `samples/json-api` with the same Maven repository
configuration. The tests start the application on an ephemeral loopback port
and check creation, retrieval, validation, malformed JSON, and missing books.

Stop the walkthrough server with Ctrl+C to clear the in-memory catalog. Run
`./mvnw clean` from the sample directory to remove its build output.
