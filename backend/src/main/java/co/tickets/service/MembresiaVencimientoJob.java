package co.tickets.service;

import co.tickets.domain.Membresia;
import co.tickets.domain.enums.EstadoMembresia;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Marca como vencidas las membresías activas cuya fecha de vencimiento ya pasó.
 * Se ejecuta al arrancar la aplicación y luego cada hora.
 */
@Component
public class MembresiaVencimientoJob {

    private static final Logger log = LoggerFactory.getLogger(MembresiaVencimientoJob.class);
    private static final ZoneId ZONA = ZoneId.of("America/Bogota");

    private final MongoTemplate mongoTemplate;

    public MembresiaVencimientoJob(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void alArrancar() {
        marcarVencidas();
    }

    @Scheduled(cron = "0 0 * * * *", zone = "America/Bogota")
    public void marcarVencidas() {
        try {
            LocalDate hoy = LocalDate.now(ZONA);
            Query query = new Query(Criteria.where("estado").is(EstadoMembresia.activa.name())
                    .and("fechaVencimiento").lt(hoy));
            Update update = new Update().set("estado", EstadoMembresia.vencida.name());
            long n = mongoTemplate.updateMulti(query, update, Membresia.class).getModifiedCount();
            if (n > 0) {
                log.info("Membresías marcadas como vencidas: {}", n);
            }
        } catch (Exception ex) {
            log.warn("No se pudo actualizar el vencimiento de membresías: {}", ex.getMessage());
        }
    }
}
