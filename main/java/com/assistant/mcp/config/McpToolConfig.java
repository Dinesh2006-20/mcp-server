package com.assistant.mcp.config;

import com.assistant.mcp.tools.CommandTools;
import com.assistant.mcp.tools.DeveloperTools;
import com.assistant.mcp.tools.GmailTools;
import com.assistant.mcp.tools.UniversalDeveloperTools;
import com.assistant.mcp.tools.WhatsappTools;
import com.assistant.mcp.tools.WorkspaceTools;
import com.assistant.mcp.tools.UniversalBuildTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpToolConfig {

    @Bean
    public ToolCallbackProvider personalAssistantTools(

            WorkspaceTools workspaceTools,

            CommandTools commandTools,

            DeveloperTools developerTools,

            UniversalDeveloperTools universalDeveloperTools,

            UniversalBuildTools universalBuildTools,

            GmailTools gmailTools,

            WhatsappTools whatsappTools

    ) {

        return MethodToolCallbackProvider.builder()

                .toolObjects(

                        workspaceTools,

                        commandTools,

                        developerTools,

                        universalDeveloperTools,

                        universalBuildTools,

                        gmailTools,

                        whatsappTools

                )

                .build();
    }
}