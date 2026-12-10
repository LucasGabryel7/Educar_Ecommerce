package br.unitins.resource;

import java.util.List;

import org.jboss.logging.Logger;

import br.unitins.dto.InstrutorDTO;
import br.unitins.dto.InstrutorResponseDTO;
import br.unitins.service.InstrutorService;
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
@Path("/instrutores")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class InstrutorResource {
    private static final Logger LOG = Logger.getLogger(InstrutorResource.class);

    @Inject
    InstrutorService service;

    @GET
    public List<InstrutorResponseDTO> listarTodos() {
        LOG.debug("Listagem de instrutores.");
        return service.listarTodos();
    }

    @GET
    @Path("/{id}")
    public InstrutorResponseDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de instrutores por ID.");
        return service.buscarPorId(id);
    }

    @GET
    @Path("/busca")
    public List<InstrutorResponseDTO> buscarPorNome(@QueryParam("nome") String nome) {
        LOG.debug("Consulta de instrutores por nome.");
        return service.buscarPorNome(nome);
    }

    @GET
    @Path("/cpf/{cpf}")
    public InstrutorResponseDTO buscarPorCpf(@PathParam("cpf") String cpf) {
        LOG.debug("Consulta de instrutores por CPF.");
        return service.buscarPorCpf(cpf);
    }

    @GET
    @Path("/categoria/{idCategoria}")
    public List<InstrutorResponseDTO> buscarPorCategoria(@PathParam("idCategoria") Long idCategoria) {
        LOG.debug("Consulta de instrutores por categoria.");
        return service.buscarPorCategoria(idCategoria);
    }

    @GET
    @Path("/ativos")
    public List<InstrutorResponseDTO> buscarPorAtivo(@QueryParam("ativo") Boolean ativo) {
        LOG.debug("Consulta de instrutores por situação.");
        return service.buscarPorAtivo(ativo != null ? ativo : true);
    }

    @POST
    public Response cadastrar(@Valid InstrutorDTO dto) {
        InstrutorResponseDTO resposta = service.cadastrar(dto);
        LOG.info("Instrutor cadastrado.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PUT
    @Path("/{id}")
    public InstrutorResponseDTO atualizar(
            @PathParam("id") Long id,
            @Valid InstrutorDTO dto) {
        InstrutorResponseDTO resposta = service.atualizar(id, dto);
        LOG.info("Instrutor atualizado.");
        return resposta;
    }

    @DELETE
    @Path("/{id}")
    public Response excluir(@PathParam("id") Long id) {
        service.excluir(id);
        LOG.info("Instrutor excluído.");
        return Response.noContent().build();
    }
}
