package br.com.flavioads.agendabarbearia.whatsapp;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/** Extrai mensagens de texto do payload oficial do WhatsApp Cloud API (Meta). */
@Component
public class WhatsAppPayloadParser {

    public record IncomingMessage(String from, String profileName, String text, String messageId) {}

    private final ObjectMapper mapper = new ObjectMapper();

    public List<IncomingMessage> parse(String json) {
        List<IncomingMessage> messages = new ArrayList<>();
        if (json == null || json.isBlank()) return messages;
        try {
            JsonNode root = mapper.readTree(json);
            for (JsonNode entry : root.path("entry")) {
                for (JsonNode change : entry.path("changes")) {
                    JsonNode value = change.path("value");
                    String profileName = null;
                    JsonNode contacts = value.path("contacts");
                    if (contacts.isArray() && !contacts.isEmpty()) {
                        profileName = contacts.get(0).path("profile").path("name").asText(null);
                    }
                    for (JsonNode msg : value.path("messages")) {
                        if (!"text".equals(msg.path("type").asText())) continue;
                        String from = msg.path("from").asText(null);
                        String text = msg.path("text").path("body").asText(null);
                        String id = msg.path("id").asText(null);
                        if (from != null && text != null) {
                            messages.add(new IncomingMessage(from, profileName, text, id));
                        }
                    }
                }
            }
        } catch (Exception e) {
            // Payload inválido não deve derrubar o webhook: a Meta espera 200.
            return List.of();
        }
        return messages;
    }
}
