package br.unitins.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import br.unitins.dto.AgendamentoAulaDTO;
import br.unitins.dto.AgendamentoAulaResponseDTO;
import br.unitins.dto.AlunoDTO;
import br.unitins.dto.AlunoResponseDTO;
import br.unitins.dto.AulaPraticaDTO;
import br.unitins.dto.AulaPraticaResponseDTO;
import br.unitins.dto.AutoescolaDTO;
import br.unitins.dto.AutoescolaResponseDTO;
import br.unitins.dto.CategoriaHabilitacaoDTO;
import br.unitins.dto.CategoriaHabilitacaoResponseDTO;
import br.unitins.dto.DocumentoVeiculoDTO;
import br.unitins.dto.InstrutorDTO;
import br.unitins.dto.InstrutorResponseDTO;
import br.unitins.dto.VeiculoDTO;
import br.unitins.dto.VeiculoResponseDTO;
import br.unitins.model.StatusAgendamento;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.AlunoRepository;
import br.unitins.repository.AulaPraticaRepository;
import br.unitins.repository.AutoescolaRepository;
import br.unitins.repository.CategoriaHabilitacaoRepository;
import br.unitins.repository.InstrutorRepository;
import br.unitins.repository.VeiculoRepository;
import br.unitins.util.TestCleanup;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.TestTransaction;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.ws.rs.core.Response.Status;

@QuarkusTest
public class AgendamentoAulaBusinessTest {

    @Inject
    AgendamentoAulaService agendamentoService;

    @Inject
    AlunoService alunoService;

    @Inject
    InstrutorService instrutorService;

    @Inject
    VeiculoService veiculoService;

    @Inject
    AutoescolaService autoescolaService;

    @Inject
    AulaPraticaService aulaPraticaService;

    @Inject
    CategoriaHabilitacaoService categoriaService;

    @Inject
    TestCleanup testCleanup;

    @Inject
    AlunoRepository alunoRepository;

    @Inject
    InstrutorRepository instrutorRepository;

    @Inject
    VeiculoRepository veiculoRepository;

    @Inject
    AutoescolaRepository autoescolaRepository;

    @Inject
    AulaPraticaRepository aulaPraticaRepository;

    @Inject
    CategoriaHabilitacaoRepository categoriaRepository;

    @Inject
    EntityManager em;

    private Long idAutoescola;
    private Long idCatA;
    private Long idCatB;
    private Long idAluno;
    private Long idInstrutorB;
    private Long idVeiculoB;
    private Long idAulaPraticaB;
    private Long idAulaPraticaA;

