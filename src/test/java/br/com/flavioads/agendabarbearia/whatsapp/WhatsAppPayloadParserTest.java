package br.com.flavioads.agendabarbearia.whatsapp;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WhatsAppPayloadParserTest {
    private final WhatsAppPayloadParser parser = new WhatsAppPayloadParser();

    @Test
    void extraiMensagemDeTextoDoPayloadDaMeta() {
        String payload = """
                {
                  "object": "whatsapp_business_account",
                  "entry": [{
                    "id": "123456",
                    "changes": [{
                      "field": "messages",
                      "value": {
                        "messaging_product": "whatsapp",
                        "metadata": {"phone_number_id": "999"},
                        "contacts": [{"profile": {"name": "João Silva"}, "wa_id": "5511987654321"}],
                        "messages": [{
                          "from": "5511987654321",
                          "id": "wamid.abc",
                          "timestamp": "1798000000",
                          "type": "text",
                          "text": {"body": "sexta 15h corte"}
                        }]
                      }
                    }]
                  }]
                }
                """;
        var messages = parser.parse(payload);
        assertThat(messages).hasSize(1);
        assertThat(messages.get(0).from()).isEqualTo("5511987654321");
        assertThat(messages.get(0).profileName()).isEqualTo("João Silva");
        assertThat(messages.get(0).text()).isEqualTo("sexta 15h corte");
    }

    @Test
    void payloadDeStatusNaoGeraMensagem() {
        String payload = """
                {"object":"whatsapp_business_account","entry":[{"changes":[{"value":{
                  "statuses":[{"id":"wamid.x","status":"delivered"}]
                }}]}]}
                """;
        assertThat(parser.parse(payload)).isEmpty();
    }

    @Test
    void payloadInvalidoNaoQuebra() {
        assertThat(parser.parse("isso não é json")).isEmpty();
        assertThat(parser.parse("")).isEmpty();
    }
}
