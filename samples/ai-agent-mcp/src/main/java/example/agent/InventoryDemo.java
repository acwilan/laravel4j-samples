package example.agent;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.acwilan.laravel4j.ai.Agent;
import io.github.acwilan.laravel4j.ai.Conversation;
import io.github.acwilan.laravel4j.ai.FakeModelProvider;
import io.github.acwilan.laravel4j.ai.ModelProvider;
import io.github.acwilan.laravel4j.core.Application;
import io.github.acwilan.laravel4j.core.Authorization;
import io.github.acwilan.laravel4j.core.Json;
import io.github.acwilan.laravel4j.core.Router;
import io.github.acwilan.laravel4j.mcp.McpEndpoint;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.spec.McpSchema;

import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

public final class InventoryDemo {
    private static final String TOOL = "check_stock";
    private static final String DESCRIPTION = "Look up the stock count for a catalog SKU.";
    private static final String SCHEMA = """
            {"type":"object","properties":{"sku":{"type":"string"}},
             "required":["sku"],"additionalProperties":false}
            """;
    private static final String DEMO_AUTHORIZATION = "Bearer local-inventory-demo";
    private static final ModelProvider.UserMessage FIRST = new ModelProvider.UserMessage("How many notebooks are in stock?");
    private static final ModelProvider.UserMessage FOLLOW_UP = new ModelProvider.UserMessage("Could I order five?");

    public static void main(String[] args) throws Exception {
        var result = run();
        result.turns().forEach(turn -> {
            if (turn.status() != Agent.Status.COMPLETED) {
                throw new IllegalStateException(turn.text());
            }
        });
        System.out.println("You: " + FIRST.text());
        System.out.println("MCP: " + result.stock());
        System.out.println("Agent: " + result.turns().getFirst().text());
        System.out.println("You: " + FOLLOW_UP.text());
        System.out.println("Agent: " + result.turns().getLast().text());
    }

    static DemoResult run() throws Exception {
        try (var server = Application.start("127.0.0.1", 0, routes())) {
            var transport = HttpClientStreamableHttpTransport.builder("http://127.0.0.1:" + server.port())
                    .endpoint("/mcp")
                    .openConnectionOnStartup(false)
                    .requestBuilder(HttpRequest.newBuilder().header("Authorization", DEMO_AUTHORIZATION))
                    .jsonMapper(McpJsonDefaults.getMapper())
                    .build();
            try (var client = McpClient.sync(transport).requestTimeout(Duration.ofSeconds(5)).build()) {
                client.initialize();
                if (client.listTools().tools().stream().noneMatch(tool -> tool.name().equals(TOOL))) {
                    throw new IllegalStateException("MCP server did not advertise " + TOOL);
                }

                var fake = new FakeModelProvider();
                fake.enqueueGeneration(new ModelProvider.Generation("", List.of(
                        new ModelProvider.ToolCall("stock-1", TOOL, "{\"sku\":\"notebook\"}"))));
                fake.enqueueGeneration(new ModelProvider.Generation("There are 7 notebooks in stock.", List.of()));
                fake.enqueueGeneration(new ModelProvider.Generation("Yes, five are available.", List.of()));

                var tool = new Agent.RegisteredTool<>(new ModelProvider.Tool(TOOL, DESCRIPTION, SCHEMA), args -> {
                    var response = client.callTool(new McpSchema.CallToolRequest(TOOL,
                            Map.of("sku", args.required("sku").asText())));
                    if (Boolean.TRUE.equals(response.isError())
                            || response.content().size() != 1
                            || !(response.content().getFirst() instanceof McpSchema.TextContent text)) {
                        throw new IllegalStateException("Expected one text result from " + TOOL);
                    }
                    return text.text();
                });
                var agent = new Agent(fake, "scripted-inventory", List.of(tool), 2);
                var conversation = new Conversation(List.of(
                        new ModelProvider.SystemMessage("Answer questions about the demo inventory.")));
                var first = agent.run(conversation, FIRST);
                var followUp = agent.run(conversation, FOLLOW_UP);
                var toolResult = conversation.history().stream()
                        .filter(ModelProvider.ToolResult.class::isInstance)
                        .map(ModelProvider.ToolResult.class::cast)
                        .findFirst().orElseThrow();
                String stock = Json.read(toolResult.text().getBytes(StandardCharsets.UTF_8), JsonNode.class)
                        .required("value").textValue();
                return new DemoResult(List.of(first, followUp), stock, fake.generationRequests());
            }
        }
    }

    private static Router routes() {
        var inventory = new Inventory(Map.of("notebook", 7));
        var policies = new Authorization<String, Ability>();
        policies.register(Inventory.class, (actor, ability, resource) -> actor.equals("demo-reader"));
        var endpoint = new McpEndpoint<>("demo-inventory", "1.0", request -> request.header("Authorization")
                .filter(DEMO_AUTHORIZATION::equals).map(ignored -> "demo-reader"), policies);
        var tool = McpSchema.Tool.builder().name(TOOL).description(DESCRIPTION)
                .inputSchema(McpJsonDefaults.getMapper(), SCHEMA).build();
        endpoint.tool(tool, StockInput.class, Ability.READ, inventory, (actor, input) ->
                McpSchema.CallToolResult.builder()
                        .addTextContent(input.sku() + ": " + inventory.counts().getOrDefault(input.sku(), 0))
                        .build());

        var router = new Router();
        endpoint.mount(router, "/mcp");
        return router;
    }

    record DemoResult(List<Agent.Turn> turns, String stock, List<ModelProvider.GenerationRequest> requests) {}
    record StockInput(String sku) {}
    private record Inventory(Map<String, Integer> counts) {}
    private enum Ability { READ }
}