    @BeforeEach
    public void setup() {
        // Limpa apenas agendamentos criados por testes anteriores desta classe.
        // SEGURANÇA: opera no banco autoescola_test (perfil %test),
        // jamais toca o banco de desenvolvimento autoescola.
        // O TestCleanup usa @Transactional próprio, garantindo commit antes do teste iniciar.
        testCleanup.limparAgendamentos();

        // 1. Autoescola
        AutoescolaResponseDTO auto = autoescolaRepository.findByCnpj("11222333000199")
                .map(AutoescolaResponseDTO::fromEntity)
                .orElseGet(() -> autoescolaService.cadastrar(new AutoescolaDTO(
                        "Autoescola Teste Agendamento", "11.222.333/0001-99", "3215-1111", "agendamento@autoescola.com", "Rua 1")));
        idAutoescola = auto.id();

        // 2. Categorias A e B
        CategoriaHabilitacaoResponseDTO catA = categoriaRepository.find("upper(nome)", "A").firstResultOptional()
                .map(CategoriaHabilitacaoResponseDTO::fromEntity)
                .orElseGet(() -> categoriaService.cadastrar(new CategoriaHabilitacaoDTO("A", "Motos")));
        idCatA = catA.id();

        CategoriaHabilitacaoResponseDTO catB = categoriaRepository.find("upper(nome)", "B").firstResultOptional()
                .map(CategoriaHabilitacaoResponseDTO::fromEntity)
                .orElseGet(() -> categoriaService.cadastrar(new CategoriaHabilitacaoDTO("B", "Carros")));
        idCatB = catB.id();

        // 3. Aulas Práticas
        AulaPraticaResponseDTO aulaB = aulaPraticaRepository.find("nome", "Aula Prática Cat B Agendamento").firstResultOptional()
                .map(AulaPraticaResponseDTO::fromEntity)
                .orElseGet(() -> aulaPraticaService.cadastrar(new AulaPraticaDTO(
                        "Aula Prática Cat B Agendamento", "Carro B", new BigDecimal("80.00"), idCatB)));
        idAulaPraticaB = aulaB.id();

        AulaPraticaResponseDTO aulaA = aulaPraticaRepository.find("nome", "Aula Prática Cat A Agendamento").firstResultOptional()
                .map(AulaPraticaResponseDTO::fromEntity)
                .orElseGet(() -> aulaPraticaService.cadastrar(new AulaPraticaDTO(
                        "Aula Prática Cat A Agendamento", "Moto A", new BigDecimal("70.00"), idCatA)));
        idAulaPraticaA = aulaA.id();

        // 4. Aluno
        AlunoResponseDTO aluno = alunoRepository.findByCpf("99988877714")
                .map(AlunoResponseDTO::fromEntity)
                .orElseGet(() -> alunoService.cadastrar(new AlunoDTO(
                        "Aluno Teste Agendamento", "999.888.777-14", "9999-1111", "aluno.agenda@test.com", true)));
        idAluno = aluno.id();

        // 5. Instrutor habilitado apenas na categoria B
        InstrutorResponseDTO instrutor = instrutorRepository.findByCpf("88877766601")
                .map(InstrutorResponseDTO::fromEntity)
                .orElseGet(() -> instrutorService.cadastrar(new InstrutorDTO(
                        "Instrutor B Teste", "888.777.666-01", "REG-AG-01", "9888-2222", true, idAutoescola, List.of(idCatB))));
        idInstrutorB = instrutor.id();

        // 6. Veículo categoria B
        VeiculoResponseDTO veiculo = veiculoRepository.findByPlaca("AGE1A01")
                .map(VeiculoResponseDTO::fromEntity)
                .orElseGet(() -> veiculoService.cadastrar(new VeiculoDTO(
                        "AGE-1A01", "Fiat", "Mobi", 2023, true, idAutoescola, idCatB,
                        new DocumentoVeiculoDTO("CRLV-AG-01", LocalDate.of(2027, 12, 31)))));
        idVeiculoB = veiculo.id();
    }

    @Test
    public void testRejeitarHorarioTerminoAnteriorOuIgualInicio() {
        AgendamentoAulaDTO dtoInvalido = new AgendamentoAulaDTO(
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                LocalTime.of(9, 0), // Término antes do início!
                StatusAgendamento.AGENDADO,
                idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB
        );

        RegraNegocioException ex = assertThrows(RegraNegocioException.class, () -> agendamentoService.cadastrar(dtoInvalido));
        assertEquals("O horário de término deve ser posterior ao horário de início.", ex.getMessage());

        AgendamentoAulaDTO dtoIgual = new AgendamentoAulaDTO(
                LocalDate.of(2026, 12, 1),
                LocalTime.of(10, 0),
                LocalTime.of(10, 0), // Término igual ao início!
                StatusAgendamento.AGENDADO,
                idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB
        );

        assertThrows(RegraNegocioException.class, () -> agendamentoService.cadastrar(dtoIgual));
    }

