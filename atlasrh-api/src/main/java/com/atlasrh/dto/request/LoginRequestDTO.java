package com.atlasrh.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

// Pas de @ToString ni de record : le mot de passe ne doit jamais apparaître dans les logs
@Getter
@Setter
public class LoginRequestDTO {
    @NotBlank(message  = "L'email est obligatoire")
    @Email(message  = "Format d'email invalide")
    private String email;
    @NotBlank(message  = "Le mot de passe est obligatoire")
    @Size(max= 72, message = "Le mot de passe ne doit pas dépasser 72 caractères")
    private String password;
}
