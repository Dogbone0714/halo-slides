package io.github.dogbone0714.slides.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import run.halo.mcpserver.api.McpToolDefinition;

class SlideMcpToolProviderTest {

    @Test
    void exposesNoDeleteTool() {
        var names = new SlideMcpToolProvider(null).tools().map(McpToolDefinition::name)
            .collectList().block();
        assertEquals(List.of("list_slides", "get_slide", "create_slide", "update_slide",
            "add_talk", "update_talk"), names);
        assertTrue(names.stream().noneMatch(name -> name.contains("delete")));
    }
}
