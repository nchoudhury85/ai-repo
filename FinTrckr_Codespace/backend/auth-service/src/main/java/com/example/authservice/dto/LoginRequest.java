package com.example.authservice.dto;

import jakarta.validation.constraints.Email;
import com.example.authservice.validation.MaxUtf8Bytes;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.ToString;

@Data
public class LoginRequest {

    @NotBlank
    @Email
    @Size(max = 254)
    private String email;

    // Same ceilings as registration: anything longer can never be a valid password, and this
    // stops a huge body being fed to BCrypt (CPU) on the unauthenticated login endpoint.
    @NotBlank
    @Size(max = 128)
    @MaxUtf8Bytes(72)
    @ToString.Exclude
    private String password;
}
