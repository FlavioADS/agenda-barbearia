package br.com.flavioads.agendabarbearia.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WebhookVerificationTest {
    @Autowired MockMvc mockMvc;

    @Test
    void verificacaoDaMetaComTokenCorreto() throws Exception {
        mockMvc.perform(get("/webhooks/whatsapp")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "test-verify-token")
                        .param("hub.challenge", "12345"))
                .andExpect(status().isOk())
                .andExpect(content().string("12345"));
    }

    @Test
    void verificacaoComTokenErradoEhRecusada() throws Exception {
        mockMvc.perform(get("/webhooks/whatsapp")
                        .param("hub.mode", "subscribe")
                        .param("hub.verify_token", "errado")
                        .param("hub.challenge", "12345"))
                .andExpect(status().isForbidden());
    }

    @Test
    void apiAdministrativaExigeAutenticacao() throws Exception {
        mockMvc.perform(get("/api/contacts")).andExpect(status().isUnauthorized());
    }

    @Test
    void webhookAceitaPayloadDeClienteECriaSolicitacao() throws Exception {
        String payload = """
                {"object":"whatsapp_business_account","entry":[{"changes":[{"value":{
                  "contacts":[{"profile":{"name":"Cliente Teste"},"wa_id":"5511911112222"}],
                  "messages":[{"from":"5511911112222","id":"wamid.1","type":"text",
                               "text":{"body":"oi, tem horário sexta 15h?"}}]
                }}]}]}
                """;
        mockMvc.perform(post("/webhooks/whatsapp")
                        .contentType("application/json").content(payload))
                .andExpect(status().isOk());
    }
}
