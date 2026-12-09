package co.tickets;

import co.tickets.bootstrap.IndexInitializer;
import co.tickets.domain.PasswordResetToken;
import co.tickets.domain.Usuario;
import co.tickets.dto.usuario.UpdateUsuarioRequest;
import co.tickets.exception.BusinessException;
import co.tickets.security.CustomUserDetails;
import co.tickets.service.AuthService;
import co.tickets.service.UsuarioService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class RecuperacionContrasenaTests {

    @Autowired MongoTemplate mongo;
    @Autowired AuthService authService;
    @Autowired UsuarioService usuarioService;
    @Autowired IndexInitializer indexInitializer;

    private Usuario usuario;

    @BeforeEach
    void datos() {
        mongo.dropCollection(PasswordResetToken.class);
        mongo.dropCollection(Usuario.class);
        usuario = mongo.insert(Usuario.builder().email("recupera@test.co").nombre("R").passwordHash("x")
                .roles(List.of("ADMIN")).build());
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void elIndiceObsoletoTokenHashSeEliminaYSePuedenPedirVariosEnlaces() {
        // Simula el índice heredado que había en Atlas.
        mongo.createCollection(PasswordResetToken.class);
        mongo.indexOps(PasswordResetToken.class)
                .ensureIndex(new Index().on("tokenHash", Sort.Direction.ASC).unique().named("tokenHash_1"));

        indexInitializer.initIndexes();

        authService.forgotPassword("recupera@test.co");
        authService.forgotPassword("recupera@test.co");

        assertThat(mongo.indexOps(PasswordResetToken.class).getIndexInfo())
                .noneMatch(i -> "tokenHash_1".equals(i.getName()));
        assertThat(mongo.count(new org.springframework.data.mongodb.core.query.Query(), PasswordResetToken.class))
                .isEqualTo(2);
    }

    @Test
    void recuperarContrasenaNuncaLanzaErrorAunqueFalleLaBaseDeDatos() {
        mongo.createCollection(PasswordResetToken.class);
        mongo.indexOps(PasswordResetToken.class)
                .ensureIndex(new Index().on("tokenHash", Sort.Direction.ASC).unique().named("tokenHash_1"));

        assertThatCode(() -> {
            authService.forgotPassword("recupera@test.co");
            authService.forgotPassword("recupera@test.co");
            authService.forgotPassword("no-existe@test.co");
        }).doesNotThrowAnyException();
    }

    @Test
    void noSeGuardaUnClienteIdQueNoEsUnClienteExistente() {
        CustomUserDetails admin = new CustomUserDetails(usuario, List.of("*"));
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin, null, admin.getAuthorities()));

        assertThatThrownBy(() -> usuarioService.update(usuario.getId(),
                new UpdateUsuarioRequest("recupera@test.co", "R", null, null, "901234567-8")))
                .isInstanceOf(BusinessException.class);
    }
}
