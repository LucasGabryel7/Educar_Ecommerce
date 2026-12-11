package br.unitins.service;

import org.hibernate.exception.ConstraintViolationException;

import br.unitins.model.OfertaAula;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.ItemPedidoRepository;
import br.unitins.repository.OfertaAulaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.core.Response.Status;

@ApplicationScoped
public class ExclusaoOfertaService {
    @Inject
    OfertaAulaRepository ofertas;
    @Inject
    ItemPedidoRepository itensPedido;

    public void bloquear(Long id) {
        ofertas.bloquearParaExclusao(id);
    }

    public void validarSemPedidos(Long id) {
        if (itensPedido.count("oferta.id", id) > 0) {
            throw new RegraNegocioException("A oferta está vinculada a pedidos e deve ser preservada no histórico.",
                    Status.CONFLICT);
        }
    }

    public void excluir(OfertaAula oferta) {
        try {
            ofertas.delete(oferta);
            ofertas.flush();
        } catch (ConstraintViolationException e) {
            // Uma referência de outro módulo pode ter sido criada após suas verificações.
            if ("23503".equals(e.getSQLState())) {
                throw new RegraNegocioException("A oferta está vinculada a outros registros e não pode ser excluída.",
                        Status.CONFLICT);
            }
            throw e;
        }
    }
}
