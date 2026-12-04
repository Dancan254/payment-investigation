package com.atlasassist.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class TenantAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final Map<String, TenantId> tenantsByToken;

    public TenantAuthenticationFilter(SecurityProperties properties) {
        Map<String, TenantId> tenants = new HashMap<>();
        properties.tenants().forEach(tenant -> {
            if (tenants.putIfAbsent(tenant.token(), tenant.id()) != null) {
                throw new IllegalArgumentException("Tenant bearer tokens must be unique");
            }
        });
        this.tenantsByToken = Map.copyOf(tenants);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization != null && authorization.startsWith(BEARER_PREFIX)) {
            String token = authorization.substring(BEARER_PREFIX.length());
            tenantsByToken.entrySet().stream()
                    .filter(entry -> MessageDigest.isEqual(
                            token.getBytes(StandardCharsets.UTF_8),
                            entry.getKey().getBytes(StandardCharsets.UTF_8)))
                    .findFirst()
                    .ifPresent(entry -> authenticate(entry.getValue()));
        }
        filterChain.doFilter(request, response);
    }

    private static void authenticate(TenantId tenantId) {
        var authentication = new UsernamePasswordAuthenticationToken(
                tenantId,
                null,
                List.of(new SimpleGrantedAuthority("ROLE_AGENT")));
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}
