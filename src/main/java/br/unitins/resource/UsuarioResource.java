package br.unitins.resource;

import java.util.Map;

import org.jboss.logging.Logger;

import br.unitins.dto.AlterarSenhaDTO;
import br.unitins.dto.CadastroCompletoDTO;
import br.unitins.dto.CadastroSimplesDTO;
import br.unitins.dto.CadastroUsuarioResponseDTO;
import br.unitins.dto.CompletarCadastroDTO;
import br.unitins.dto.EditarUsuarioDTO;
import br.unitins.dto.RedefinirSenhaDTO;
import br.unitins.dto.SolicitarRecuperacaoSenhaDTO;
import br.unitins.dto.UsuarioMeResponseDTO;
import br.unitins.service.AlteracaoSenhaService;
import br.unitins.service.CadastroUsuarioService;
import br.unitins.service.EdicaoUsuarioService;
import br.unitins.service.RecuperacaoSenhaService;
import br.unitins.service.SolicitacaoRecuperacaoSenhaService;
import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

@Path("/usuarios")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
public class UsuarioResource {

    private static final Logger LOG = Logger.getLogger(UsuarioResource.class);

    @Inject
    CadastroUsuarioService cadastro;

    @Inject
    EdicaoUsuarioService edicao;

    @Inject
    AlteracaoSenhaService alteracaoSenha;

    @Inject
    SolicitacaoRecuperacaoSenhaService solicitacaoRecuperacao;

    @Inject
    RecuperacaoSenhaService recuperacaoSenha;

    @POST
    @Path("/recuperar-senha")
    @PermitAll
    public Response solicitarRecuperacao(@NotNull @Valid SolicitarRecuperacaoSenhaDTO dto) {
        LOG.debug("Solicitação de recuperação de senha recebida.");
        solicitacaoRecuperacao.solicitar(dto.email());
        return Response.accepted(Map.of("mensagem",
                "Se houver uma conta elegível associada ao e-mail informado, serão enviadas instruções para recuperação de senha."))
                .build();
    }

    @POST
    @Path("/redefinir-senha")
    @PermitAll
    public Response redefinirSenha(@NotNull @Valid RedefinirSenhaDTO dto) {
        recuperacaoSenha.redefinir(dto);
        LOG.info("Redefinição de senha concluída.");
        return Response.noContent().build();
    }

    @GET
    @Path("/me")
    @RolesAllowed("CLIENTE")
    public UsuarioMeResponseDTO consultar() {
        LOG.debug("Consulta dos dados da conta do cliente.");
        return edicao.consultar();
    }

    @PATCH
    @Path("/me")
    @RolesAllowed("CLIENTE")
    public UsuarioMeResponseDTO editar(@NotNull @Valid EditarUsuarioDTO dto) {
        UsuarioMeResponseDTO resposta = edicao.editar(dto);
        LOG.info("Edição dos dados da conta concluída.");
        return resposta;
    }

    @PATCH
    @Path("/me/senha")
    @RolesAllowed("CLIENTE")
    public Response alterarSenha(@NotNull @Valid AlterarSenhaDTO dto) {
        alteracaoSenha.alterar(dto);
        LOG.info("Alteração autenticada de senha concluída.");
        return Response.noContent().build();
    }

    @POST
    @Path("/cadastro-simples")
    @PermitAll
    public Response cadastrarSimples(@NotNull @Valid CadastroSimplesDTO dto) {
        CadastroUsuarioResponseDTO resposta = cadastro.cadastrarSimples(dto);
        LOG.info("Cadastro simples de cliente concluído.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @POST
    @Path("/cadastro-completo")
    @PermitAll
    public Response cadastrarCompleto(@NotNull @Valid CadastroCompletoDTO dto) {
        CadastroUsuarioResponseDTO resposta = cadastro.cadastrarCompleto(dto);
        LOG.info("Cadastro completo de cliente concluído.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PATCH
    @Path("/me/completar-cadastro")
    @RolesAllowed("CLIENTE")
    public CadastroUsuarioResponseDTO completarCadastro(@NotNull @Valid CompletarCadastroDTO dto) {
        CadastroUsuarioResponseDTO resposta = cadastro.completarCadastro(dto);
        LOG.info("Complementação do cadastro de cliente concluída.");
        return resposta;
    }
}
