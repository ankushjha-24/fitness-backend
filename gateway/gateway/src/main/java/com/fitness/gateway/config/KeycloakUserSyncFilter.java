package com.fitness.gateway.config;

import com.fitness.gateway.user.RegisterRequest;
import com.fitness.gateway.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

public class KeycloakUserSyncFilter implements WebFilter {
    private final UserService userService;

    public KeycloakUserSyncFilter(UserService userService) {
        this.userService = userService;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return ReactiveSecurityContextHolder.getContext()
                .map(context -> context.getAuthentication())
                .filter(JwtAuthenticationToken.class::isInstance)
                .cast(JwtAuthenticationToken.class)
                .flatMap(authentication -> synchronizeAndForward(exchange, chain, authentication)
                        .thenReturn(Boolean.TRUE))
                .defaultIfEmpty(Boolean.FALSE)
                .flatMap(authenticated -> authenticated
                        ? Mono.empty()
                        : chain.filter(withUserId(exchange, null)));
    }

    private Mono<Void> synchronizeAndForward(
            ServerWebExchange exchange,
            WebFilterChain chain,
            JwtAuthenticationToken authentication) {
        String keycloakId = authentication.getToken().getSubject();
        String email = authentication.getToken().getClaimAsString("email");
        if (keycloakId == null || keycloakId.isBlank() || email == null || email.isBlank()) {
            return Mono.error(new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Authenticated user is missing required identity claims"));
        }

        RegisterRequest registerRequest = new RegisterRequest();
        registerRequest.setKeycloakId(keycloakId);
        registerRequest.setEmail(email);
        registerRequest.setFirstName(authentication.getToken().getClaimAsString("given_name"));
        registerRequest.setLastName(authentication.getToken().getClaimAsString("family_name"));

        return userService.registerUser(registerRequest)
                .then(Mono.defer(() -> chain.filter(withUserId(exchange, keycloakId))));
    }

    private ServerWebExchange withUserId(ServerWebExchange exchange, String authenticatedUserId) {
        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove("X-User-ID");
                    if (authenticatedUserId != null) {
                        headers.set("X-User-ID", authenticatedUserId);
                    }
                })
                .build();
        return exchange.mutate().request(request).build();
    }
}