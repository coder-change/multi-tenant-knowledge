package com.example.knowledge.config;

import com.example.knowledge.security.JwtAuthenticationFilter;
import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                                                       // 放行异步 dispatch（SSE SseEmitter 需要）
                                                       .dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
                                                       // 公开接口：登录、健康检查
                                                       .requestMatchers("/api/public/**", "/actuator/health").permitAll()
                                                       // 平台运营接口：仅平台管理员
                                                       .requestMatchers("/api/admin/**").hasRole("PLATFORM_ADMIN")
                                                       // 文档管理：ADMIN / EDITOR 可上传，ADMIN 可删除
                                                       .requestMatchers(org.springframework.http.HttpMethod.POST, "/api/v1/documents").hasAnyRole("ADMIN", "EDITOR")
                                                       .requestMatchers(org.springframework.http.HttpMethod.DELETE, "/api/v1/documents/**").hasRole("ADMIN")
                                                       // 问答、查询：登录即可
                                                       .requestMatchers("/api/v1/documents/**", "/api/v1/chat/**").authenticated()
                                                       .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        
        return http.build();
    }
    
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
    
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
