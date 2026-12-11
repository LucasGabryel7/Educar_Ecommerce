package br.unitins.resource;

import java.math.BigDecimal;
import java.util.List;

import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import br.unitins.dto.AulaTeoricaDTO;
import br.unitins.dto.AulaTeoricaResponseDTO;
import br.unitins.service.AulaTeoricaService;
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

@Tag(name = "Aulas teóricas",
        description = "Gestão administrativa das ofertas teóricas. Requer ADMIN.")
@RolesAllowed("ADMIN")
@Path("/aulas-teoricas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AulaTeoricaResource {
    private static final Logger LOG = Logger.getLogger(AulaTeoricaResource.class);

    @Inject
    AulaTeoricaService service;

    @GET
    public List<AulaTeoricaResponseDTO> listarTodos() {
        LOG.debug("Listagem de aulas teóricas.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    @APIResponse(responseCode = "404", description = "Aula teórica não encontrada.")
    @APIResponse(responseCode = "200", description = "Cadastro encontrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = AulaTeoricaResponseDTO.class)))
    public AulaTeoricaResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de aulas teóricas por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/busca")
    public List<AulaTeoricaResponseDTO> buscarPorNome(@QueryParam("nome") String nome) {
        LOG.debug("Consulta de aulas teóricas por nome.");
        return service.buscarPorNome(nome);
    }

    @GET
    @Path("/faixa-preco")
    public List<AulaTeoricaResponseDTO> buscarPorFaixaPreco(
            @QueryParam("min") BigDecimal min,
            @QueryParam("max") BigDecimal max) {
        LOG.debug("Consulta de aulas teóricas por faixa de preço.");
        return service.buscarPorFaixaPreco(min, max);
    }

    @POST
    @APIResponse(responseCode = "201", description = "Aula teórica cadastrada.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = AulaTeoricaResponseDTO.class)))
    public Response cadastrar(@Valid AulaTeoricaDTO dto) {
        AulaTeoricaResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Aula teórica cadastrada.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public AulaTeoricaResponseDTO atualizar(@PathParam("id") Long id, @Valid AulaTeoricaDTO dto) {
        AulaTeoricaResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Aula teórica atualizada.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    @APIResponse(responseCode = "204", description = "Aula teórica excluída.")
    @APIResponse(responseCode = "404", description = "Aula teórica não encontrada.")
    @APIResponse(responseCode = "409", description = "Uma referência à oferta impede sua exclusão.")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Aula teórica excluída.");
        return Response.noContent().build();
    }
}
