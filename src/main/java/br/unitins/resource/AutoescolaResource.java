package br.unitins.resource;

import java.util.List;

import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import br.unitins.dto.AutoescolaDTO;
import br.unitins.dto.AutoescolaResponseDTO;
import br.unitins.service.AutoescolaService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Tag(name = "Autoescolas",
        description = "Cadastro e consultas de autoescolas pelo perfil ADMIN.")
@RolesAllowed("ADMIN")
@Path("/autoescolas")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class AutoescolaResource {
    private static final Logger LOG = Logger.getLogger(AutoescolaResource.class);

    @Inject
    AutoescolaService service;

    @GET
    public List<AutoescolaResponseDTO> listarTodos() {
        LOG.debug("Listagem de autoescolas.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    @APIResponse(responseCode = "404", description = "Autoescola não encontrada.")
    @APIResponse(responseCode = "200", description = "Cadastro encontrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = AutoescolaResponseDTO.class)))
    public AutoescolaResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de autoescolas por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/busca")
    public List<AutoescolaResponseDTO> buscarPorNome(@QueryParam("nome") String nome) {
        LOG.debug("Consulta de autoescolas por nome.");
        return service.buscarPorNome(nome);
    }

    @GET
    @Path("/cnpj/{cnpj}")
    public AutoescolaResponseDTO buscarPorCnpj(@PathParam("cnpj") String cnpj) {
        LOG.debug("Consulta de autoescolas por CNPJ.");
        return service.buscarPorCnpj(cnpj);
    }

    @POST
    @APIResponse(responseCode = "201", description = "Autoescola cadastrada.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = AutoescolaResponseDTO.class)))
    public Response cadastrar(@Valid AutoescolaDTO dto) {
        AutoescolaResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Autoescola cadastrada.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public AutoescolaResponseDTO atualizar(
            @PathParam("id") Long id,
            @Valid AutoescolaDTO dto) {
        AutoescolaResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Autoescola atualizada.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    @APIResponse(responseCode = "204", description = "Autoescola excluída.")
    @APIResponse(responseCode = "404", description = "Autoescola não encontrada.")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Autoescola excluída.");
        return Response.noContent().build();
    }
}
