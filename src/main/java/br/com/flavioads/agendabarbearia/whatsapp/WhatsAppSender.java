package br.com.flavioads.agendabarbearia.whatsapp;

import br.com.flavioads.agendabarbearia.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

/**
 * Envia mensagens pela Graph API da Meta apenas quando token e
 * phone-number-id estão configurados. Sem configuração, registra em log —
 * assim o sistema roda e é testável sem conta na Meta.
 */
@Component
public class WhatsAppSender {
    private static final Logger log = LoggerFactory.getLogger(WhatsAppSender.class);
    private final AppProperties props;
    private final RestClient restClient = RestClient.create();

    public WhatsAppSender(AppProperties props) {
        this.props = props;
    }

    public void sendText(String toPhoneE164Digits, String text) {
        AppProperties.Whatsapp wa = props.whatsapp();
        if (wa == null || !wa.sendingConfigured()) {
            log.info("[WhatsApp não configurado] Resposta que seria enviada para {}: {}", toPhoneE164Digits, text);
            return;
        }
        String version = wa.graphApiVersion() == null || wa.graphApiVersion().isBlank()
                ? "v21.0" : wa.graphApiVersion();
        String url = "https://graph.facebook.com/" + version + "/" + wa.phoneNumberId() + "/messages";
        try {
            restClient.post()
                    .uri(url)
                    .header("Authorization", "Bearer " + wa.accessToken())
                    .body(Map.of(
                            "messaging_product", "whatsapp",
                            "to", toPhoneE164Digits,
                            "type", "text",
                            "text", Map.of("body", text)))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException e) {
            log.warn("Falha ao enviar mensagem WhatsApp para {}: {}", toPhoneE164Digits, e.getMessage());
        }
    }
}
