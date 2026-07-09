package com.example.knowledge.dto;

import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
public class LoginResponse {
    private String token;
    private String tokenType;
    private String username;
    private String tenantId;
    private List<String> roles;
    private Long expiresInMs;
}