    @Test
    public void testRejeitarIncompatibilidadeDeCategoriaInstrutorEVeiculo() {
        // Tentar agendar uma aula prática de Moto (Cat A) usando um instrutor e veículo de Cat B
        AgendamentoAulaDTO dtoIncompativel = new AgendamentoAulaDTO(
                LocalDate.of(2026, 12, 1),
                LocalTime.of(14, 0),
                LocalTime.of(15, 0),
                StatusAgendamento.AGENDADO,
                idAluno, idInstrutorB, idVeiculoB, idAulaPraticaA // Aula de moto!
        );

        RegraNegocioException ex = assertThrows(RegraNegocioException.class, () -> agendamentoService.cadastrar(dtoIncompativel));
        assertTrue(ex.getMessage().contains("não possui a categoria de habilitação exigida"));
    }

    @Test
    public void testRejeitarConflitoDeHorarioParaMesmoInstrutor() {
        LocalDate data = LocalDate.of(2026, 12, 2);

        // Agendamento 1: 08:00 às 09:00
        AgendamentoAulaDTO ag1 = new AgendamentoAulaDTO(
                data, LocalTime.of(8, 0), LocalTime.of(9, 0),
                StatusAgendamento.AGENDADO, idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB);
        agendamentoService.cadastrar(ag1);

        // Agendamento 2 conflitante: 08:30 às 09:30 (sobrepõe o instrutor)
        AgendamentoAulaDTO ag2 = new AgendamentoAulaDTO(
                data, LocalTime.of(8, 30), LocalTime.of(9, 30),
                StatusAgendamento.AGENDADO, idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB);

        RegraNegocioException ex = assertThrows(RegraNegocioException.class, () -> agendamentoService.cadastrar(ag2));
        assertTrue(ex.getMessage().contains("Conflito de horário: o instrutor já possui aula agendada"));
    }

    @Test
    public void testAceitarHorariosConsecutivosSemSobreposicao() {
        LocalDate data = LocalDate.of(2026, 12, 3);

        // Aula 1: 08:00 às 09:00
        AgendamentoAulaDTO ag1 = new AgendamentoAulaDTO(
                data, LocalTime.of(8, 0), LocalTime.of(9, 0),
                StatusAgendamento.AGENDADO, idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB);
        AgendamentoAulaResponseDTO r1 = agendamentoService.cadastrar(ag1);
        assertNotNull(r1.id());

        // Aula 2: 09:00 às 10:00 (termina exatamente quando a outra começa -> consecutivo sem conflito!)
        AgendamentoAulaDTO ag2 = new AgendamentoAulaDTO(
                data, LocalTime.of(9, 0), LocalTime.of(10, 0),
                StatusAgendamento.AGENDADO, idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB);
        AgendamentoAulaResponseDTO r2 = agendamentoService.cadastrar(ag2);
        assertNotNull(r2.id());
    }

