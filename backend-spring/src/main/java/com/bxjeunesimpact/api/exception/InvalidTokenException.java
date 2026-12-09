package com.bxjeunesimpact.api.exception;

import org.springframework.security.core.AuthenticationException;

/**
 * Jeton d'accès refusé par JwtAuthenticationFilter.
 *
 * Le code permet au frontend de savoir quoi faire :
 * - TOKEN_EXPIRED : le jeton a expiré, on peut tenter un rafraîchissement ;
 * - INVALID_TOKEN : le jeton est mal formé, falsifié ou l'utilisateur n'existe plus,
 *   il faut se reconnecter.
 */
public class InvalidTokenException extends AuthenticationException {

    public static final String TOKEN_EXPIRED = "TOKEN_EXPIRED";
    public static final String INVALID_TOKEN = "INVALID_TOKEN";

    private final String code;

    public InvalidTokenException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
