package br.unitins.resource;

import java.math.BigDecimal;
import java.util.List;

import org.jboss.logging.Logger;

import br.unitins.dto.PacoteAulasDTO;
import br.unitins.dto.PacoteAulasResponseDTO;
import br.unitins.service.PacoteAulasService;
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

@RolesAllowed("ADMIN")
@Path("/pacotes-aulas")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class PacoteAulasResource {
    private static final Logger LOG = Logger.getLogger(PacoteAulasResource.class);

    @Inject
    PacoteAulasService service;

    @GET
    public List<PacoteAulasResponseDTO> listarTodos() {
        LOG.debug("Listagem de pacotes de aulas.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    public PacoteAulasResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de pacotes de aulas por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/busca")
    public List<PacoteAulasResponseDTO> buscarPorNome(@QueryParam("nome") String nome) {
        LOG.debug("Consulta de pacotes de aulas por nome.");
        return service.buscarPorNome(nome);
    }

    @GET
    @Path("/faixa-preco")
    public List<PacoteAulasResponseDTO> buscarPorFaixaPreco(
            @QueryParam("min") BigDecimal min,
            @QueryParam("max") BigDecimal max) {
        LOG.debug("Consulta de pacotes de aulas por faixa de preço.");
        return service.buscarPorFaixaPreco(min, max);
    }

    @POST
    public Response cadastrar(@Valid PacoteAulasDTO dto) {
        PacoteAulasResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Pacote de aulas cadastrado.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public PacoteAulasResponseDTO atualizar(@PathParam("id") Long id, @Valid PacoteAulasDTO dto) {
        PacoteAulasResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Pacote de aulas atualizado.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Pacote de aulas excluído.");
        return Response.noContent().build();
    }
}
