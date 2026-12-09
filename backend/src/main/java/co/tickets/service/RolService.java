package co.tickets.service;

import co.tickets.domain.Rol;
import co.tickets.dto.rol.CreateRolRequest;
import co.tickets.dto.rol.RolResponse;
import co.tickets.dto.rol.UpdateRolRequest;
import co.tickets.exception.BusinessException;
import co.tickets.exception.ConflictException;
import co.tickets.exception.NotFoundException;
import co.tickets.repository.RolRepository;
import co.tickets.repository.UsuarioRepository;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RolService {

    private final RolRepository rolRepository;
    private final UsuarioRepository usuarioRepository;
    private final MongoTemplate mongoTemplate;

    public RolService(RolRepository rolRepository,
                      UsuarioRepository usuarioRepository,
                      MongoTemplate mongoTemplate) {
        this.rolRepository = rolRepository;
        this.usuarioRepository = usuarioRepository;
        this.mongoTemplate = mongoTemplate;
    }

    public RolResponse create(CreateRolRequest req) {
        if (rolRepository.existsByCodigo(req.codigo())) {
            throw new ConflictException("Ya existe un rol con código: " + req.codigo());
        }
        Rol r = Rol.builder()
                .codigo(req.codigo())
                .nombre(req.nombre())
                .descripcion(req.descripcion())
                .permisos(req.permisos())
                .activo(req.activo() == null ? Boolean.TRUE : req.activo())
                .build();
        return RolResponse.from(rolRepository.save(r));
    }

    public List<RolResponse> listAll(Boolean activo) {
        List<Rol> items = (activo == null)
                ? rolRepository.findAll()
                : rolRepository.findAll().stream().filter(r -> activo.equals(r.getActivo())).toList();
        return items.stream().map(RolResponse::from).toList();
    }

    public RolResponse getById(String id) {
        return RolResponse.from(findOrThrow(id));
    }

    public RolResponse update(String id, UpdateRolRequest req) {
        Rol r = findOrThrow(id);
        r.setNombre(req.nombre());
        r.setDescripcion(req.descripcion());
        r.setPermisos(req.permisos());
        if (req.activo() != null) {
            r.setActivo(req.activo());
        }
        return RolResponse.from(rolRepository.save(r));
    }

    public void delete(String id) {
        Rol r = findOrThrow(id);
        long usersWithRole = mongoTemplate.count(
                Query.query(Criteria.where("roles").is(r.getCodigo())), "usuarios");
        if (usersWithRole > 0) {
            throw new BusinessException(
                    "No se puede eliminar: %d usuario(s) tienen asignado el rol %s".formatted(usersWithRole, r.getCodigo()));
        }
        rolRepository.delete(r);
    }

    /** Permisos que realmente exigen los endpoints (@PreAuthorize). Mantener sincronizado con los controllers. */
    public List<String> getCatalogoPermisos() {
        return List.of(
                "usuarios.crear", "usuarios.leer", "usuarios.actualizar",
                "roles.crear", "roles.leer", "roles.actualizar", "roles.eliminar",
                "clientes.crear", "clientes.leer", "clientes.actualizar",
                "empleados.crear", "empleados.leer", "empleados.actualizar",
                "tickets.crear", "tickets.leer", "tickets.leer_propios",
                "tickets.actualizar", "tickets.actualizar_estado",
                "tickets.asignar", "tickets.responder", "tickets.responder_propios",
                "tickets.eliminar",
                "base_conocimiento.crear", "base_conocimiento.leer",
                "base_conocimiento.actualizar", "base_conocimiento.eliminar",
                "membresias.crear", "membresias.leer", "membresias.actualizar",
                "pagos.crear", "pagos.leer", "pagos.actualizar", "pagos.eliminar",
                "capacitaciones.crear", "capacitaciones.leer", "capacitaciones.actualizar",
                "asistencias.leer", "asistencias.registrar", "asistencias.eliminar",
                "reportes.leer"
        );
    }

    private Rol findOrThrow(String id) {
        return rolRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Rol", id));
    }
}
