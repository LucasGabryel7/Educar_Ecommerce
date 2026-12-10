package br.unitins.service;

import org.hibernate.exception.ConstraintViolationException;

import br.unitins.problem.DetalheHttpPublico.RequisicaoInvalida;
import br.unitins.dto.EditarUsuarioDTO;
import br.unitins.dto.UsuarioMeResponseDTO;
import br.unitins.model.Aluno;
import br.unitins.model.Usuario;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.RecuperacaoSenhaRepository;
import br.unitins.repository.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response.Status;

@ApplicationScoped
public class EdicaoUsuarioService {
    @Inject
    UsuarioAutenticadoService usuarioAutenticado;

    @Inject
    UsuarioRepository usuarios;

    @Inject
    SenhaService senhas;

    @Inject
    RecuperacaoSenhaRepository recuperacoes;

    @Transactional
    public UsuarioMeResponseDTO consultar() {
        return UsuarioMeResponseDTO.fromEntity(usuarioAutenticado.exigirClienteAtual(LockModeType.NONE));
    }

    @Transactional
    public UsuarioMeResponseDTO editar(EditarUsuarioDTO dto) {
        Usuario usuario = usuarioAutenticado.exigirClienteAtual(LockModeType.PESSIMISTIC_WRITE);
        Aluno aluno = usuario.getAluno();
        boolean alterarEmail = dto.email() != null && !dto.email().equals(usuario.getEmail());

        if (dto.telefone() != null && aluno == null) {
            throw new RegraNegocioException("Complete o cadastro antes de editar o telefone.", Status.CONFLICT);
        }
        if (alterarEmail) {
            confirmarAlteracaoDeEmail(usuario, dto);
            usuario.alterarEmail(dto.email());
        }
        if (dto.nome() != null) {
            usuario.alterarNome(dto.nome());
        }
        if (aluno != null) {
            if (usuario.getEmail().length() > 100) {
                throw new RegraNegocioException("Atualize o e-mail para um endereço de até 100 caracteres.", Status.CONFLICT);
            }
            aluno.setNome(usuario.getNome());
            aluno.setEmail(usuario.getEmail());
            if (dto.telefone() != null) {
                aluno.setTelefone(dto.telefone());
            }
        }

        try {
            if (alterarEmail) {
                recuperacoes.invalidarPendentes(usuario.getId());
            }
            usuarios.flush();
        } catch (ConstraintViolationException e) {
            if (alterarEmail && "23505".equals(e.getSQLState())) {
                throw emailDuplicado();
            }
            throw e;
        }
        return UsuarioMeResponseDTO.fromEntity(usuario);
    }

    private void confirmarAlteracaoDeEmail(Usuario usuario, EditarUsuarioDTO dto) {
        if (!senhas.verificar(dto.senhaAtual(), usuario.getSenhaHash())) {
            throw new RequisicaoInvalida("Confirme a senha atual para alterar o e-mail.");
        }
        if (usuarios.buscarPorEmail(dto.email()).isPresent()) {
            throw emailDuplicado();
        }
    }

    private RegraNegocioException emailDuplicado() {
        return new RegraNegocioException("E-mail já cadastrado para outro usuário.", Status.CONFLICT);
    }
}
