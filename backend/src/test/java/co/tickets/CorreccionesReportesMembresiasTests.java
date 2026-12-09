package co.tickets;

import co.tickets.domain.Membresia;
import co.tickets.domain.Ticket;
import co.tickets.domain.enums.EstadoMembresia;
import co.tickets.domain.enums.EstadoTicket;
import co.tickets.domain.enums.ModuloErp;
import co.tickets.service.MembresiaVencimientoJob;
import co.tickets.service.ReporteService;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class CorreccionesReportesMembresiasTests {

    @Autowired MongoTemplate mongoTemplate;
    @Autowired MembresiaVencimientoJob vencimientoJob;
    @Autowired ReporteService reporteService;

    @BeforeEach
    void limpiar() {
        mongoTemplate.dropCollection(Membresia.class);
        mongoTemplate.dropCollection(Ticket.class);
    }

    @Test
    void marcaComoVencidasSoloLasActivasConFechaPasada() {
        String cliente = new ObjectId().toHexString();
        LocalDate hoy = LocalDate.now();
        Membresia vencida = guardar(cliente, EstadoMembresia.activa, hoy.minusDays(7));
        Membresia vigente = guardar(cliente, EstadoMembresia.activa, hoy.plusDays(10));
        Membresia venceHoy = guardar(cliente, EstadoMembresia.activa, hoy);
        Membresia cancelada = guardar(cliente, EstadoMembresia.cancelada, hoy.minusDays(30));

        vencimientoJob.marcarVencidas();

        assertThat(estado(vencida)).isEqualTo(EstadoMembresia.vencida);
        assertThat(estado(vigente)).isEqualTo(EstadoMembresia.activa);
        assertThat(estado(venceHoy)).isEqualTo(EstadoMembresia.activa);
        assertThat(estado(cancelada)).isEqualTo(EstadoMembresia.cancelada);
    }

    @Test
    void tiempoDeResolucionIncluyeTicketsCerrados() {
        Instant cierre = Instant.now();
        Ticket t = Ticket.builder()
                .codigo("TK-TEST-1")
                .titulo("cerrado")
                .modulo(ModuloErp.values()[0])
                .estado(EstadoTicket.cerrado)
                .fechaCierre(cierre)
                .build();
        mongoTemplate.insert(t);
        // fechaCreacion la pone el auditing; se fuerza a 4 horas antes del cierre
        mongoTemplate.updateFirst(
                org.springframework.data.mongodb.core.query.Query.query(
                        org.springframework.data.mongodb.core.query.Criteria.where("_id").is(new ObjectId(t.getId()))),
                new org.springframework.data.mongodb.core.query.Update()
                        .set("fechaCreacion", cierre.minus(4, ChronoUnit.HOURS)),
                Ticket.class);

        var res = reporteService.tiempoResolucionPorModulo();

        assertThat(res).hasSize(1);
        assertThat(res.get(0).ticketsResueltos()).isEqualTo(1L);
        assertThat(res.get(0).promedioHoras()).isBetween(3.9, 4.1);
    }

    private Membresia guardar(String clienteId, EstadoMembresia estado, LocalDate vence) {
        return mongoTemplate.insert(Membresia.builder()
                .clienteId(clienteId)
                .plan("Básico")
                .estado(estado)
                .fechaInicio(vence.minusDays(30))
                .fechaVencimiento(vence)
                .build());
    }

    private EstadoMembresia estado(Membresia m) {
        return mongoTemplate.findById(m.getId(), Membresia.class).getEstado();
    }
}
