package com.example.authservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Data
public class VerifyEmailRequest {
    @NotBlank
    @Size(max = 128)
    @ToString.Exclude
    private String token;
}
