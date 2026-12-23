package br.com.flavioads.agendabarbearia.web;

import br.com.flavioads.agendabarbearia.config.AppProperties;
import br.com.flavioads.agendabarbearia.whatsapp.WhatsAppPayloadParser;
import br.com.flavioads.agendabarbearia.whatsapp.WhatsAppService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Webhook oficial do WhatsApp Cloud API.
 * GET: verificação da Meta (hub.challenge). POST: mensagens recebidas,
 * com validação de assinatura X-Hub-Signature-256 quando o app secret
 * está configurado. Sempre responde 200 para payloads aceitos, como a
 * Meta espera (evita reentregas em loop).
 */
@RestController
@RequestMapping("/webhooks/whatsapp")
public class WhatsAppWebhookController {
    private static final Logger log = LoggerFactory.getLogger(WhatsAppWebhookController.class);
    private final AppProperties props;
    private final WhatsAppPayloadParser payloadParser;
    private final WhatsAppService whatsAppService;

    public WhatsAppWebhookController(AppProperties props, WhatsAppPayloadParser payloadParser,
                                     WhatsAppService whatsAppService) {
        this.props = props; this.payloadParser = payloadParser; this.whatsAppService = whatsAppService;
    }

    @GetMapping
    public ResponseEntity<String> verify(
            @RequestParam(name = "hub.mode", required = false) String mode,
            @RequestParam(name = "hub.verify_token", required = false) String token,
            @RequestParam(name = "hub.challenge", required = false) String challenge) {
        String expected = props.whatsapp() != null ? props.whatsapp().verifyToken() : null;
        if ("subscribe".equals(mode) && expected != null && expected.equals(token)) {
            return ResponseEntity.ok(challenge);
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Token de verificação inválido.");
    }

    @PostMapping
    public ResponseEntity<Void> receive(
            @RequestBody String body,
            @RequestHeader(name = "X-Hub-Signature-256", required = false) String signature) {
        String secret = props.whatsapp() != null ? props.whatsapp().appSecret() : null;
        if (secret != null && !secret.isBlank() && !validSignature(body, signature, secret)) {
            log.warn("Webhook WhatsApp com assinatura inválida — ignorado.");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        for (WhatsAppPayloadParser.IncomingMessage msg : payloadParser.parse(body)) {
            try {
                whatsAppService.handle(msg);
            } catch (RuntimeException e) {
                log.warn("Erro ao processar mensagem WhatsApp de {}: {}", msg.from(), e.getMessage());
            }
        }
        return ResponseEntity.ok().build();
    }

    static boolean validSignature(String body, String signature, String secret) {
        if (signature == null || !signature.startsWith("sha256=")) return false;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = "sha256=" + HexFormat.of()
                    .formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
            return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }
}
