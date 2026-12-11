package br.unitins.resource;

import java.util.List;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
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

@Tag(name = "Catálogo de ofertas",
        description = "Vitrine pública de aulas teóricas, aulas práticas e pacotes.")
@PermitAll
@Path("/catalogo")
@Produces(MediaType.APPLICATION_JSON)
public class CatalogoResource {
    private static final Logger LOG = Logger.getLogger(CatalogoResource.class);

    @Inject
    CatalogoService service;

    @GET
    @Operation(summary = "Listar ofertas do catálogo",
            description = "Aceita filtros opcionais por nome, tipo (AULA_TEORICA, AULA_PRATICA ou PACOTE_AULAS) e faixa de preço.")
    @APIResponse(responseCode = "400", description = "Tipo ou faixa de preço inválidos.")
    @APIResponse(responseCode = "200", description = "Ofertas que correspondem aos filtros.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = OfertaAulaResumoDTO[].class)))
    public List<OfertaAulaResumoDTO> listar(@QueryParam("nome") String nome,
            @QueryParam("tipo") String tipo, @QueryParam("precoMin") String precoMin,
            @QueryParam("precoMax") String precoMax) {
        LOG.debug("Listagem de ofertas do catálogo.");
        return service.listar(nome, tipo, precoMin, precoMax);
    }

    @GET
    @Path("/{id}")
    @Operation(summary = "Consultar os detalhes de uma oferta")
    @APIResponse(responseCode = "404", description = "Oferta de aula não encontrada.")
    @APIResponse(responseCode = "200", description = "Detalhes da oferta.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = OfertaAulaDetalheDTO.class)))
    public OfertaAulaDetalheDTO buscarPorId(@PathParam("id") Long id) {
        LOG.debug("Consulta de oferta do catálogo por ID.");
        return service.buscarPorId(id);
    }
}
