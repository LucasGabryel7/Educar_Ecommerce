package br.unitins.dto;

public record TokenResponseDTO(String token, String tipoToken, long expiresIn, UsuarioResponseDTO usuario) {
    @Override
    public String toString() {
        return "TokenResponseDTO[redigido]";
    }
}
