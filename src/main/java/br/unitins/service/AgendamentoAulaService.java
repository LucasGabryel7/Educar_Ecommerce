package br.unitins.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import br.unitins.problem.DetalheHttpPublico.RecursoNaoEncontrado;
import br.unitins.dto.AgendamentoAulaDTO;
import br.unitins.dto.AgendamentoAulaResponseDTO;
import br.unitins.model.AgendamentoAula;
import br.unitins.model.Aluno;
import br.unitins.model.AulaPratica;
import br.unitins.model.CategoriaHabilitacao;
import br.unitins.model.Instrutor;
import br.unitins.model.StatusAgendamento;
import br.unitins.model.Veiculo;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.AgendamentoAulaRepository;
import br.unitins.repository.AlunoRepository;
import br.unitins.repository.AulaPraticaRepository;
import br.unitins.repository.InstrutorRepository;
import br.unitins.repository.VeiculoRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class AgendamentoAulaService {

    @Inject
    AgendamentoAulaRepository repository;

    @Inject
    AlunoRepository alunoRepository;

    @Inject
    InstrutorRepository instrutorRepository;

    @Inject
    VeiculoRepository veiculoRepository;

    @Inject
    AulaPraticaRepository aulaPraticaRepository;

    public List<AgendamentoAulaResponseDTO> listarTodos() {
        return repository.listAll()
                .stream()
                .map(AgendamentoAulaResponseDTO::fromEntity)
                .toList();
    }

    public AgendamentoAulaResponseDTO buscarPorId(Long id) {
        AgendamentoAula agendamento = repository.findByIdOptional(id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Agendamento de aula não encontrado."));
        return AgendamentoAulaResponseDTO.fromEntity(agendamento);
    }

    public List<AgendamentoAulaResponseDTO> buscarPorAluno(Long idAluno) {
        return repository.findByAluno(idAluno)
                .stream()
                .map(AgendamentoAulaResponseDTO::fromEntity)
                .toList();
    }

    public List<AgendamentoAulaResponseDTO> buscarPorInstrutor(Long idInstrutor) {
        return repository.findByInstrutor(idInstrutor)
                .stream()
                .map(AgendamentoAulaResponseDTO::fromEntity)
                .toList();
    }

    public List<AgendamentoAulaResponseDTO> buscarPorVeiculo(Long idVeiculo) {
        return repository.findByVeiculo(idVeiculo)
                .stream()
                .map(AgendamentoAulaResponseDTO::fromEntity)
                .toList();
    }

    public List<AgendamentoAulaResponseDTO> buscarPorData(LocalDate data) {
        return repository.findByData(data)
                .stream()
                .map(AgendamentoAulaResponseDTO::fromEntity)
                .toList();
    }

    public List<AgendamentoAulaResponseDTO> buscarPorStatus(StatusAgendamento status) {
        return repository.findByStatus(status)
                .stream()
                .map(AgendamentoAulaResponseDTO::fromEntity)
                .toList();
    }

    @Transactional
    public AgendamentoAulaResponseDTO cadastrar(AgendamentoAulaDTO dto) {
        validarHorarios(dto);

        Aluno aluno = validarECarregarAluno(null, dto.idAluno());
        Instrutor instrutor = validarECarregarInstrutor(null, dto.idInstrutor());
        Veiculo veiculo = validarECarregarVeiculo(null, dto.idVeiculo());
        AulaPratica aulaPratica = validarECarregarAulaPratica(dto.idAulaPratica());

        validarCompatibilidadeCategorias(aulaPratica, instrutor, veiculo);
        validarConflitosHorario(dto, null);

        AgendamentoAula agendamento = new AgendamentoAula();
        agendamento.setDataAula(dto.dataAula());
        agendamento.setHorarioInicio(dto.horarioInicio());
        agendamento.setHorarioTermino(dto.horarioTermino());
        agendamento.setStatus(dto.status() != null ? dto.status() : StatusAgendamento.AGENDADO);
        agendamento.setAluno(aluno);
        agendamento.setInstrutor(instrutor);
        agendamento.setVeiculo(veiculo);
        agendamento.setAulaPratica(aulaPratica);

        repository.persist(agendamento);
        return AgendamentoAulaResponseDTO.fromEntity(agendamento);
    }

    @Transactional
    public AgendamentoAulaResponseDTO atualizar(Long id, AgendamentoAulaDTO dto) {
        AgendamentoAula agendamento = repository.buscarParaEscrita(id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Agendamento de aula não encontrado."));
        return atualizar(agendamento, dto);
    }

    private AgendamentoAulaResponseDTO atualizar(AgendamentoAula agendamento, AgendamentoAulaDTO dto) {
        validarHorarios(dto);

        Aluno aluno = validarECarregarAluno(agendamento.getAluno().getId(), dto.idAluno());
        Instrutor instrutor = validarECarregarInstrutor(agendamento.getInstrutor().getId(), dto.idInstrutor());
        Veiculo veiculo = validarECarregarVeiculo(agendamento.getVeiculo().getId(), dto.idVeiculo());
        AulaPratica aulaPratica = validarECarregarAulaPratica(dto.idAulaPratica());

        validarCompatibilidadeCategorias(aulaPratica, instrutor, veiculo);

        // Se o status novo for CANCELADO, não é necessário validar conflito de horário
        StatusAgendamento novoStatus = dto.status() != null ? dto.status() : agendamento.getStatus();
        if (novoStatus != StatusAgendamento.CANCELADO) {
            validarConflitosHorario(dto, agendamento.getId());
        }

        agendamento.setDataAula(dto.dataAula());
        agendamento.setHorarioInicio(dto.horarioInicio());
        agendamento.setHorarioTermino(dto.horarioTermino());
        agendamento.setStatus(novoStatus);
        agendamento.setAluno(aluno);
        agendamento.setInstrutor(instrutor);
        agendamento.setVeiculo(veiculo);
        agendamento.setAulaPratica(aulaPratica);

        return AgendamentoAulaResponseDTO.fromEntity(agendamento);
    }

    @Transactional
    public AgendamentoAulaResponseDTO atualizarStatus(Long id, StatusAgendamento novoStatus) {
        AgendamentoAula agendamento = repository.buscarParaEscrita(id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Agendamento de aula não encontrado."));

        if (novoStatus == null) {
            throw new RegraNegocioException("O novo status não pode ser nulo.");
        }

        if (agendamento.getStatus() == StatusAgendamento.CANCELADO && novoStatus != StatusAgendamento.CANCELADO) {
            return atualizar(agendamento, new AgendamentoAulaDTO(
                    agendamento.getDataAula(), agendamento.getHorarioInicio(), agendamento.getHorarioTermino(),
                    novoStatus, agendamento.getAluno().getId(), agendamento.getInstrutor().getId(),
                    agendamento.getVeiculo().getId(), agendamento.getAulaPratica().getId()));
        }

        agendamento.setStatus(novoStatus);
        return AgendamentoAulaResponseDTO.fromEntity(agendamento);
    }

    @Transactional
    public void excluir(Long id) {
        AgendamentoAula agendamento = repository.buscarParaEscrita(id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Agendamento de aula não encontrado."));

        // Se o agendamento já foi concluído ou confirmado, cancelamento deve ser a opção preferencial
        if (agendamento.getStatus() == StatusAgendamento.CONCLUIDO) {
            throw new RegraNegocioException("Não é permitido excluir fisicamente um agendamento já concluído. "
                    + "O histórico de aulas concluídas deve ser preservado.");
        }

        repository.delete(agendamento);
        repository.flush();
    }

    private void validarHorarios(AgendamentoAulaDTO dto) {
        if (!dto.horarioTermino().isAfter(dto.horarioInicio())) {
            throw new RegraNegocioException("O horário de término deve ser posterior ao horário de início.");
        }
    }

    private Aluno validarECarregarAluno(Long anterior, Long id) {
        Aluno aluno = bloquearRecursos(anterior, id,
                chave -> alunoRepository.findByIdOptional(chave, LockModeType.PESSIMISTIC_WRITE), "Aluno");
        if (Boolean.FALSE.equals(aluno.getAtivo())) {
            throw new RegraNegocioException("O aluno informado está inativo no sistema.");
        }
        return aluno;
    }

    private Instrutor validarECarregarInstrutor(Long anterior, Long id) {
        Instrutor instrutor = bloquearRecursos(anterior, id, instrutorRepository::buscarParaEscrita, "Instrutor");
        if (Boolean.FALSE.equals(instrutor.getAtivo())) {
            throw new RegraNegocioException("O instrutor informado está inativo no sistema.");
        }
        return instrutor;
    }

    private Veiculo validarECarregarVeiculo(Long anterior, Long id) {
        Veiculo veiculo = bloquearRecursos(anterior, id, veiculoRepository::buscarParaEscrita, "Veículo");
        if (Boolean.FALSE.equals(veiculo.getAtivo())) {
            throw new RegraNegocioException("O veículo informado está inativo no sistema.");
        }
        return veiculo;
    }

    // A ordem global é aluno, instrutor e veículo. Dentro de cada tipo, bloqueie por ID crescente.
    private <T> T bloquearRecursos(Long anterior, Long atual, Function<Long, Optional<T>> bloquear, String tipo) {
        if (anterior != null && anterior < atual) {
            bloquear.apply(anterior);
        }
        T recurso = bloquear.apply(atual)
                .orElseThrow(() -> new RecursoNaoEncontrado(tipo + " com ID " + atual + " não encontrado."));
        if (anterior != null && anterior > atual) {
            bloquear.apply(anterior);
        }
        return recurso;
    }

    private AulaPratica validarECarregarAulaPratica(Long id) {
        return aulaPraticaRepository.findByIdOptional(id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Aula prática com ID " + id + " não encontrada."));
    }

    private void validarCompatibilidadeCategorias(AulaPratica aula, Instrutor instrutor, Veiculo veiculo) {
        CategoriaHabilitacao catExigida = aula.getCategoriaHabilitacao();
        if (catExigida == null) {
            throw new RegraNegocioException("A aula prática selecionada não possui categoria de habilitação vinculada.");
        }

        // Verifica se instrutor possui a categoria
        boolean instrutorApto = instrutor.getCategorias().stream()
                .anyMatch(c -> c.getId().equals(catExigida.getId()));
        if (!instrutorApto) {
            throw new RegraNegocioException("O instrutor não possui a categoria de habilitação exigida pela aula prática ("
                    + catExigida.getNome() + ").");
        }

        // Verifica se veículo pertence à categoria
        if (veiculo.getCategoriaHabilitacao() == null
                || !veiculo.getCategoriaHabilitacao().getId().equals(catExigida.getId())) {
            throw new RegraNegocioException("O veículo não é compatível com a categoria de habilitação exigida pela aula prática ("
                    + catExigida.getNome() + ").");
        }
    }

    private void validarConflitosHorario(AgendamentoAulaDTO dto, Long ignoreId) {
        // Conflito de instrutor
        List<AgendamentoAula> conflitosInstrutor = repository.findConflitosInstrutor(
                dto.idInstrutor(), dto.dataAula(), dto.horarioInicio(), dto.horarioTermino(), ignoreId);
        if (!conflitosInstrutor.isEmpty()) {
            throw new RegraNegocioException("Conflito de horário: o instrutor já possui aula agendada nesse período na data selecionada.");
        }

        // Conflito de veículo
        List<AgendamentoAula> conflitosVeiculo = repository.findConflitosVeiculo(
                dto.idVeiculo(), dto.dataAula(), dto.horarioInicio(), dto.horarioTermino(), ignoreId);
        if (!conflitosVeiculo.isEmpty()) {
            throw new RegraNegocioException("Conflito de horário: o veículo já possui aula agendada nesse período na data selecionada.");
        }

        // Conflito de aluno
        List<AgendamentoAula> conflitosAluno = repository.findConflitosAluno(
                dto.idAluno(), dto.dataAula(), dto.horarioInicio(), dto.horarioTermino(), ignoreId);
        if (!conflitosAluno.isEmpty()) {
            throw new RegraNegocioException("Conflito de horário: o aluno já possui aula agendada nesse período na data selecionada.");
        }
    }
}
