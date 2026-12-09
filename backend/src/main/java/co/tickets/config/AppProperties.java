package co.tickets.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        Jwt jwt,
        Mail mail,
        PasswordReset passwordReset,
        Auth auth,
        Cors cors) {

    public record Jwt(String secret, int accessExpirationMin, int refreshExpirationDays) { }
    /**
     * @param from         correo remitente (en Brevo debe ser un remitente verificado)
     * @param fromName     nombre visible del remitente
     * @param brevoApiKey  si está definida, los correos salen por la API HTTPS de Brevo
     *                     (Render gratuito bloquea los puertos SMTP); si no, por SMTP
     */
    public record Mail(String from, String fromName, String brevoApiKey) { }
    public record PasswordReset(int tokenExpirationMin, String url) { }
    public record Auth(int maxFailedAttempts) { }
    public record Cors(String allowedOrigins) { }
}
