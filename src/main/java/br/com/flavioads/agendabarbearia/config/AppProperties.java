package br.com.flavioads.agendabarbearia.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(Admin admin, Business business, Whatsapp whatsapp) {
    public record Admin(String username, String password) {}
    public record Business(String openTime, String closeTime) {}
    public record Whatsapp(String verifyToken, String accessToken, String phoneNumberId,
                           String appSecret, String barberPhone, String graphApiVersion) {
        public boolean sendingConfigured() {
            return accessToken != null && !accessToken.isBlank()
                    && phoneNumberId != null && !phoneNumberId.isBlank();
        }
    }
}
