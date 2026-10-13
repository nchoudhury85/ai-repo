package com.example.authservice.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.example.authservice.validation.MaxUtf8Bytes;
import lombok.Data;
import lombok.ToString;

@Data
public class RegisterRequest {

    @NotBlank
    @Email
    @Size(max = 254, message = "Email must be at most 254 characters")
    private String email;

    // Enforce reasonable minimums here; real strength checks (entropy, breach lists)
    // belong in a dedicated password-policy validator.
    @NotBlank
    @Size(min = 8, max = 128, message = "Password must be between 8 and 128 characters")
    @MaxUtf8Bytes(value = 72, message = "Password is too long (BCrypt limit is 72 bytes)")
    @ToString.Exclude // never let a password reach logs via toString()
    private String password;

    @NotBlank
    @Size(max = 100, message = "Name must be at most 100 characters")
    private String name;
}
