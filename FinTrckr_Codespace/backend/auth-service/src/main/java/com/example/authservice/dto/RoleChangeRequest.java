package com.example.authservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class RoleChangeRequest {
    @NotBlank
    @Pattern(regexp = "ROLE_(USER|ADMIN)", message = "role must be ROLE_USER or ROLE_ADMIN")
    private String role;
}
