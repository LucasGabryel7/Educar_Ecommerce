package br.unitins.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import br.unitins.problem.DetalheHttpPublico.RecursoNaoEncontrado;
import br.unitins.dto.CompraPedidoDTO;
import br.unitins.dto.ItemPedidoDTO;
import br.unitins.dto.PedidoClienteResponseDTO;
import br.unitins.dto.PedidoDTO;
import br.unitins.dto.PedidoResponseDTO;
import br.unitins.model.Aluno;
import br.unitins.model.ItemPedido;
import br.unitins.model.OfertaAula;
import br.unitins.model.Pedido;
import br.unitins.model.StatusPedido;
import br.unitins.model.Usuario;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.AlunoRepository;
import br.unitins.repository.OfertaAulaRepository;
import br.unitins.repository.PedidoRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response.Status;

@ApplicationScoped
public class PedidoService {
    private static final BigDecimal VALOR_MAXIMO = new BigDecimal("99999999.99");

    @Inject
    PedidoRepository repository;

    @Inject
    UsuarioAutenticadoService usuarioAutenticado;

    @Inject
    AlunoRepository alunoRepository;

    @Inject
    OfertaAulaRepository ofertaRepository;

    public List<PedidoResponseDTO> listarTodos() {
        return repository.listAll()
                .stream()
                .map(PedidoResponseDTO::fromEntity)
                .toList();
    }

