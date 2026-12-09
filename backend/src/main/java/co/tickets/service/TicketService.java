package co.tickets.service;

import co.tickets.domain.Ticket;
import co.tickets.domain.embedded.HistorialEstado;
import co.tickets.domain.embedded.RespuestaTicket;
import co.tickets.domain.embedded.SolucionTicket;
import co.tickets.domain.enums.EstadoTicket;
import co.tickets.domain.enums.ModuloErp;
import co.tickets.domain.enums.PrioridadTicket;
import co.tickets.dto.ticket.*;
import co.tickets.exception.BusinessException;
import co.tickets.exception.NotFoundException;
import co.tickets.domain.Empleado;
import co.tickets.domain.enums.EstadoEmpleado;
import co.tickets.repository.ClienteRepository;
import co.tickets.repository.EmpleadoRepository;
import co.tickets.repository.TicketRepository;
import co.tickets.security.CustomUserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

@Service
public class TicketService {

    private final TicketRepository ticketRepository;
    private final TicketCounterService counterService;
    private final MongoTemplate mongoTemplate;
    private final ClienteRepository clienteRepository;
    private final EmpleadoRepository empleadoRepository;

    public TicketService(TicketRepository ticketRepository,
                         TicketCounterService counterService,
                         MongoTemplate mongoTemplate,
                         ClienteRepository clienteRepository,
                         EmpleadoRepository empleadoRepository) {
        this.ticketRepository = ticketRepository;
        this.counterService = counterService;
        this.mongoTemplate = mongoTemplate;
        this.clienteRepository = clienteRepository;
        this.empleadoRepository = empleadoRepository;
    }

    public TicketResponse create(CreateTicketRequest req, CustomUserDetails current) {
        String clienteId = resolveClienteId(req.clienteId(), current);
        if (!clienteRepository.existsById(clienteId)) {
            throw new NotFoundException("Cliente", clienteId);
        }

        String codigo = counterService.nextCodigo(clienteId);
        Instant now = Instant.now();

        HistorialEstado inicial = HistorialEstado.builder()
                .estadoAnterior(null)
                .estadoNuevo(EstadoTicket.nuevo.name())
                .usuarioId(current.getUsuarioId())
                .fecha(now)
                .build();

        Ticket t = Ticket.builder()
                .codigo(codigo)
                .titulo(req.titulo())
                .descripcion(req.descripcion())
                .tipo(req.tipo())
                .clienteId(clienteId)
                .usuarioId(current.getUsuarioId())
                .modulo(req.modulo())
                .prioridad(req.prioridad() != null ? req.prioridad() : PrioridadTicket.media)
                .estado(EstadoTicket.nuevo)
                .detallesEspecificos(req.detallesEspecificos() != null ? req.detallesEspecificos() : new LinkedHashMap<>())
                .respuestas(new ArrayList<>())
                .historialEstados(new ArrayList<>(List.of(inicial)))
                .build();

        return toResponse(ticketRepository.save(t), current);
    }

