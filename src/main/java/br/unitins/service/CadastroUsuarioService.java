package br.unitins.service;

import org.hibernate.exception.ConstraintViolationException;

import br.unitins.problem.DetalheHttpPublico.RequisicaoInvalida;
import br.unitins.dto.CadastroCompletoDTO;
import br.unitins.dto.CadastroSimplesDTO;
import br.unitins.dto.CadastroUsuarioResponseDTO;
import br.unitins.dto.CompletarCadastroDTO;
import br.unitins.model.Aluno;
import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.AlunoRepository;
import br.unitins.repository.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response.Status;

@ApplicationScoped
public class CadastroUsuarioService {
    @Inject
    UsuarioRepository usuarios;

    @Inject
    AlunoRepository alunos;

    @Inject
    SenhaService senhas;

    @Inject
    UsuarioAutenticadoService usuarioAutenticado;

    @Transactional
    public CadastroUsuarioResponseDTO cadastrarSimples(CadastroSimplesDTO dto) {
        Usuario usuario = novaConta(dto.nome(), dto.email(), dto.senha());
        persistirUsuario(usuario);
        return CadastroUsuarioResponseDTO.fromEntity(usuario);
    }

    @Transactional
    public CadastroUsuarioResponseDTO cadastrarCompleto(CadastroCompletoDTO dto) {
        Usuario usuario = novaConta(dto.nome(), dto.email(), dto.senha());
        vincularNovoAluno(usuario, dto.cpf(), dto.telefone());
        persistirUsuario(usuario);
        return CadastroUsuarioResponseDTO.fromEntity(usuario);
    }

    @Transactional
    public CadastroUsuarioResponseDTO completarCadastro(CompletarCadastroDTO dto) {
        Usuario usuario = usuarioAutenticado.exigirClienteAtual(LockModeType.PESSIMISTIC_WRITE);
        if (usuario.getAluno() != null) {
            throw new RegraNegocioException("O cadastro já está completo.", Status.CONFLICT);
        }
        if (usuario.getEmail().length() > 100) {
            throw new RequisicaoInvalida("Para completar o cadastro, o e-mail da conta deve ter até 100 caracteres.");
        }
        vincularNovoAluno(usuario, dto.cpf(), dto.telefone());
        return CadastroUsuarioResponseDTO.fromEntity(usuario);
    }

    private Usuario novaConta(String nome, String email, String senha) {
        if (!senhas.entradaValida(senha)) {
            throw new RequisicaoInvalida("A senha deve respeitar o limite de 72 bytes UTF-8.");
        }
        if (usuarios.buscarPorEmail(email).isPresent()) {
            throw emailDuplicado();
        }
        return new Usuario(nome.strip(), email, senhas.gerarHash(senha), PerfilUsuario.CLIENTE, true, null);
    }

    private void vincularNovoAluno(Usuario usuario, String cpf, String telefone) {
        String cpfNormalizado = cpf.replace(".", "").replace("-", "");
        if (alunos.findByCpf(cpfNormalizado).isPresent()) {
            throw cpfDuplicado();
        }
        Aluno aluno = new Aluno();
        aluno.setNome(usuario.getNome());
        aluno.setEmail(usuario.getEmail());
        aluno.setCpf(cpfNormalizado);
        aluno.setTelefone(telefone.strip());
        try {
            alunos.persistAndFlush(aluno);
        } catch (ConstraintViolationException e) {
            if ("23505".equals(e.getSQLState())) {
                throw cpfDuplicado();
            }
            throw e;
        }
        usuario.vincularAluno(aluno);
    }

    private void persistirUsuario(Usuario usuario) {
        try {
            usuarios.persistAndFlush(usuario);
        } catch (ConstraintViolationException e) {
            if ("23505".equals(e.getSQLState())) {
                throw emailDuplicado();
            }
            throw e;
        }
    }

    private RegraNegocioException emailDuplicado() {
        return new RegraNegocioException("E-mail já cadastrado para outro usuário.", Status.CONFLICT);
    }

    private RegraNegocioException cpfDuplicado() {
        return new RegraNegocioException("CPF já cadastrado para outro aluno.", Status.CONFLICT);
    }
}