    @ParameterizedTest
    @EnumSource(value = StatusAgendamento.class, names = "CANCELADO", mode = EnumSource.Mode.EXCLUDE)
    public void testIgnorarAgendamentoCanceladoAoVerificarConflitos(StatusAgendamento novoStatus) {
        LocalDate data = LocalDate.of(2026, 12, 4);

        // Cadastra aula 08:00 às 09:00
        AgendamentoAulaDTO ag1 = new AgendamentoAulaDTO(
                data, LocalTime.of(8, 0), LocalTime.of(9, 0),
                StatusAgendamento.AGENDADO, idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB);
        AgendamentoAulaResponseDTO r1 = agendamentoService.cadastrar(ag1);

        // Cancela a aula
        agendamentoService.atualizarStatus(r1.id(), StatusAgendamento.CANCELADO);

        // Novo agendamento no mesmo horário 08:00 às 09:00 deve ser aceito porque a anterior está CANCELADA
        AgendamentoAulaDTO ag2 = new AgendamentoAulaDTO(
                data, LocalTime.of(8, 0), LocalTime.of(9, 0),
                StatusAgendamento.AGENDADO, idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB);
        AgendamentoAulaResponseDTO r2 = agendamentoService.cadastrar(ag2);
        assertNotNull(r2.id());

        AgendamentoAulaDTO reativacao = new AgendamentoAulaDTO(data, ag1.horarioInicio(), ag1.horarioTermino(),
                novoStatus, idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB);
        RegraNegocioException erroAtualizacaoCompleta = assertThrows(RegraNegocioException.class,
                () -> agendamentoService.atualizar(r1.id(), reativacao));
        RegraNegocioException ex = assertThrows(RegraNegocioException.class,
                () -> agendamentoService.atualizarStatus(r1.id(), novoStatus));
        assertTrue(erroAtualizacaoCompleta.getMessage().contains("Conflito de horário"));
        assertEquals(erroAtualizacaoCompleta.getMessage(), ex.getMessage());
        assertEquals(StatusAgendamento.CANCELADO, agendamentoService.buscarPorId(r1.id()).status());

        agendamentoService.atualizarStatus(r2.id(), StatusAgendamento.CANCELADO);
        assertEquals(novoStatus, agendamentoService.atualizarStatus(r1.id(), novoStatus).status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"aluno", "instrutor", "veículo", "categoria do instrutor", "categoria do veículo"})
    @TestTransaction
    public void testReativarComRecursoInativoOuCategoriaIncompativel(String restricao) {
        AgendamentoAulaDTO dto = new AgendamentoAulaDTO(
                LocalDate.of(2026, 12, 4), LocalTime.of(8, 0), LocalTime.of(9, 0),
                StatusAgendamento.CANCELADO, idAluno, idInstrutorB, idVeiculoB, idAulaPraticaB);
        Long id = agendamentoService.cadastrar(dto).id();

        String mensagem = switch (restricao) {
            case "aluno" -> {
                alunoRepository.findById(idAluno).setAtivo(false);
                yield "O aluno informado está inativo";
            }
            case "instrutor" -> {
                instrutorRepository.findById(idInstrutorB).setAtivo(false);
                yield "O instrutor informado está inativo";
            }
            case "veículo" -> {
                veiculoRepository.findById(idVeiculoB).setAtivo(false);
                yield "O veículo informado está inativo";
            }
            case "categoria do instrutor" -> {
                instrutorRepository.findById(idInstrutorB).getCategorias().clear();
                yield "O instrutor não possui a categoria";
            }
            case "categoria do veículo" -> {
                veiculoRepository.findById(idVeiculoB).setCategoriaHabilitacao(categoriaRepository.findById(idCatA));
                yield "O veículo não é compatível";
            }
            default -> throw new IllegalArgumentException(restricao);
        };

        RegraNegocioException ex = assertThrows(RegraNegocioException.class,
                () -> agendamentoService.atualizarStatus(id, StatusAgendamento.AGENDADO));
        assertTrue(ex.getMessage().contains(mensagem));
    }

    @ParameterizedTest
    @ValueSource(strings = {"aluno", "instrutor", "veículo"})
    void criacoesConcorrentesDisputamUmUnicoRecurso(String recurso) throws Exception {
        var alternativos = recursosAlternativos();
        var primeira = horario(8, idAluno, idInstrutorB, idVeiculoB);
        var segunda = horario(8,
                recurso.equals("aluno") ? idAluno : alternativos.aluno(),
                recurso.equals("instrutor") ? idInstrutorB : alternativos.instrutor(),
                recurso.equals("veículo") ? idVeiculoB : alternativos.veiculo());

        var pendente = QuarkusTransaction.requiringNew().call(() -> {
            agendamentoService.cadastrar(primeira);
            return iniciarEAguardarBloqueio(() -> agendamentoService.cadastrar(segunda));
        });

        assertRejeicao(pendente, "Conflito de horário: o " + recurso);
        assertEquals(1, agendamentoService.buscarPorData(primeira.dataAula()).size());
    }

