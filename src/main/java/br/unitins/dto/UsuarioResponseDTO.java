package br.unitins.dto;

import br.unitins.model.PerfilUsuario;
import br.unitins.model.Usuario;

public record UsuarioResponseDTO(Long id, String nome, String email, PerfilUsuario perfil,
        boolean ativo, Long idAluno) {

    public static UsuarioResponseDTO fromEntity(Usuario usuario) {
        return new UsuarioResponseDTO(usuario.getId(), usuario.getNome(), usuario.getEmail(),
                usuario.getPerfil(), usuario.isAtivo(),
                usuario.getAluno() == null ? null : usuario.getAluno().getId());
    }
}
