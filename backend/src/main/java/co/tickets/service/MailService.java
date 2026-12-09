package co.tickets.service;

import co.tickets.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final String BREVO_URL = "https://api.brevo.com/v3/smtp/email";

    private final JavaMailSender mailSender;
    private final AppProperties props;
    private final RestClient restClient = RestClient.create();

    public MailService(JavaMailSender mailSender, AppProperties props) {
        this.mailSender = mailSender;
        this.props = props;
    }

    public void sendPasswordReset(String toEmail, String nombre, String resetUrl, int expirationMin) {
        String subject = "Recuperación de contraseña - Sistemas Integrados S.A.";
        String body = buildResetBody(nombre, resetUrl, expirationMin);
        try {
            if (usarBrevo()) {
                enviarPorBrevo(toEmail, nombre, subject, body);
            } else {
                enviarPorSmtp(toEmail, subject, body);
            }
            log.info("Correo de recuperación enviado a {} vía {}", toEmail, usarBrevo() ? "Brevo" : "SMTP");
        } catch (Exception ex) {
            log.error("Error enviando correo de recuperación a {}: {}", toEmail, ex.getMessage());
        }
    }

    private boolean usarBrevo() {
        String key = props.mail().brevoApiKey();
        return key != null && !key.isBlank();
    }

    /** API HTTPS (puerto 443): funciona en el plan gratuito de Render, que bloquea SMTP. */
    private void enviarPorBrevo(String toEmail, String nombre, String subject, String body) {
        Map<String, Object> payload = Map.of(
                "sender", Map.of("email", props.mail().from(), "name", nombreRemitente()),
                "to", List.of(Map.of("email", toEmail, "name", nombre != null && !nombre.isBlank() ? nombre : toEmail)),
                "subject", subject,
                "textContent", body);
        restClient.post()
                .uri(BREVO_URL)
                .header("api-key", props.mail().brevoApiKey())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();
    }

    private void enviarPorSmtp(String toEmail, String subject, String body) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(props.mail().from());
        msg.setTo(toEmail);
        msg.setSubject(subject);
        msg.setText(body);
        mailSender.send(msg);
    }

    private String nombreRemitente() {
        String n = props.mail().fromName();
        return n != null && !n.isBlank() ? n : "Sistemas Integrados S.A.";
    }

    private String buildResetBody(String nombre, String resetUrl, int expirationMin) {
        return """
                Hola %s,

                Hemos recibido una solicitud para restablecer la contraseña de tu cuenta.
                Haz clic en el siguiente enlace para continuar (válido por %d minutos):

                %s

                Si no solicitaste este cambio, puedes ignorar este correo.

                —
                Sistemas Integrados S.A.
                """.formatted(nombre != null ? nombre : "", expirationMin, resetUrl);
    }
}
