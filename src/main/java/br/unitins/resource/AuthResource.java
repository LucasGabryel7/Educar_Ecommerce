package br.unitins.resource;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.enums.SchemaType;
import org.eclipse.microprofile.openapi.annotations.headers.Header;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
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

@Tag(name = "Autenticação",
        description = "Login público e consulta da identidade autenticada por ADMIN ou CLIENTE.")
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
    @Operation(summary = "Autenticar administrador ou cliente")
    @APIResponse(responseCode = "200", description = "JWT emitido. O cabeçalho Cache-Control impede o armazenamento em cache.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = TokenResponseDTO.class)))
    @APIResponse(responseCode = "400", description = "Dados de login inválidos.")
    @APIResponse(responseCode = "401", description = "Credenciais inválidas. A resposta inclui o desafio Bearer.")
    @APIResponse(responseCode = "429", description = "Limite temporário de tentativas de login.",
            headers = @Header(name = "Retry-After", description = "Tempo de espera em segundos.",
                    schema = @Schema(type = SchemaType.INTEGER, minimum = "1")))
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
    @Operation(summary = "Consultar a identidade autenticada")
    public UsuarioResponseDTO me() {
        LOG.debug("Consulta da identidade autenticada.");
        return usuarioAtual.identificar();
    }
}
