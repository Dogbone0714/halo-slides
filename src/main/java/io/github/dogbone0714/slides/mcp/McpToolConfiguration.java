package io.github.dogbone0714.slides.mcp;

import io.github.dogbone0714.slides.SlideService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 只有安裝了官方 MCP Server 外掛時才註冊工具。條件必須用字串形式的類別名稱，
 * 因為沒安裝時執行環境中不存在該 API。
 */
@Configuration
@ConditionalOnClass(name = "run.halo.mcpserver.api.McpToolProvider")
public class McpToolConfiguration {

    @Bean
    SlideMcpToolProvider slideMcpToolProvider(SlideService slideService) {
        return new SlideMcpToolProvider(slideService);
    }
}