    @Test
    void reativacaoAguardaCriacaoConcorrente() throws Exception {
        var dto = horario(8, idAluno, idInstrutorB, idVeiculoB);
        Long cancelado = agendamentoService.cadastrar(dto).id();
        agendamentoService.atualizarStatus(cancelado, StatusAgendamento.CANCELADO);

        var pendente = QuarkusTransaction.requiringNew().call(() -> {
            agendamentoService.cadastrar(dto);
            return iniciarEAguardarBloqueio(
                    () -> agendamentoService.atualizarStatus(cancelado, StatusAgendamento.CONFIRMADO));
        });

        assertRejeicao(pendente, "Conflito de horário");
        assertEquals(StatusAgendamento.CANCELADO, agendamentoService.buscarPorId(cancelado).status());
        assertEquals(1, ocupacoesNoHorario(dto));
    }

    @Test
    void criacaoAguardaReativacaoConcorrente() throws Exception {
        var dto = horario(8, idAluno, idInstrutorB, idVeiculoB);
        Long cancelado = agendamentoService.cadastrar(dto).id();
        agendamentoService.atualizarStatus(cancelado, StatusAgendamento.CANCELADO);

        var pendente = QuarkusTransaction.requiringNew().call(() -> {
            agendamentoService.atualizarStatus(cancelado, StatusAgendamento.CONFIRMADO);
            return iniciarEAguardarBloqueio(() -> agendamentoService.cadastrar(dto));
        });

        assertRejeicao(pendente, "Conflito de horário");
        assertEquals(StatusAgendamento.CONFIRMADO, agendamentoService.buscarPorId(cancelado).status());
        assertEquals(1, ocupacoesNoHorario(dto));
    }

    @Test
    void alteracaoDeStatusUsaCancelamentoConfirmadoPelaTransacaoConcorrente() throws Exception {
        var dto = horario(8, idAluno, idInstrutorB, idVeiculoB);
        Long id = agendamentoService.cadastrar(dto).id();

        var pendente = QuarkusTransaction.requiringNew().call(() -> {
            agendamentoService.atualizarStatus(id, StatusAgendamento.CANCELADO);
            agendamentoService.cadastrar(dto);
            return iniciarEAguardarBloqueio(
                    () -> agendamentoService.atualizarStatus(id, StatusAgendamento.CONFIRMADO));
        });

        assertRejeicao(pendente, "Conflito de horário");
        assertEquals(StatusAgendamento.CANCELADO, agendamentoService.buscarPorId(id).status());
        assertEquals(1, ocupacoesNoHorario(dto));
    }

    @Test
    void atualizacoesConcorrentesDisputamOsMesmosRecursos() throws Exception {
        var alternativos = recursosAlternativos();
        Long primeiro = agendamentoService.cadastrar(horario(8, idAluno, idInstrutorB, idVeiculoB)).id();
        var original = horario(9, alternativos.aluno(), alternativos.instrutor(), alternativos.veiculo());
        Long segundo = agendamentoService.cadastrar(original).id();
        var destino = horario(10, idAluno, idInstrutorB, idVeiculoB);

        var pendente = QuarkusTransaction.requiringNew().call(() -> {
            agendamentoService.atualizar(primeiro, destino);
            return iniciarEAguardarBloqueio(() -> agendamentoService.atualizar(segundo, destino));
        });

        assertRejeicao(pendente, "Conflito de horário");
        assertEquals(1, ocupacoesNoHorario(destino));
        var segundoPersistido = agendamentoService.buscarPorId(segundo);
        assertEquals(original.horarioInicio(), segundoPersistido.horarioInicio());
        assertEquals(original.idAluno(), segundoPersistido.aluno().id());
    }

    @Test
    void atualizacaoBloqueiaRecursosAnterioresAteLiberarHorario() throws Exception {
        var alternativos = recursosAlternativos();
        var original = horario(8, idAluno, idInstrutorB, idVeiculoB);
        Long id = agendamentoService.cadastrar(original).id();
        var destino = horario(8, alternativos.aluno(), alternativos.instrutor(), alternativos.veiculo());

        var pendente = QuarkusTransaction.requiringNew().call(() -> {
            agendamentoService.atualizar(id, destino);
            return iniciarEAguardarBloqueio(() -> agendamentoService.cadastrar(original));
        });

        var novo = pendente.get(15, TimeUnit.SECONDS);
        assertEquals(original.idAluno(), novo.aluno().id());
        assertEquals(destino.idAluno(), agendamentoService.buscarPorId(id).aluno().id());
        assertEquals(2, ocupacoesNoHorario(original));
    }

