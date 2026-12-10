package br.unitins.resource;

import java.util.List;

import org.jboss.logging.Logger;

import br.unitins.dto.OfertaAulaDetalheDTO;
import br.unitins.dto.OfertaAulaResumoDTO;
import br.unitins.service.CatalogoService;
import jakarta.annotation.security.PermitAll;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

@PermitAll
@Path("/catalogo")
@Produces(MediaType.APPLICATION_JSON)
public class CatalogoResource {
    private static final Logger LOG = Logger.getLogger(CatalogoResource.class);

    @Inject
    CatalogoService service;

    @GET
    public List<OfertaAulaResumoDTO> listar(@QueryParam("nome") String nome,
            @QueryParam("tipo") String tipo, @QueryParam("precoMin") String precoMin,
            @QueryParam("precoMax") String precoMax) {
        LOG.debug("Listagem de ofertas do catálogo.");
        return service.listar(nome, tipo, precoMin, precoMax);
    }

    @GET
    @Path("/{id}")
    public OfertaAulaDetalheDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de oferta do catálogo por ID.");
        return service.buscarPorId(id);
    }
}
