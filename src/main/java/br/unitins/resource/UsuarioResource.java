package br.unitins.resource;

import java.util.Map;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;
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

@Tag(name = "Usuários",
        description = "Cadastro e recuperação públicos. O perfil CLIENTE pode consultar e manter a própria conta.")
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
    @Operation(summary = "Solicitar recuperação de senha")
    @APIResponse(responseCode = "202", description = "Confirmação genérica de recebimento no campo mensagem.")
    @APIResponse(responseCode = "400", description = "Dados da solicitação inválidos.")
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
    @Operation(summary = "Redefinir a senha com o código de recuperação")
    @APIResponse(responseCode = "204", description = "Senha redefinida e JWTs anteriores invalidados.")
    @APIResponse(responseCode = "400", description = "Código inválido ou expirado, ou dados da nova senha inválidos.")
    public Response redefinirSenha(@NotNull @Valid RedefinirSenhaDTO dto) {
        recuperacaoSenha.redefinir(dto);
        LOG.info("Redefinição de senha concluída.");
        return Response.noContent().build();
    }

    @GET
    @Path("/me")
    @RolesAllowed("CLIENTE")
    @Operation(summary = "Consultar os dados da própria conta")
    public UsuarioMeResponseDTO consultar() {
        LOG.debug("Consulta dos dados da conta do cliente.");
        return edicao.consultar();
    }

    @PATCH
    @Path("/me")
    @RolesAllowed("CLIENTE")
    @Operation(summary = "Editar os dados da própria conta",
            description = "A alteração de e-mail exige a senha atual. A edição do telefone exige vínculo com um aluno.")
    @APIResponse(responseCode = "400", description = "Dados de edição inválidos.")
    @APIResponse(responseCode = "409", description = "O cadastro atual ou a disponibilidade do e-mail impede a alteração.")
    @APIResponse(responseCode = "200", description = "Dados atualizados.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = UsuarioMeResponseDTO.class)))
    public UsuarioMeResponseDTO editar(@NotNull @Valid EditarUsuarioDTO dto) {
        UsuarioMeResponseDTO resposta = edicao.editar(dto);
        LOG.info("Edição dos dados da conta concluída.");
        return resposta;
    }

    @PATCH
    @Path("/me/senha")
    @RolesAllowed("CLIENTE")
    @Operation(summary = "Alterar a senha da própria conta")
    @APIResponse(responseCode = "204", description = "Senha alterada e JWTs anteriores invalidados.")
    @APIResponse(responseCode = "400", description = "Senha atual incorreta ou dados da nova senha inválidos.")
    public Response alterarSenha(@NotNull @Valid AlterarSenhaDTO dto) {
        alteracaoSenha.alterar(dto);
        LOG.info("Alteração autenticada de senha concluída.");
        return Response.noContent().build();
    }

    @POST
    @Path("/cadastro-simples")
    @PermitAll
    @Operation(summary = "Criar conta de cliente com cadastro simples")
    @APIResponse(responseCode = "201", description = "Conta criada sem vínculo com aluno.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = CadastroUsuarioResponseDTO.class)))
    @APIResponse(responseCode = "400", description = "Dados do cadastro inválidos.")
    @APIResponse(responseCode = "409", description = "E-mail já cadastrado.")
    public Response cadastrarSimples(@NotNull @Valid CadastroSimplesDTO dto) {
        CadastroUsuarioResponseDTO resposta = cadastro.cadastrarSimples(dto);
        LOG.info("Cadastro simples de cliente concluído.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @POST
    @Path("/cadastro-completo")
    @PermitAll
    @Operation(summary = "Criar conta de cliente com cadastro completo")
    @APIResponse(responseCode = "201", description = "Conta criada com vínculo com aluno.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = CadastroUsuarioResponseDTO.class)))
    @APIResponse(responseCode = "400", description = "Dados do cadastro inválidos.")
    @APIResponse(responseCode = "409", description = "E-mail ou CPF já cadastrado.")
    public Response cadastrarCompleto(@NotNull @Valid CadastroCompletoDTO dto) {
        CadastroUsuarioResponseDTO resposta = cadastro.cadastrarCompleto(dto);
        LOG.info("Cadastro completo de cliente concluído.");
        return Response.status(Response.Status.CREATED).entity(resposta).build();
    }

    @PATCH
    @Path("/me/completar-cadastro")
    @RolesAllowed("CLIENTE")
    @Operation(summary = "Completar o cadastro da própria conta")
    @APIResponse(responseCode = "400", description = "Dados do complemento inválidos.")
    @APIResponse(responseCode = "409", description = "Cadastro já completo ou CPF já cadastrado.")
    @APIResponse(responseCode = "200", description = "Cadastro completado.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON, schema = @Schema(implementation = CadastroUsuarioResponseDTO.class)))
    public CadastroUsuarioResponseDTO completarCadastro(@NotNull @Valid CompletarCadastroDTO dto) {
        CadastroUsuarioResponseDTO resposta = cadastro.completarCadastro(dto);
        LOG.info("Complementação do cadastro de cliente concluída.");
        return resposta;
    }
}
