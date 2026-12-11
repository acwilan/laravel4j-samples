# Application services

Submit a note to save its UTF-8 text on a local disk and record a notification
in a fake outbox. Read the note summary twice to see the application compute
the file size on a cache miss and reuse the cached result on a hit.

The sample uses Laravel4j's `LocalStorage`, `MemoryCacheStore`, and
`NotificationFake`. The workflow follows Laravel's [local disk](https://laravel.com/docs/13.x/filesystem#the-local-driver),
[retrieve-and-store cache pattern](https://laravel.com/docs/13.x/cache#retrieve-and-store),
and [notification testing](https://laravel.com/docs/13.x/notifications#testing).

## Prerequisites

- Java 25 and a shell for the included Maven wrapper.
- The [pinned Laravel4j preview](../../README.md#install-the-pinned-framework-preview)
  installed locally. Keep the same shell so the wrapper inherits `MAVEN_OPTS`.
- `curl` for the walkthrough.

Storage, caching, and notification delivery use the local filesystem and the
running process. The workflow requires no vendor accounts or background services.

## Build and run

From the repository root:

```sh
cd samples/application-services
./mvnw package
./mvnw exec:java
```

The server listens on `127.0.0.1:8080`. It writes files under
`target/note-storage/notes/`. Summary cache entries expire after five minutes.
The cache and the fake outbox start empty each time the process starts.

## Walkthrough

In a second terminal, submit a note with a recipient address.

```sh
curl -i http://127.0.0.1:8080/api/notes \
  -H 'Content-Type: application/json' \
  -d '{"content":"Hello storage","recipient":"reader@example.test"}'
```

Expect `201 Created`, a JSON body with the generated `id`, and a
`Location: /api/notes/<id>` header. From the sample directory, set `note_id`
to the returned UUID and check the stored text.

```sh
note_id='<id>'
cat "target/note-storage/notes/$note_id.txt"
curl -i "http://127.0.0.1:8080/api/notes/$note_id"
curl -i "http://127.0.0.1:8080/api/notes/$note_id"
```

The file contains `Hello storage`. Both reads return `200 OK` with
`{"id":"<id>","bytes":13}`. The first has `X-Cache: MISS`. A repeat read
within five minutes has `X-Cache: HIT`.

Inspect the recorded delivery.

```sh
curl -i http://127.0.0.1:8080/api/outbox
```

On a fresh run, the outbox contains one entry with channel `mail`, recipient
`reader@example.test`, subject `Note saved`, and the generated ID in the
message body. The fake records the delivery in memory.

## Verify and clean up

Run `bash verify.sh` from `samples/application-services`. The checks use a
temporary storage directory and an ephemeral loopback port. They verify the
stored bytes, cache miss and hit, fake delivery, invalid input, and missing notes.

Stop the server with Ctrl+C. Run `./mvnw clean` from the sample directory to
remove build output and the locally stored notes.
