package com.fitness.userservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RegisterRequest {
    private String firstName;
    private String lastName;
    @NotBlank
    private String keycloakId;
    @NotBlank(message = "Email is required")
    @Email(message = " Invalid email format")
    private String email;
}
