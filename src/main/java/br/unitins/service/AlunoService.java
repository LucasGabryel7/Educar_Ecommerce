package br.unitins.service;

import java.util.List;

import br.unitins.problem.DetalheHttpPublico.RecursoNaoEncontrado;
import br.unitins.dto.AlunoDTO;
import br.unitins.dto.AlunoResponseDTO;
import br.unitins.model.Aluno;
import br.unitins.model.Usuario;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.AgendamentoAulaRepository;
import br.unitins.repository.AlunoRepository;
import br.unitins.repository.PedidoRepository;
import br.unitins.repository.UsuarioRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response.Status;

@ApplicationScoped
public class AlunoService {

    @Inject
    UsuarioRepository usuarioRepository;

    @Inject
    AlunoRepository repository;

    @Inject
    AgendamentoAulaRepository agendamentoRepository;

    @Inject
    PedidoRepository pedidoRepository;

    public List<AlunoResponseDTO> listarTodos() {
        return repository.listAll()
                .stream()
                .map(AlunoResponseDTO::fromEntity)
                .toList();
    }

    public AlunoResponseDTO buscarPorId(Long id) {
        Aluno aluno = repository.findByIdOptional(id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Aluno não encontrado."));
        return AlunoResponseDTO.fromEntity(aluno);
    }

    public List<AlunoResponseDTO> buscarPorNome(String nome) {
        return repository.findByNome(nome)
                .stream()
                .map(AlunoResponseDTO::fromEntity)
                .toList();
    }

    public AlunoResponseDTO buscarPorCpf(String cpf) {
        String cpfNormalizado = normalizarDocumento(cpf);
        Aluno aluno = repository.findByCpf(cpfNormalizado)
                .orElseThrow(() -> new RecursoNaoEncontrado("Aluno com CPF informado não encontrado."));
        return AlunoResponseDTO.fromEntity(aluno);
    }

    public AlunoResponseDTO buscarPorEmail(String email) {
        Aluno aluno = repository.findByEmail(email.trim())
                .orElseThrow(() -> new RecursoNaoEncontrado("Aluno com e-mail informado não encontrado."));
        return AlunoResponseDTO.fromEntity(aluno);
    }

    public List<AlunoResponseDTO> buscarPorAtivo(Boolean ativo) {
        return repository.findByAtivo(ativo)
                .stream()
                .map(AlunoResponseDTO::fromEntity)
                .toList();
    }

    @Transactional
    public AlunoResponseDTO cadastrar(AlunoDTO dto) {
        String cpfNormalizado = normalizarDocumento(dto.cpf());
        if (repository.findByCpf(cpfNormalizado).isPresent()) {
            throw new RegraNegocioException("CPF já cadastrado para outro aluno.");
        }

        Aluno aluno = new Aluno();
        aluno.setNome(dto.nome().trim());
        aluno.setCpf(cpfNormalizado);
        aluno.setTelefone(dto.telefone().trim());
        aluno.setEmail(dto.email().trim().toLowerCase());
        aluno.setAtivo(dto.ativo() != null ? dto.ativo() : true);

        repository.persist(aluno);
        return AlunoResponseDTO.fromEntity(aluno);
    }

    @Transactional
    public AlunoResponseDTO atualizar(Long id, AlunoDTO dto) {
        // O cadastro só vincula alunos novos. Confirme que o aluno já existe antes de consultar o vínculo.
        if (repository.count("id", id) == 0) {
            throw new RecursoNaoEncontrado("Aluno não encontrado.");
        }
        Usuario usuario = usuarioRepository.buscarPorAlunoParaAtualizar(id).orElse(null);
        Aluno aluno = repository.findByIdOptional(id, LockModeType.PESSIMISTIC_WRITE)
                .orElseThrow(() -> new RecursoNaoEncontrado("Aluno não encontrado."));

        String email = usuario == null ? dto.email().trim().toLowerCase() : Usuario.normalizarEmail(dto.email());
        if (usuario != null && !usuario.getEmail().equals(email)) {
            throw new RegraNegocioException("O e-mail de login só pode ser alterado pelo titular da conta.", Status.CONFLICT);
        }

        String cpfNormalizado = normalizarDocumento(dto.cpf());
        repository.findByCpf(cpfNormalizado).ifPresent(existente -> {
            if (!existente.getId().equals(id)) {
                throw new RegraNegocioException("CPF já cadastrado para outro aluno.");
            }
        });

        aluno.setNome(dto.nome().trim());
        aluno.setCpf(cpfNormalizado);
        aluno.setTelefone(dto.telefone().trim());
        aluno.setEmail(email);
        if (dto.ativo() != null) {
            aluno.setAtivo(dto.ativo());
        }
        if (usuario != null) {
            usuario.alterarNome(aluno.getNome());
        }

        return AlunoResponseDTO.fromEntity(aluno);
    }

    @Transactional
    public void excluir(Long id) {
        // Pedidos e agendamentos bloqueiam o aluno para leitura ao criar o vínculo.
        Aluno aluno = repository.findByIdOptional(id, LockModeType.PESSIMISTIC_WRITE)
                .orElseThrow(() -> new RecursoNaoEncontrado("Aluno não encontrado."));

        long totalAgendamentos = agendamentoRepository.countByAluno(id);
        if (totalAgendamentos > 0) {
            throw new RegraNegocioException("Não é possível excluir o aluno pois existem "
                    + totalAgendamentos + " agendamentos vinculados ao seu histórico. "
                    + "Para manter a rastreabilidade, desative o cadastro (ativo = false).");
        }

        if (usuarioRepository.existeVinculoComAluno(id)) {
            throw new RegraNegocioException("Não é possível excluir um aluno vinculado a uma conta de usuário.");
        }
        if (pedidoRepository.existeParaAluno(id)) {
            throw new RegraNegocioException("Não é possível excluir um aluno com pedidos vinculados.", Status.CONFLICT);
        }

        repository.delete(aluno);
        repository.flush();
    }

    private String normalizarDocumento(String doc) {
        return doc != null ? doc.replaceAll("\\D", "") : null;
    }
}
