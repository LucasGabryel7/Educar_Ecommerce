package br.unitins.resource;

import java.util.Map;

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
        return Response.noContent().build();
    }

    @GET
    @Path("/me")
    @RolesAllowed("CLIENTE")
    public UsuarioMeResponseDTO consultar() {
        return edicao.consultar();
    }

    @PATCH
    @Path("/me")
    @RolesAllowed("CLIENTE")
    public UsuarioMeResponseDTO editar(@NotNull @Valid EditarUsuarioDTO dto) {
        return edicao.editar(dto);
    }

    @PATCH
    @Path("/me/senha")
    @RolesAllowed("CLIENTE")
    public Response alterarSenha(@NotNull @Valid AlterarSenhaDTO dto) {
        alteracaoSenha.alterar(dto);
        return Response.noContent().build();
    }

    @POST
    @Path("/cadastro-simples")
    @PermitAll
    public Response cadastrarSimples(@NotNull @Valid CadastroSimplesDTO dto) {
        return Response.status(Response.Status.CREATED).entity(cadastro.cadastrarSimples(dto)).build();
    }

    @POST
    @Path("/cadastro-completo")
    @PermitAll
    public Response cadastrarCompleto(@NotNull @Valid CadastroCompletoDTO dto) {
        return Response.status(Response.Status.CREATED).entity(cadastro.cadastrarCompleto(dto)).build();
    }

    @PATCH
    @Path("/me/completar-cadastro")
    @RolesAllowed("CLIENTE")
    public CadastroUsuarioResponseDTO completarCadastro(@NotNull @Valid CompletarCadastroDTO dto) {
        return cadastro.completarCadastro(dto);
    }
}
