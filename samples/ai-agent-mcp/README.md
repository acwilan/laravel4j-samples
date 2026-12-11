# AI agent and MCP

Run a two-turn inventory conversation with Laravel4j's fake model provider.
The agent calls a read-only MCP tool over loopback HTTP to look up the sample
stock count. The model replies are scripted and the MCP server looks up the
stock in an in-memory catalog.

## Prerequisites

Use Java 25 and install the [catalog's pinned framework preview](../../README.md#install-the-pinned-framework-preview).
Keep the same shell so the included Maven wrapper uses the local Maven
repository from that setup. The sample needs no provider credentials or
external services.

## Build and run

From the samples repository root, run:

```sh
cd samples/ai-agent-mcp
./mvnw -B -ntp package
./mvnw -B -ntp exec:exec
```

The demo starts the Laravel4j MCP endpoint at `/mcp` on an available
`127.0.0.1` port. The local Java MCP client initializes, discovers
`check_stock`, and invokes it when the fake model requests a lookup. The
endpoint uses the sample's fixed `Bearer local-inventory-demo` header to
demonstrate Laravel4j's MCP authorization. This value is built in and is only
for the loopback demo.

The transcript includes:

```text
You: How many notebooks are in stock?
MCP: notebook: 7
Agent: There are 7 notebooks in stock.
You: Could I order five?
Agent: Yes, five are available.
```

The follow-up uses the same conversation. The agent sends the first question,
tool call and stock result, and first reply back to the fake provider with the
follow-up question.

## Verify and clean up

Run `bash verify.sh` from this directory. The integration test checks both
completed turns, the stock result returned over MCP, and the history the
provider receives on the follow-up.

The client and loopback server close at the end of each run. Remove build
outputs with `./mvnw clean`.

## References

- [Laravel AI SDK documentation](https://laravel.com/docs/13.x/ai-sdk)
- [Laravel MCP documentation](https://laravel.com/docs/13.x/mcp)
