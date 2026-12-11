package br.unitins.resource;

import java.math.BigDecimal;
import java.util.List;

import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
import org.jboss.logging.Logger;

import br.unitins.dto.AulaPraticaDTO;
import br.unitins.dto.AulaPraticaResponseDTO;
import br.unitins.service.AulaPraticaService;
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

@Tag(name = "Aulas práticas",
        description = "Gestão administrativa das ofertas práticas por categoria de habilitação. Requer ADMIN.")
@RolesAllowed("ADMIN")
@Path("/aulas-praticas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AulaPraticaResource {
    private static final Logger LOG = Logger.getLogger(AulaPraticaResource.class);

    @Inject
    AulaPraticaService service;

    @GET
    public List<AulaPraticaResponseDTO> listarTodos() {
        LOG.debug("Listagem de aulas práticas.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    @APIResponse(responseCode = "404", description = "Aula prática não encontrada.")
    @APIResponse(responseCode = "200", description = "Cadastro encontrado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = AulaPraticaResponseDTO.class)))
    public AulaPraticaResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de aulas práticas por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/busca")
    public List<AulaPraticaResponseDTO> buscarPorNome(@QueryParam("nome") String nome) {
        LOG.debug("Consulta de aulas práticas por nome.");
        return service.buscarPorNome(nome);
    }

    @GET
    @Path("/categoria/{idCategoria}")
    public List<AulaPraticaResponseDTO> buscarPorCategoria(@PathParam("idCategoria") Long idCategoria) {
        LOG.debug("Consulta de aulas práticas por categoria.");
        return service.buscarPorCategoria(idCategoria);
    }

    @GET
    @Path("/faixa-preco")
    public List<AulaPraticaResponseDTO> buscarPorFaixaPreco(
            @QueryParam("min") BigDecimal min,
            @QueryParam("max") BigDecimal max) {
        LOG.debug("Consulta de aulas práticas por faixa de preço.");
        return service.buscarPorFaixaPreco(min, max);
    }

    @POST
    @APIResponse(responseCode = "201", description = "Aula prática cadastrada.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = AulaPraticaResponseDTO.class)))
    public Response cadastrar(@Valid AulaPraticaDTO dto) {
        AulaPraticaResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Aula prática cadastrada.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public AulaPraticaResponseDTO atualizar(@PathParam("id") Long id, @Valid AulaPraticaDTO dto) {
        AulaPraticaResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Aula prática atualizada.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    @APIResponse(responseCode = "204", description = "Aula prática excluída.")
    @APIResponse(responseCode = "404", description = "Aula prática não encontrada.")
    @APIResponse(responseCode = "409", description = "Uma referência à oferta impede sua exclusão.")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Aula prática excluída.");
        return Response.noContent().build();
    }
}