    public PedidoResponseDTO buscarPorId(Long id) {
        Pedido pedido = repository.findByIdOptional(id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Pedido não encontrado."));
        return PedidoResponseDTO.fromEntity(pedido);
    }

    public List<PedidoResponseDTO> buscarPorAluno(Long alunoId) {
        if (alunoId == null) {
            throw new RegraNegocioException("O ID do aluno deve ser informado.");
        }

        alunoRepository.findByIdOptional(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontrado("Aluno não encontrado."));

        return repository.findByAluno(alunoId)
                .stream()
                .map(PedidoResponseDTO::fromEntity)
                .toList();
    }

    public List<PedidoResponseDTO> buscarPorStatus(StatusPedido status) {
        if (status == null) {
            throw new RegraNegocioException("O status do pedido deve ser informado.");
        }

        return repository.findByStatus(status)
                .stream()
                .map(PedidoResponseDTO::fromEntity)
                .toList();
    }

    public List<PedidoResponseDTO> buscarPorStatus(String statusStr) {
        if (statusStr == null || statusStr.isBlank()) {
            throw new RegraNegocioException("O status do pedido deve ser informado.");
        }

        StatusPedido status;
        try {
            status = StatusPedido.valueOf(statusStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException("Status de pedido inválido.");
        }

        return buscarPorStatus(status);
    }

    @Transactional
    public PedidoResponseDTO cadastrar(PedidoDTO dto) {
        if (dto == null) {
            throw new RegraNegocioException("Os dados do pedido são obrigatórios.");
        }

        if (dto.idAluno() == null) {
            throw new RegraNegocioException("O ID do aluno é obrigatório.");
        }

        Aluno aluno = alunoRepository.findByIdOptional(dto.idAluno(), LockModeType.PESSIMISTIC_READ)
                .orElseThrow(() -> new RecursoNaoEncontrado("Aluno com ID " + dto.idAluno() + " não encontrado."));

        if (!Boolean.TRUE.equals(aluno.getAtivo())) {
            throw new RegraNegocioException("O aluno informado está inativo no sistema.");
        }

        if (dto.itens() == null || dto.itens().isEmpty()) {
            throw new RegraNegocioException("O pedido deve possuir pelo menos um item.");
        }

        return PedidoResponseDTO.fromEntity(criarPedido(aluno, dto.itens(), false));
    }

    @Transactional
    public PedidoClienteResponseDTO comprar(CompraPedidoDTO dto) {
        Usuario usuario = usuarioAutenticado.exigirClienteAtual(LockModeType.PESSIMISTIC_WRITE);
        if (usuario.getAluno() == null) {
            throw new RegraNegocioException("Complete o cadastro para realizar compras.", Status.CONFLICT);
        }
        Aluno aluno = alunoRepository.findByIdOptional(usuario.getAluno().getId(), LockModeType.PESSIMISTIC_READ)
                .filter(vinculado -> Boolean.TRUE.equals(vinculado.getAtivo()))
                .orElseThrow(() -> new RegraNegocioException("O cadastro de aluno está inativo.", Status.CONFLICT));

        List<ItemPedidoDTO> itens = dto.itens().stream()
                .map(item -> new ItemPedidoDTO(item.idOferta(), item.quantidade()))
                .toList();
        if (itens.stream().map(ItemPedidoDTO::idOferta).distinct().count() != itens.size()) {
            throw new RegraNegocioException("Informe cada oferta uma única vez e indique a quantidade desejada.");
        }
        return PedidoClienteResponseDTO.fromEntity(criarPedido(aluno, itens, true));
    }

    @Transactional
    public List<PedidoClienteResponseDTO> listarCompras() {
        Usuario usuario = usuarioAutenticado.exigirClienteAtual(LockModeType.NONE);
        if (usuario.getAluno() == null) {
            return List.of();
        }
        return repository.listarCompras(usuario.getAluno().getId());
    }

    @Transactional
    public PedidoClienteResponseDTO buscarCompra(Long id) {
        Usuario usuario = usuarioAutenticado.exigirClienteAtual(LockModeType.NONE);
        if (usuario.getAluno() == null) {
            throw new RecursoNaoEncontrado("Pedido não encontrado.");
        }
        return repository.buscarCompra(usuario.getAluno().getId(), id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Pedido não encontrado."));
    }

    private Pedido criarPedido(Aluno aluno, List<ItemPedidoDTO> itens, boolean compraCliente) {
        itens.forEach(this::validarItem);
        List<Long> idsOfertas = itens.stream().map(ItemPedidoDTO::idOferta).distinct().toList();
        Map<Long, OfertaAula> ofertas = ofertaRepository.buscarParaPedido(idsOfertas).stream()
                .collect(Collectors.toMap(OfertaAula::getId, Function.identity()));

        Pedido pedido = new Pedido();
        pedido.setAluno(aluno);
        if (compraCliente) {
            pedido.registrarCompraCliente();
        }

        BigDecimal valorTotal = BigDecimal.ZERO;

        for (ItemPedidoDTO itemDTO : itens) {
            OfertaAula oferta = ofertas.get(itemDTO.idOferta());
            if (oferta == null) {
                throw new RecursoNaoEncontrado("Oferta de aula com ID " + itemDTO.idOferta() + " não encontrada.");
            }

            if (oferta.getPreco() == null || oferta.getPreco().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RegraNegocioException("Uma oferta do pedido possui preço inválido para comercialização.");
            }

            BigDecimal precoUnitario = oferta.getPreco();
            BigDecimal subtotal = precoUnitario.multiply(BigDecimal.valueOf(itemDTO.quantidade()));

            ItemPedido item = new ItemPedido();
            item.setOferta(oferta);
            item.setNomeOferta(oferta.getNome());
            item.setPrecoUnitario(precoUnitario);
            item.setQuantidade(itemDTO.quantidade());
            item.setSubtotal(subtotal);

            pedido.adicionarItem(item);
            valorTotal = valorTotal.add(subtotal);
        }

        if (valorTotal.compareTo(VALOR_MAXIMO) > 0) {
            throw new RegraNegocioException("O valor total do pedido excede o limite permitido.");
        }
        pedido.setValorTotal(valorTotal);

        repository.persist(pedido);
        return pedido;
    }

    private void validarItem(ItemPedidoDTO item) {
        if (item == null) {
            throw new RegraNegocioException("Item de pedido não pode ser nulo.");
        }
        if (item.idOferta() == null) {
            throw new RegraNegocioException("O ID da oferta é obrigatório.");
        }
        if (item.quantidade() == null || item.quantidade() < 1) {
            throw new RegraNegocioException("A quantidade do item deve ser no mínimo 1.");
        }
    }

    @Transactional
    public PedidoResponseDTO atualizarStatus(Long id, StatusPedido novoStatus) {
        Pedido pedido = repository.findByIdOptional(id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Pedido não encontrado."));

        if (novoStatus == null) {
            throw new RegraNegocioException("O novo status não pode ser nulo.");
        }

        pedido.setStatus(novoStatus);
        return PedidoResponseDTO.fromEntity(pedido);
    }

    @Transactional
    public PedidoResponseDTO atualizarStatus(Long id, String statusStr) {
        if (statusStr == null || statusStr.isBlank()) {
            throw new RegraNegocioException("O novo status não pode ser nulo.");
        }

        StatusPedido novoStatus;
        try {
            novoStatus = StatusPedido.valueOf(statusStr.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new RegraNegocioException("Status de pedido inválido.");
        }

        return atualizarStatus(id, novoStatus);
    }

    @Transactional
    public void excluir(Long id) {
        Pedido pedido = repository.findByIdOptional(id)
                .orElseThrow(() -> new RecursoNaoEncontrado("Pedido não encontrado."));

        if (pedido.isCompraCliente()) {
            throw new RegraNegocioException("O pedido faz parte do histórico do cliente. "
                    + "Use a alteração de status para cancelá-lo.", Status.CONFLICT);
        }
        repository.delete(pedido);
        repository.flush();
    }
}
