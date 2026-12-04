package br.unitins.dto;

import br.unitins.model.Usuario;

public record CadastroUsuarioResponseDTO(Long id, String nome, String email, Long idAluno) {
    public static CadastroUsuarioResponseDTO fromEntity(Usuario usuario) {
        return new CadastroUsuarioResponseDTO(usuario.getId(), usuario.getNome(), usuario.getEmail(),
                usuario.getAluno() == null ? null : usuario.getAluno().getId());
    }
}