    public Page<TicketResponse> list(FilterParams f, Pageable pageable, CustomUserDetails current) {
        Query query = new Query().with(pageable);

        if (isClienteOnly(current)) {
            if (current.getUsuario().getClienteId() == null) {
                return new PageImpl<>(List.of(), pageable, 0);
            }
            query.addCriteria(Criteria.where("clienteId").is(new org.bson.types.ObjectId(current.getUsuario().getClienteId())));
        } else if (f.clienteId != null && !f.clienteId.isBlank()) {
            query.addCriteria(Criteria.where("clienteId").is(new org.bson.types.ObjectId(f.clienteId)));
        }

        if (f.modulo != null)    query.addCriteria(Criteria.where("modulo").is(f.modulo.name()));
        if (f.estado != null)    query.addCriteria(Criteria.where("estado").is(f.estado.name()));
        if (f.prioridad != null) query.addCriteria(Criteria.where("prioridad").is(f.prioridad.name()));
        if (f.tipo != null)      query.addCriteria(Criteria.where("tipo").is(f.tipo.name()));
        if (f.empleadoAsignadoId != null && !f.empleadoAsignadoId.isBlank())
            query.addCriteria(Criteria.where("empleadoAsignadoId").is(new org.bson.types.ObjectId(f.empleadoAsignadoId)));
        if (f.codigo != null && !f.codigo.isBlank())
            query.addCriteria(Criteria.where("codigo").regex(".*" + java.util.regex.Pattern.quote(f.codigo) + ".*", "i"));
        if (f.titulo != null && !f.titulo.isBlank())
            query.addCriteria(Criteria.where("titulo").regex(".*" + java.util.regex.Pattern.quote(f.titulo) + ".*", "i"));
        if (f.fechaDesde != null)
            query.addCriteria(Criteria.where("fechaCreacion").gte(f.fechaDesde));
        if (f.fechaHasta != null)
            query.addCriteria(Criteria.where("fechaCreacion").lte(f.fechaHasta));

        long total = mongoTemplate.count(Query.of(query).limit(-1).skip(-1), Ticket.class);
        List<Ticket> items = mongoTemplate.find(query, Ticket.class);
        List<TicketResponse> dtos = items.stream().map(TicketResponse::summary).toList();
        return new PageImpl<>(dtos, pageable, total);
    }

    public TicketResponse getById(String id, CustomUserDetails current) {
        Ticket t = findOrThrow(id);
        enforceClienteOwnership(t, current);
        return toResponse(t, current);
    }

    public TicketResponse update(String id, UpdateTicketRequest req, CustomUserDetails current) {
        Ticket t = findOrThrow(id);
        enforceClienteOwnership(t, current);

        if (t.getEstado() == EstadoTicket.cerrado) {
            throw new BusinessException("No se puede modificar un ticket cerrado");
        }

        t.setTitulo(req.titulo());
        t.setDescripcion(req.descripcion());
        if (req.prioridad() != null) t.setPrioridad(req.prioridad());
        if (req.detallesEspecificos() != null) t.setDetallesEspecificos(req.detallesEspecificos());

        return toResponse(ticketRepository.save(t), current);
    }

    public TicketResponse asignar(String id, String empleadoId, CustomUserDetails current) {
        Ticket t = findOrThrow(id);
        if (t.getEstado() == EstadoTicket.cerrado) {
            throw new BusinessException("No se puede asignar un ticket cerrado");
        }
        Empleado empleado = empleadoRepository.findById(empleadoId)
                .orElseThrow(() -> new NotFoundException("Empleado", empleadoId));
        if (empleado.getEstado() != EstadoEmpleado.activo) {
            throw new BusinessException("El empleado está inactivo y no puede recibir tickets");
        }
        t.setEmpleadoAsignadoId(empleadoId);
        return toResponse(ticketRepository.save(t), current);
    }

    public TicketResponse cambiarEstado(String id, EstadoTicket nuevo, CustomUserDetails current) {
        Ticket t = findOrThrow(id);
        EstadoTicket actual = t.getEstado();

        if (actual == nuevo) {
            throw new BusinessException("El ticket ya está en estado " + nuevo);
        }
        if (!actual.canTransitionTo(nuevo)) {
            throw new BusinessException("Transición no permitida: %s → %s".formatted(actual, nuevo));
        }

        Instant now = Instant.now();
        t.setEstado(nuevo);
        t.getHistorialEstados().add(HistorialEstado.builder()
                .estadoAnterior(actual.name())
                .estadoNuevo(nuevo.name())
                .usuarioId(current.getUsuarioId())
                .fecha(now)
                .build());

        if (nuevo == EstadoTicket.cerrado || nuevo == EstadoTicket.resuelto) {
            if (t.getFechaCierre() == null) t.setFechaCierre(now);
        } else {
            t.setFechaCierre(null);
        }

        return toResponse(ticketRepository.save(t), current);
    }

