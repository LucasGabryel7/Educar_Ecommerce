package br.unitins.resource;

import org.jboss.logging.Logger;

import br.unitins.dto.LoginDTO;
import br.unitins.dto.TokenResponseDTO;
import br.unitins.dto.UsuarioResponseDTO;
import br.unitins.service.AuthService;
import br.unitins.service.LimitadorLogin;
import br.unitins.service.UsuarioAutenticadoService;
import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/auth")
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    private static final Logger LOG = Logger.getLogger(AuthResource.class);

    @Inject
    AuthService auth;

    @Inject
    LimitadorLogin limitador;

    @Inject
    UsuarioAutenticadoService usuarioAtual;

    @POST
    @Path("/login")
    @PermitAll
    @Consumes(MediaType.APPLICATION_JSON)
    public Response login(@NotNull @Valid LoginDTO credenciais, @Context HttpServerRequest requisicao) {
        TokenResponseDTO resposta;
        try {
            resposta = limitador.executar(requisicao.remoteAddress().hostAddress(), () -> auth.login(credenciais));
        } catch (NotAuthorizedException e) {
            LOG.warn("Tentativa de login recusada.");
            throw e;
        }
        LOG.info("Login concluído.");
        return Response.ok(resposta).header("Cache-Control", "no-store").build();
    }

    @GET
    @Path("/me")
    @RolesAllowed({"ADMIN", "CLIENTE"})
    public UsuarioResponseDTO me() {
        LOG.debug("Consulta da identidade autenticada.");
        return usuarioAtual.identificar();
    }
}
