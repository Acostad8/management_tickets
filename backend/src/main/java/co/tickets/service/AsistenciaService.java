package co.tickets.service;

import co.tickets.domain.Asistencia;
import co.tickets.domain.Capacitacion;
import co.tickets.domain.Cliente;
import co.tickets.domain.enums.EstadoCapacitacion;
import co.tickets.domain.enums.ModalidadCapacitacion;
import co.tickets.dto.capacitacion.AsistenciaResponse;
import co.tickets.dto.capacitacion.RegistrarAsistenciaRequest;
import co.tickets.exception.BusinessException;
import co.tickets.exception.ConflictException;
import co.tickets.exception.NotFoundException;
import co.tickets.repository.AsistenciaRepository;
import co.tickets.repository.CapacitacionRepository;
import co.tickets.repository.ClienteRepository;
import co.tickets.security.CustomUserDetails;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AsistenciaService {

    private final AsistenciaRepository asistenciaRepository;
    private final CapacitacionRepository capacitacionRepository;
    private final ClienteRepository clienteRepository;

    public AsistenciaService(AsistenciaRepository asistenciaRepository,
                             CapacitacionRepository capacitacionRepository,
                             ClienteRepository clienteRepository) {
        this.asistenciaRepository = asistenciaRepository;
        this.capacitacionRepository = capacitacionRepository;
        this.clienteRepository = clienteRepository;
    }

    public AsistenciaResponse registrar(String capacitacionId, RegistrarAsistenciaRequest req) {
        Capacitacion cap = capacitacionRepository.findById(capacitacionId)
                .orElseThrow(() -> new NotFoundException("Capacitacion", capacitacionId));

        if (cap.getEstado() == EstadoCapacitacion.cancelada) {
            throw new BusinessException("La capacitación está cancelada");
        }
        if (cap.getEstado() == EstadoCapacitacion.finalizada) {
            throw new BusinessException("La capacitación ya finalizó");
        }

        CustomUserDetails actor = currentUser();
        if (actor != null && restringidoASuCliente(actor)) {
            String propio = actor.getUsuario().getClienteId();
            if (propio == null || !propio.equals(req.clienteId())) {
                throw new AccessDeniedException("Solo puede registrar asistentes de su propia empresa");
            }
        }

        Cliente cliente = clienteRepository.findById(req.clienteId())
                .orElseThrow(() -> new NotFoundException("Cliente", req.clienteId()));

        if (cap.getModalidad() == ModalidadCapacitacion.personalizada
                && (cap.getClientesInvitados() == null || !cap.getClientesInvitados().contains(req.clienteId()))) {
            throw new BusinessException("El cliente no está invitado a esta capacitación personalizada");
        }
        if (cap.getModalidad() == ModalidadCapacitacion.masiva
                && cap.getClientesInvitados() != null && !cap.getClientesInvitados().isEmpty()
                && !cap.getClientesInvitados().contains(req.clienteId())) {
            throw new BusinessException("El cliente no está invitado a esta capacitación");
        }

        if (asistenciaRepository.existsByCapacitacionIdAndParticipanteDocumento(capacitacionId, req.participanteDocumento())) {
            throw new ConflictException("Ya existe asistencia registrada con documento " + req.participanteDocumento());
        }

        if (cap.getCupoMaximo() != null) {
            long actuales = asistenciaRepository.countByCapacitacionId(capacitacionId);
            if (actuales >= cap.getCupoMaximo()) {
                throw new BusinessException("Cupo máximo alcanzado (" + cap.getCupoMaximo() + ")");
            }
        }

        Asistencia a = Asistencia.builder()
                .capacitacionId(capacitacionId)
                .clienteId(req.clienteId())
                .participanteNombre(req.participanteNombre())
                .participanteDocumento(req.participanteDocumento())
                .participanteCargo(req.participanteCargo())
                .participanteEmail(req.participanteEmail())
                .registradoPor(currentUserId())
                .build();
        Asistencia saved = asistenciaRepository.save(a);
        return AsistenciaResponse.from(saved, cliente.getRazonSocial());
    }

    public List<AsistenciaResponse> listByCapacitacion(String capacitacionId) {
        if (!capacitacionRepository.existsById(capacitacionId)) {
            throw new NotFoundException("Capacitacion", capacitacionId);
        }
        List<Asistencia> rows = asistenciaRepository.findByCapacitacionIdOrderByFechaRegistroAsc(capacitacionId);
        CustomUserDetails actor = currentUser();
        if (actor != null && restringidoASuCliente(actor)) {
            // Un cliente solo ve a sus propios participantes (nombres, documentos y correos son datos personales).
            String propio = actor.getUsuario().getClienteId();
            rows = rows.stream().filter(a -> propio != null && propio.equals(a.getClienteId())).toList();
        }
        Map<String, String> clientes = loadClienteNames(rows);
        return rows.stream().map(a -> AsistenciaResponse.from(a, clientes.get(a.getClienteId()))).toList();
    }

    public void delete(String id) {
        Asistencia a = asistenciaRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Asistencia", id));
        asistenciaRepository.delete(a);
    }

    private CustomUserDetails currentUser() {
        try {
            Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            if (principal instanceof CustomUserDetails cud) return cud;
        } catch (Exception ignored) { }
        return null;
    }

    /** Usuarios sin permiso de gestión de asistencias (p. ej. rol CLIENTE) solo operan sobre su propia empresa. */
    private boolean restringidoASuCliente(CustomUserDetails actor) {
        List<String> permisos = actor.getPermisos();
        return !(permisos.contains("*") || permisos.contains("asistencias.leer"));
    }

    private String currentUserId() {
        try {
            Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
            if (principal instanceof CustomUserDetails cud) return cud.getUsuarioId();
        } catch (Exception ignored) { }
        return null;
    }

    private Map<String, String> loadClienteNames(List<Asistencia> rows) {
        Set<String> ids = rows.stream().map(Asistencia::getClienteId).collect(Collectors.toSet());
        Map<String, String> result = new HashMap<>();
        clienteRepository.findAllById(ids).forEach(c -> result.put(c.getId(), c.getRazonSocial()));
        return result;
    }
}