    @Test
    void trocasConcorrentesDeRecursosRespeitamOrdemCrescenteDeId() throws Exception {
        var alternativos = recursosAlternativos();
        Long primeiro = agendamentoService.cadastrar(horario(8, idAluno, idInstrutorB, idVeiculoB)).id();
        Long segundo = agendamentoService.cadastrar(
                horario(9, alternativos.aluno(), alternativos.instrutor(), alternativos.veiculo())).id();
        var destinoPrimeiro = horario(8, alternativos.aluno(), alternativos.instrutor(), alternativos.veiculo());
        var destinoSegundo = horario(9, idAluno, idInstrutorB, idVeiculoB);

        var pendente = QuarkusTransaction.requiringNew().call(() -> {
            alunoRepository.findByIdOptional(Math.min(idAluno, alternativos.aluno()), LockModeType.PESSIMISTIC_WRITE)
                    .orElseThrow();
            var troca = iniciarEAguardarBloqueio(() -> agendamentoService.atualizar(segundo, destinoSegundo));
            agendamentoService.atualizar(primeiro, destinoPrimeiro);
            return troca;
        });

        pendente.get(15, TimeUnit.SECONDS);
        assertEquals(destinoPrimeiro.idAluno(), agendamentoService.buscarPorId(primeiro).aluno().id());
        assertEquals(destinoSegundo.idAluno(), agendamentoService.buscarPorId(segundo).aluno().id());
        assertEquals(1, ocupacoesNoHorario(destinoPrimeiro));
        assertEquals(1, ocupacoesNoHorario(destinoSegundo));
    }

    @Test
    void criacoesComRecursosDistintosPodemConfirmarEmParalelo() {
        var alternativos = recursosAlternativos();
        var primeira = horario(8, idAluno, idInstrutorB, idVeiculoB);
        var segunda = horario(8, alternativos.aluno(), alternativos.instrutor(), alternativos.veiculo());

        QuarkusTransaction.requiringNew().call(() -> {
            var primeiro = agendamentoService.cadastrar(primeira);
            var segundo = CompletableFuture.supplyAsync(() -> agendamentoService.cadastrar(segunda))
                    .get(10, TimeUnit.SECONDS);
            assertEquals(primeira.idAluno(), primeiro.aluno().id());
            assertEquals(segunda.idAluno(), segundo.aluno().id());
            return segundo;
        });

        assertEquals(2, ocupacoesNoHorario(primeira));
    }

    @Test
    void reativacaoLeSituacaoDoInstrutorAposDesativacaoConcorrente() throws Exception {
        var dto = horario(8, idAluno, idInstrutorB, idVeiculoB);
        Long cancelado = agendamentoService.cadastrar(dto).id();
        agendamentoService.atualizarStatus(cancelado, StatusAgendamento.CANCELADO);
        var inativo = new InstrutorDTO("Instrutor B Teste", "888.777.666-01", "REG-AG-01", "9888-2222",
                false, idAutoescola, List.of(idCatB));

        try {
            var pendente = QuarkusTransaction.requiringNew().call(() -> {
                instrutorService.atualizar(idInstrutorB, inativo);
                return iniciarEAguardarBloqueio(
                        () -> agendamentoService.atualizarStatus(cancelado, StatusAgendamento.AGENDADO));
            });

            assertRejeicao(pendente, "O instrutor informado está inativo");
            assertEquals(0, ocupacoesNoHorario(dto));
        } finally {
            instrutorService.atualizar(idInstrutorB, new InstrutorDTO(inativo.nome(), inativo.cpf(),
                    inativo.registroProfissional(), inativo.telefone(), true, idAutoescola, List.of(idCatB)));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"instrutor", "veículo"})
    void exclusaoDeRecursoAguardaCriacaoEProtegeVinculo(String recurso) throws Exception {
        var dto = horario(8, idAluno, idInstrutorB, idVeiculoB);

        var pendente = QuarkusTransaction.requiringNew().call(() -> {
            agendamentoService.cadastrar(dto);
            return iniciarEAguardarBloqueio(() -> {
                if (recurso.equals("instrutor")) {
                    instrutorService.excluir(idInstrutorB);
                } else {
                    veiculoService.excluir(idVeiculoB);
                }
                return null;
            });
        });

        assertRejeicao(pendente, "Não é possível excluir o " + recurso);
        assertEquals(1, ocupacoesNoHorario(dto));
    }

