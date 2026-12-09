package com.bxjeunesimpact.api.exception;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // --- 400 BAD REQUEST (Validation des DTOs) ---
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidationException(MethodArgumentNotValidException ex, HttpServletRequest request) {
        log.warn("Erreur de validation (400) sur {} : {}", request.getRequestURI(), ex.getMessage());

        List<ErrorResponse.FieldError> fieldErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> new ErrorResponse.FieldError(error.getField(), error.getDefaultMessage()))
                .collect(Collectors.toList());

        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                HttpStatus.BAD_REQUEST.value(),
                HttpStatus.BAD_REQUEST.getReasonPhrase(),
                "VALIDATION_FAILED",
                "Erreur de validation des données",
                request.getRequestURI(),
                fieldErrors
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

    // --- 400 BAD REQUEST (Corps JSON illisible ou mal formé) ---
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex, HttpServletRequest request) {
        log.warn("Corps de requête illisible (400) sur {}", request.getRequestURI());
        return buildResponse(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Le corps de la requête est illisible ou mal formé", request.getRequestURI());
    }

    // --- 400 BAD REQUEST (Paramètre manquant ou de mauvais type) ---
    @ExceptionHandler({MissingServletRequestParameterException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorResponse> handleInvalidParameterException(Exception ex, HttpServletRequest request) {
        log.warn("Paramètre invalide (400) sur {} : {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", "Paramètre de requête manquant ou invalide", request.getRequestURI());
    }

    // --- 404 NOT FOUND (Route inconnue) ---
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFoundException(NoResourceFoundException ex, HttpServletRequest request) {
        log.warn("Route inconnue (404) : {} {}", request.getMethod(), request.getRequestURI());
        return buildResponse(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", "Cette route n'existe pas", request.getRequestURI());
    }

    // --- 405 METHOD NOT ALLOWED (Méthode HTTP non permise sur cette route) ---
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupportedException(HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {
        log.warn("Méthode non permise (405) : {} {}", request.getMethod(), request.getRequestURI());
        ResponseEntity<ErrorResponse> response = buildResponse(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED",
                "La méthode " + request.getMethod() + " n'est pas permise sur cette route", request.getRequestURI());
        // L'en-tête Allow indique les méthodes acceptées (exigé par HTTP pour un 405)
        if (ex.getSupportedHttpMethods() != null) {
            return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                    .allow(ex.getSupportedHttpMethods().toArray(new HttpMethod[0]))
                    .body(response.getBody());
        }
        return response;
    }

    // --- 415 UNSUPPORTED MEDIA TYPE (Content-Type non accepté) ---
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaTypeNotSupportedException(HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        log.warn("Type de contenu non supporté (415) sur {} : {}", request.getRequestURI(), ex.getContentType());
        return buildResponse(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", "Type de contenu non supporté, utilisez application/json", request.getRequestURI());
    }

    // --- 409 CONFLICT (Contrainte de base de données violée) ---
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException(DataIntegrityViolationException ex, HttpServletRequest request) {
        // RGPD : on ne journalise que le nom de la contrainte. Le message SQL contient les
        // valeurs en conflit (par exemple un e-mail) : il n'est ni journalisé ni renvoyé au client.
        log.warn("Contrainte de données violée (409) sur {} : contrainte {}", request.getRequestURI(), constraintName(ex));
        return buildResponse(HttpStatus.CONFLICT, "DATA_CONFLICT", "Cette opération entre en conflit avec des données existantes", request.getRequestURI());
    }

    // --- 404 NOT FOUND (Entité introuvable) ---
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFoundException(ResourceNotFoundException ex, HttpServletRequest request) {
        log.warn("Ressource non trouvée (404) sur {} : {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", ex.getMessage(), request.getRequestURI());
    }

    // --- 409 CONFLICT (Règles métier, ex: transitions de statut interdites) ---
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalStateException(IllegalStateException ex, HttpServletRequest request) {
        log.warn("État illégal (409) sur {} : {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.CONFLICT, "ILLEGAL_STATE", ex.getMessage(), request.getRequestURI());
    }

    // --- 401 UNAUTHORIZED (Jeton expiré ou invalide : TOKEN_EXPIRED / INVALID_TOKEN) ---
    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidTokenException(InvalidTokenException ex, HttpServletRequest request) {
        log.warn("Jeton refusé (401, {}) sur {}", ex.getCode(), request.getRequestURI());
        return buildResponse(HttpStatus.UNAUTHORIZED, ex.getCode(), ex.getMessage(), request.getRequestURI());
    }

    // --- 401 UNAUTHORIZED (Non authentifié) ---
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException(AuthenticationException ex, HttpServletRequest request) {
        log.warn("Défaut d'authentification (401) sur {} : {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Authentification requise ou invalide", request.getRequestURI());
    }

    // --- 401 UNAUTHORIZED (Mauvais identifiants spécifiques) ---
    @ExceptionHandler(org.springframework.security.authentication.BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentialsException(org.springframework.security.authentication.BadCredentialsException ex, HttpServletRequest request) {
        log.warn("Échec de connexion (401) sur {} : {}", request.getRequestURI(), ex.getMessage());
        // En sécurité, on dit "Email ou mot de passe" pour ne pas confirmer aux hackers si l'email existe.
        return buildResponse(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS", "Email ou mot de passe incorrect", request.getRequestURI());
    }

    // --- 403 FORBIDDEN (Authentifié mais pas les bons droits) ---
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException(AccessDeniedException ex, HttpServletRequest request) {
        log.warn("Accès refusé (403) sur {} : {}", request.getRequestURI(), ex.getMessage());
        return buildResponse(HttpStatus.FORBIDDEN, "FORBIDDEN", "Vous n'avez pas les droits nécessaires pour effectuer cette action", request.getRequestURI());
    }

    // --- 500 INTERNAL SERVER ERROR (Erreur inattendue, Catch-all) ---
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleAllOtherExceptions(Exception ex, HttpServletRequest request) {
        // Pour les erreurs 500, on utilise log.error et on passe l'exception pour avoir la Stack Trace
        log.error("Erreur critique inattendue (500) sur {} : ", request.getRequestURI(), ex);
        return buildResponse(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_SERVER_ERROR", "Une erreur interne inattendue est survenue", request.getRequestURI());
    }

    // Cherche le nom de la contrainte violée (ex : users_email_key) dans la chaîne des causes,
    // sans jamais lire le message SQL qui contient les valeurs.
    static String constraintName(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && cve.getConstraintName() != null) {
                return cve.getConstraintName();
            }
        }
        return "inconnue";
    }

    // Méthode utilitaire pour factoriser la construction des réponses sans champs fieldErrors
    private ResponseEntity<ErrorResponse> buildResponse(HttpStatus status, String code, String message, String path) {
        ErrorResponse response = new ErrorResponse(
                LocalDateTime.now(),
                status.value(),
                status.getReasonPhrase(),
                code,
                message,
                path,
                null // pas de fieldErrors par défaut
        );
        return ResponseEntity.status(status).body(response);
    }
}