package com.bxjeunesimpact.api.security;

import com.bxjeunesimpact.api.exception.InvalidTokenException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Appelé par Spring Security quand une route protégée est appelée sans
 * authentification valide (pas de jeton, ou jeton refusé).
 *
 * Au lieu d'écrire la réponse ici, on transmet l'exception au
 * GlobalExceptionHandler : il renvoie un 401 au format ErrorResponse,
 * comme toutes les autres erreurs de l'API.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final HandlerExceptionResolver resolver;

    public RestAuthenticationEntryPoint(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) {
        // Si JwtAuthenticationFilter a refusé le jeton, on précise la raison.
        Object reason = request.getAttribute(JwtAuthenticationFilter.AUTH_ERROR_ATTRIBUTE);
        AuthenticationException exception = authException;
        if (InvalidTokenException.TOKEN_EXPIRED.equals(reason)) {
            exception = new InvalidTokenException(InvalidTokenException.TOKEN_EXPIRED,
                    "Session expirée, veuillez vous reconnecter");
        } else if (InvalidTokenException.INVALID_TOKEN.equals(reason)) {
            exception = new InvalidTokenException(InvalidTokenException.INVALID_TOKEN,
                    "Jeton d'authentification invalide");
        }
        resolver.resolveException(request, response, null, exception);
    }
}
