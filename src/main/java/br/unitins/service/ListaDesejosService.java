package br.unitins.service;

import java.util.List;

import org.hibernate.exception.ConstraintViolationException;

import br.unitins.problem.DetalheHttpPublico.RecursoNaoEncontrado;
import br.unitins.dto.OfertaAulaResumoDTO;
import br.unitins.model.ItemListaDesejos;
import br.unitins.model.OfertaAula;
import br.unitins.model.Usuario;
import br.unitins.problem.RegraNegocioException;
import br.unitins.repository.ItemListaDesejosRepository;
import br.unitins.repository.OfertaAulaRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.LockModeType;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response.Status;

@ApplicationScoped
public class ListaDesejosService {
    @Inject
    UsuarioAutenticadoService usuarioAutenticado;
    @Inject
    ItemListaDesejosRepository itens;
    @Inject
    OfertaAulaRepository ofertas;

    @Transactional
    public List<OfertaAulaResumoDTO> listar() {
        Usuario usuario = usuarioAutenticado.exigirClienteAtual(LockModeType.NONE);
        return itens.listarPorUsuario(usuario.getId());
    }

    @Transactional
    public OfertaAulaResumoDTO adicionar(Long idOferta) {
        Usuario usuario = usuarioAutenticado.exigirClienteAtual(LockModeType.PESSIMISTIC_WRITE);
        OfertaAula oferta = ofertas.findByIdOptional(idOferta).orElseThrow(this::ofertaInexistente);
        if (itens.existe(usuario.getId(), idOferta)) {
            throw ofertaDuplicada();
        }

        try {
            itens.persistAndFlush(new ItemListaDesejos(usuario, oferta));
        } catch (ConstraintViolationException e) {
            if ("23505".equals(e.getSQLState())) {
                throw ofertaDuplicada();
            }
            // O usuário permanece bloqueado. A oferta pode ter sido excluída após a consulta.
            if ("23503".equals(e.getSQLState())) {
                throw ofertaInexistente();
            }
            throw e;
        }
        return OfertaAulaResumoDTO.fromEntity(oferta);
    }

    @Transactional
    public void remover(Long idOferta) {
        Usuario usuario = usuarioAutenticado.exigirClienteAtual(LockModeType.PESSIMISTIC_WRITE);
        itens.remover(usuario.getId(), idOferta);
    }

    private RecursoNaoEncontrado ofertaInexistente() {
        return new RecursoNaoEncontrado("Oferta de aula não encontrada.");
    }

    private RegraNegocioException ofertaDuplicada() {
        return new RegraNegocioException("Esta oferta já está na lista de desejos.", Status.CONFLICT);
    }
}
