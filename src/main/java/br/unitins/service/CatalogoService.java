package br.unitins.service;

import java.math.BigDecimal;
import java.util.List;

import br.unitins.problem.DetalheHttpPublico.RequisicaoInvalida;
import br.unitins.problem.DetalheHttpPublico.RecursoNaoEncontrado;
import br.unitins.dto.OfertaAulaDetalheDTO;
import br.unitins.dto.OfertaAulaResumoDTO;
import br.unitins.dto.TipoOfertaAula;
import br.unitins.repository.OfertaAulaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class CatalogoService {

    @Inject
    OfertaAulaRepository repository;

    public List<OfertaAulaResumoDTO> listar(String nome, String tipo, String precoMin, String precoMax) {
        TipoOfertaAula tipoOferta = lerTipo(tipo);
        BigDecimal minimo = lerPreco(precoMin, "precoMin");
        BigDecimal maximo = lerPreco(precoMax, "precoMax");
        if (minimo != null && maximo != null && minimo.compareTo(maximo) > 0) {
            throw new RequisicaoInvalida("precoMin deve ser menor ou igual a precoMax.");
        }

        return repository.buscar(nome, tipoOferta == null ? null : tipoOferta.entidade(), minimo, maximo)
                .stream()
                .map(OfertaAulaResumoDTO::fromEntity)
                .toList();
    }

    @Transactional
    public OfertaAulaDetalheDTO buscarPorId(Long id) {
        return repository.findByIdOptional(id)
                .map(OfertaAulaDetalheDTO::fromEntity)
                .orElseThrow(() -> new RecursoNaoEncontrado("Oferta de aula não encontrada."));
    }

    private TipoOfertaAula lerTipo(String tipo) {
        if (tipo == null) {
            return null;
        }
        try {
            return TipoOfertaAula.valueOf(tipo);
        } catch (IllegalArgumentException e) {
            throw new RequisicaoInvalida("tipo deve ser AULA_PRATICA, AULA_TEORICA ou PACOTE_AULAS.");
        }
    }

    private BigDecimal lerPreco(String valor, String campo) {
        if (valor == null) {
            return null;
        }
        BigDecimal preco;
        try {
            preco = new BigDecimal(valor);
        } catch (NumberFormatException e) {
            throw new RequisicaoInvalida(campo + " deve ser um número decimal.");
        }
        if (preco.signum() < 0) {
            throw new RequisicaoInvalida(campo + " deve ser maior ou igual a zero.");
        }
        return preco;
    }
}