    private <T> CompletableFuture<T> iniciarEAguardarBloqueio(Supplier<T> operacao) throws InterruptedException {
        var pendente = CompletableFuture.supplyAsync(operacao);
        long prazo = System.nanoTime() + TimeUnit.SECONDS.toNanos(8);
        while (!pendente.isDone() && System.nanoTime() < prazo) {
            boolean aguardando = (Boolean) em.createNativeQuery("""
                    select exists (select 1 from pg_locks
                        where not granted and pg_backend_pid() = any(pg_blocking_pids(pid)))
                    """).getSingleResult();
            if (aguardando) {
                return pendente;
            }
            Thread.sleep(25);
        }
        return fail("O PostgreSQL não registrou a espera pela primeira transação.");
    }

    private void assertRejeicao(CompletableFuture<?> pendente, String mensagem) {
        var erro = assertThrows(ExecutionException.class, () -> pendente.get(15, TimeUnit.SECONDS));
        var regra = assertInstanceOf(RegraNegocioException.class, erro.getCause());
        assertEquals(Status.BAD_REQUEST, regra.getStatus());
        assertTrue(regra.getMessage().contains(mensagem), regra::getMessage);
    }

    private long ocupacoesNoHorario(AgendamentoAulaDTO dto) {
        return agendamentoService.buscarPorData(dto.dataAula()).stream()
                .filter(aula -> aula.status() != StatusAgendamento.CANCELADO)
                .filter(aula -> aula.horarioInicio().isBefore(dto.horarioTermino())
                        && aula.horarioTermino().isAfter(dto.horarioInicio()))
                .count();
    }

    private AgendamentoAulaDTO horario(int hora, Long aluno, Long instrutor, Long veiculo) {
        return new AgendamentoAulaDTO(LocalDate.of(2026, 12, 5), LocalTime.of(hora, 0), LocalTime.of(hora + 1, 0),
                StatusAgendamento.AGENDADO, aluno, instrutor, veiculo, idAulaPraticaB);
    }

    private Recursos recursosAlternativos() {
        var aluno = alunoRepository.findByCpf("99988877727").map(AlunoResponseDTO::fromEntity)
                .orElseGet(() -> alunoService.cadastrar(new AlunoDTO("Aluno alternativo", "999.888.777-27",
                        "9999-1112", "aluno.alternativo@example.test", true)));
        var instrutor = instrutorRepository.findByCpf("88877766627").map(InstrutorResponseDTO::fromEntity)
                .orElseGet(() -> instrutorService.cadastrar(new InstrutorDTO("Instrutor alternativo", "888.777.666-27",
                        "REG-AG-02", "9888-2223", true, idAutoescola, List.of(idCatB))));
        var veiculo = veiculoRepository.findByPlaca("AGE1A02").map(VeiculoResponseDTO::fromEntity)
                .orElseGet(() -> veiculoService.cadastrar(new VeiculoDTO("AGE-1A02", "Fiat", "Mobi", 2023, true,
                        idAutoescola, idCatB, new DocumentoVeiculoDTO("CRLV-AG-02", LocalDate.of(2027, 12, 31)))));
        return new Recursos(aluno.id(), instrutor.id(), veiculo.id());
    }

    private record Recursos(Long aluno, Long instrutor, Long veiculo) {}
}
