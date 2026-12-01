package com.project.ecommerce.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

/** Turns on @PreAuthorize / @PostAuthorize support. (Enabled only here, not in SecurityConfig.) */
@Configuration
@EnableMethodSecurity
public class MethodSecurityConfig {
}
