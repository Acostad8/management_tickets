package co.tickets;

import co.tickets.domain.*;
import co.tickets.domain.embedded.RespuestaTicket;
import co.tickets.domain.enums.*;
import co.tickets.dto.capacitacion.RegistrarAsistenciaRequest;
import co.tickets.dto.pago.CreatePagoRequest;
import co.tickets.dto.ticket.CreateTicketRequest;
import co.tickets.dto.ticket.TicketResponse;
import co.tickets.dto.usuario.UpdateUsuarioRequest;
import co.tickets.exception.NotFoundException;
import co.tickets.security.CustomUserDetails;
import co.tickets.service.*;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class RevisionSeguridadYReglasTests {

    private static final List<String> PERMISOS_CLIENTE = List.of(
            "tickets.crear", "tickets.leer_propios", "tickets.responder_propios",
            "base_conocimiento.leer", "capacitaciones.leer", "asistencias.registrar");

    @Autowired MongoTemplate mongo;
    @Autowired TicketService ticketService;
    @Autowired UsuarioService usuarioService;
    @Autowired AsistenciaService asistenciaService;
    @Autowired PagoService pagoService;
    @Autowired RolService rolService;

    private Cliente empresaA;
    private Cliente empresaB;

    @BeforeEach
    void datos() {
        for (Class<?> c : List.of(Ticket.class, Usuario.class, Cliente.class, Empleado.class,
                Capacitacion.class, Asistencia.class, Membresia.class, Pago.class)) {
            mongo.dropCollection(c);
        }
        empresaA = mongo.insert(Cliente.builder().nit("1-1").razonSocial("Empresa A").build());
        empresaB = mongo.insert(Cliente.builder().nit("2-2").razonSocial("Empresa B").build());
    }

    @AfterEach
    void limpiarContexto() {
        SecurityContextHolder.clearContext();
    }

    // ---------- helpers ----------

    private CustomUserDetails comoCliente(Cliente empresa) {
        Usuario u = mongo.insert(Usuario.builder()
                .email("c" + new ObjectId() + "@a.co").nombre("Cliente").passwordHash("x")
                .clienteId(empresa.getId()).roles(List.of("CLIENTE")).build());
        return autenticar(u, PERMISOS_CLIENTE);
    }

    private CustomUserDetails comoAdmin() {
        Usuario u = mongo.insert(Usuario.builder()
                .email("a" + new ObjectId() + "@a.co").nombre("Admin").passwordHash("x")
                .roles(List.of("ADMIN")).build());
        return autenticar(u, List.of("*"));
    }

    private CustomUserDetails autenticar(Usuario u, List<String> permisos) {
        CustomUserDetails cud = new CustomUserDetails(u, permisos);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(cud, null, cud.getAuthorities()));
        return cud;
    }

    private Ticket ticketDe(Cliente empresa) {
        Ticket t = Ticket.builder().codigo("TK-" + new ObjectId()).titulo("t").descripcion("d")
                .tipo(TipoTicket.incidente).modulo(ModuloErp.compras).prioridad(PrioridadTicket.media)
                .estado(EstadoTicket.en_proceso).clienteId(empresa.getId()).build();
        t.getRespuestas().add(RespuestaTicket.builder().mensaje("pública").esInterno(false).fecha(Instant.now()).build());
        t.getRespuestas().add(RespuestaTicket.builder().mensaje("NOTA INTERNA").esInterno(true).fecha(Instant.now()).build());
        return mongo.insert(t);
    }

    // ---------- seguridad ----------

    @Test
    void clienteNoPuedeCambiarSuEmpresaEditandoSuPerfil() {
        CustomUserDetails cliente = comoCliente(empresaA);
        String id = cliente.getUsuarioId();

        usuarioService.update(id, new UpdateUsuarioRequest(
                cliente.getUsuario().getEmail(), "Nuevo nombre", null, null, empresaB.getId()));

        Usuario guardado = mongo.findById(id, Usuario.class);
        assertThat(guardado.getNombre()).isEqualTo("Nuevo nombre");
        assertThat(guardado.getClienteId()).isEqualTo(empresaA.getId());
    }

    @Test
    void adminSiPuedeCambiarLaEmpresaDeUnUsuario() {
        Usuario u = mongo.insert(Usuario.builder().email("x@a.co").nombre("X").passwordHash("x")
                .clienteId(empresaA.getId()).roles(List.of("CLIENTE")).build());
        comoAdmin();

        usuarioService.update(u.getId(), new UpdateUsuarioRequest("x@a.co", "X", null, null, empresaB.getId()));

        assertThat(mongo.findById(u.getId(), Usuario.class).getClienteId()).isEqualTo(empresaB.getId());
    }

    @Test
    void clienteNoRecibeNotasInternas() {
        Ticket t = ticketDe(empresaA);
        CustomUserDetails cliente = comoCliente(empresaA);

        TicketResponse r = ticketService.getById(t.getId(), cliente);

        assertThat(r.respuestas()).extracting(RespuestaTicket::getMensaje).containsExactly("pública");
    }

    @Test
    void personalDeSoporteSiVeLasNotasInternas() {
        Ticket t = ticketDe(empresaA);
        CustomUserDetails admin = comoAdmin();

        assertThat(ticketService.getById(t.getId(), admin).respuestas()).hasSize(2);
    }

    @Test
    void clienteNoPuedeVerTicketDeOtraEmpresaYRecibe403() {
        Ticket ajeno = ticketDe(empresaB);
        CustomUserDetails cliente = comoCliente(empresaA);

        assertThatThrownBy(() -> ticketService.getById(ajeno.getId(), cliente))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void clienteNoPuedeRegistrarAsistentesDeOtraEmpresaNiVerlos() {
        Capacitacion cap = mongo.insert(Capacitacion.builder().titulo("c").modulo(ModuloErp.compras)
                .modalidad(ModalidadCapacitacion.masiva).fechaProgramada(Instant.now()).build());
        mongo.insert(Asistencia.builder().capacitacionId(cap.getId()).clienteId(empresaB.getId())
                .participanteNombre("Ajeno").participanteDocumento("999").build());

        comoCliente(empresaA);

        assertThatThrownBy(() -> asistenciaService.registrar(cap.getId(),
                new RegistrarAsistenciaRequest(empresaB.getId(), "Yo", "123", null, null)))
                .isInstanceOf(AccessDeniedException.class);

        asistenciaService.registrar(cap.getId(),
                new RegistrarAsistenciaRequest(empresaA.getId(), "Yo", "123", null, null));

        assertThat(asistenciaService.listByCapacitacion(cap.getId()))
                .extracting(a -> a.participanteNombre()).containsExactly("Yo");
    }

    // ---------- integridad ----------

    @Test
    void noSeCreanTicketsParaClientesInexistentes() {
        CustomUserDetails admin = comoAdmin();
        String inexistente = new ObjectId().toHexString();

        assertThatThrownBy(() -> ticketService.create(new CreateTicketRequest(
                "t", "d", TipoTicket.incidente, ModuloErp.compras, null, inexistente, null), admin))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void noSeAsignaATicketsUnEmpleadoInexistente() {
        Ticket t = ticketDe(empresaA);
        CustomUserDetails admin = comoAdmin();

        assertThatThrownBy(() -> ticketService.asignar(t.getId(), new ObjectId().toHexString(), admin))
                .isInstanceOf(NotFoundException.class);
    }

    // ---------- pagos ----------

    private Membresia membresia(EstadoMembresia estado, LocalDate vence) {
        return mongo.insert(Membresia.builder().clienteId(empresaA.getId()).plan("Básico")
                .precio(new BigDecimal("100000")).estado(estado)
                .fechaInicio(vence.minusDays(30)).fechaVencimiento(vence).build());
    }

    private void pagar(Membresia m, String valor) {
        pagoService.registrarPago(new CreatePagoRequest(empresaA.getId(), m.getId(),
                new BigDecimal(valor), LocalDate.now(), MedioPago.efectivo, null, null));
    }

    @Test
    void pagoParcialNoDejaLaMembresiaAlDiaYElCompletoSi() {
        comoAdmin();
        Membresia m = membresia(EstadoMembresia.activa, LocalDate.now().plusDays(20));

        pagar(m, "50000");
        assertThat(mongo.findById(m.getId(), Membresia.class).getPagoAlDia()).isFalse();

        pagar(m, "50000");
        assertThat(mongo.findById(m.getId(), Membresia.class).getPagoAlDia()).isTrue();
    }

    @Test
    void pagarUnaMembresiaYaVencidaNoLaReactiva() {
        comoAdmin();
        Membresia m = membresia(EstadoMembresia.vencida, LocalDate.now().minusDays(5));

        pagar(m, "100000");

        assertThat(mongo.findById(m.getId(), Membresia.class).getEstado()).isEqualTo(EstadoMembresia.vencida);
    }

    @Test
    void pagarUnaMembresiaSuspendidaVigenteLaReactiva() {
        comoAdmin();
        Membresia m = membresia(EstadoMembresia.suspendida, LocalDate.now().plusDays(5));

        pagar(m, "100000");

        assertThat(mongo.findById(m.getId(), Membresia.class).getEstado()).isEqualTo(EstadoMembresia.activa);
    }

    // ---------- permisos ----------

    @Test
    void elCatalogoDePermisosCoincideConLosQueExigenLosEndpoints() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        Set<String> usados = new TreeSet<>();
        Pattern p = Pattern.compile("'([a-z_]+\\.[a-z_]+)'");
        for (var bd : scanner.findCandidateComponents("co.tickets.controller")) {
            Class<?> c = Class.forName(bd.getBeanClassName());
            List<PreAuthorize> anns = new ArrayList<>();
            Optional.ofNullable(c.getAnnotation(PreAuthorize.class)).ifPresent(anns::add);
            for (Method m : c.getDeclaredMethods()) {
                Optional.ofNullable(m.getAnnotation(PreAuthorize.class)).ifPresent(anns::add);
            }
            for (PreAuthorize a : anns) {
                Matcher mt = p.matcher(a.value());
                while (mt.find()) usados.add(mt.group(1));
            }
        }
        assertThat(new TreeSet<>(rolService.getCatalogoPermisos())).isEqualTo(usados);
    }
}
