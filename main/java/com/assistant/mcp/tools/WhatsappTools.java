package com.assistant.mcp.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class WhatsappTools {

    @Tool(
            name = "prepare_whatsapp_message",
            description = "Prepare a WhatsApp message. This currently prepares the message but does not send it."
    )
    public String prepareMessage(

            @ToolParam(
                    description = "Recipient phone number including country code."
            )
            String phoneNumber,

            @ToolParam(
                    description = "Message content."
            )
            String message

    ) {

        return """
                WHATSAPP MESSAGE PREPARED

                Phone Number: %s

                Message:
                %s

                Note: WhatsApp Cloud API integration has not been enabled yet.
                """.formatted(phoneNumber, message);
    }
}