    public TicketResponse crearRespuesta(String id, CrearRespuestaRequest req, CustomUserDetails current) {
        Ticket t = findOrThrow(id);
        enforceClienteOwnership(t, current);

        boolean esInterno = Boolean.TRUE.equals(req.esInterno());

        if (esInterno && isClienteOnly(current)) {
            throw new AccessDeniedException("Clientes no pueden crear notas internas");
        }

        t.getRespuestas().add(RespuestaTicket.builder()
                .usuarioId(current.getUsuarioId())
                .mensaje(req.mensaje())
                .fecha(Instant.now())
                .esInterno(esInterno)
                .build());

        return toResponse(ticketRepository.save(t), current);
    }

    public TicketResponse registrarSolucion(String id, RegistrarSolucionRequest req, CustomUserDetails current) {
        Ticket t = findOrThrow(id);
        if (t.getEstado() == EstadoTicket.cerrado) {
            throw new BusinessException("No se puede modificar un ticket cerrado");
        }
        t.setSolucion(SolucionTicket.builder()
                .descripcion(req.descripcion())
                .documentadoPor(current.getUsuarioId())
                .fecha(Instant.now())
                .build());
        return toResponse(ticketRepository.save(t), current);
    }

    public void delete(String id) {
        Ticket t = findOrThrow(id);
        ticketRepository.delete(t);
    }

    // ---- helpers ----

    /** Respuesta del ticket; a los usuarios cliente nunca se les envían las notas internas. */
    private TicketResponse toResponse(Ticket t, CustomUserDetails current) {
        TicketResponse r = TicketResponse.from(t);
        if (current == null || !isClienteOnly(current) || r.respuestas() == null) {
            return r;
        }
        List<RespuestaTicket> publicas = r.respuestas().stream()
                .filter(x -> !Boolean.TRUE.equals(x.getEsInterno()))
                .toList();
        return new TicketResponse(r.id(), r.codigo(), r.titulo(), r.descripcion(), r.tipo(),
                r.clienteId(), r.usuarioId(), r.empleadoAsignadoId(), r.modulo(), r.prioridad(), r.estado(),
                r.detallesEspecificos(), publicas, r.solucion(), r.historialEstados(),
                r.fechaCreacion(), r.fechaActualizacion(), r.fechaCierre());
    }

    private Ticket findOrThrow(String id) {
        return ticketRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Ticket", id));
    }

    private String resolveClienteId(String requestClienteId, CustomUserDetails current) {
        String own = current.getUsuario().getClienteId();
        if (isClienteOnly(current)) {
            if (own == null) {
                throw new BusinessException("Usuario cliente sin clienteId asociado");
            }
            return own;
        }
        if (requestClienteId == null || requestClienteId.isBlank()) {
            if (own != null) return own;
            throw new BusinessException("Debe especificar clienteId");
        }
        return requestClienteId;
    }

    private void enforceClienteOwnership(Ticket t, CustomUserDetails current) {
        if (isClienteOnly(current)) {
            String own = current.getUsuario().getClienteId();
            if (own == null || !own.equals(t.getClienteId())) {
                throw new AccessDeniedException("No tiene acceso a este ticket");
            }
        }
    }

    private boolean isClienteOnly(CustomUserDetails current) {
        boolean hasFullAccess = current.getPermisos().contains("*")
                || current.getPermisos().contains("tickets.leer");
        return !hasFullAccess;
    }

    public static class FilterParams {
        public String codigo;
        public String titulo;
        public String clienteId;
        public ModuloErp modulo;
        public EstadoTicket estado;
        public PrioridadTicket prioridad;
        public co.tickets.domain.enums.TipoTicket tipo;
        public String empleadoAsignadoId;
        public Instant fechaDesde;
        public Instant fechaHasta;
    }
}
