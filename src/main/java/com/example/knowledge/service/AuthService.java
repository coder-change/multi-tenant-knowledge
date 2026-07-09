package com.example.knowledge.service;

import com.example.knowledge.dto.LoginRequest;
import com.example.knowledge.dto.LoginResponse;
import com.example.knowledge.security.CustomUserDetails;
import com.example.knowledge.security.JwtUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final JwtUtil jwtUtil;

    @Value("${security.jwt.expiration-ms:86400000}")
    private long expirationMs;

    public LoginResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        CustomUserDetails userDetails = (CustomUserDetails) authentication.getPrincipal();

        String token = jwtUtil.generateToken(
                userDetails.getUserId(),
                userDetails.getUsername(),
                userDetails.getTenantId(),
                userDetails.getRoles()
        );

        log.info("用户登录成功: username={}, tenant={}", userDetails.getUsername(), userDetails.getTenantId());

        return LoginResponse.builder()
                .token(token)
                .tokenType("Bearer")
                .username(userDetails.getUsername())
                .tenantId(userDetails.getTenantId())
                .roles(userDetails.getRoles())
                .expiresInMs(expirationMs)
                .build();
    }
}
