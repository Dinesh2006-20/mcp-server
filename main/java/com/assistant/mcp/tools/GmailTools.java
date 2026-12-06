package com.assistant.mcp.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class GmailTools {

    @Tool(
            name = "create_email_draft",
            description = "Create an email draft. This currently prepares the email but does not send it."
    )
    public String createEmailDraft(

            @ToolParam(
                    description = "Recipient email address."
            )
            String to,

            @ToolParam(
                    description = "Email subject."
            )
            String subject,

            @ToolParam(
                    description = "Email message body."
            )
            String body

    ) {

        return """
                EMAIL DRAFT CREATED

                To: %s

                Subject: %s

                Body:
                %s

                Note: Gmail OAuth integration has not been enabled yet.
                """.formatted(to, subject, body);
    }
}