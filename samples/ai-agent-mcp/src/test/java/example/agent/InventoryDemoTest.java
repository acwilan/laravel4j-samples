package example.agent;

import io.github.acwilan.laravel4j.ai.Agent;
import io.github.acwilan.laravel4j.ai.ModelProvider;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

final class InventoryDemoTest {
    @Test
    void callsTheLocalMcpToolAndCarriesTheConversationIntoTheFollowUp() throws Exception {
        // Given
        var first = new ModelProvider.UserMessage("How many notebooks are in stock?");
        var answer = new ModelProvider.Generation("There are 7 notebooks in stock.", List.of());
        var followUp = new ModelProvider.UserMessage("Could I order five?");

        // When
        var result = InventoryDemo.run();

        // Then
        assertThat(result.stock()).isEqualTo("notebook: 7");
        assertThat(result.turns()).containsExactly(
                new Agent.Turn(Agent.Status.COMPLETED, answer.text()),
                new Agent.Turn(Agent.Status.COMPLETED, "Yes, five are available."));
        assertThat(result.requests()).hasSize(3);
        assertThat(result.requests().getLast().messages()).containsSubsequence(
                first, new ModelProvider.ToolResult("stock-1", "{\"ok\":true,\"value\":\"notebook: 7\"}"),
                answer, followUp);
    }
}
