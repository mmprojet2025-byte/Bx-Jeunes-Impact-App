package com.bxjeunesimpact.api.exception;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vérifie que le 409 ne fait fuiter aucune donnée personnelle, ni dans la réponse
 * ni dans le journal du serveur (RGPD, point M16 de l'audit).
 */
class GlobalExceptionHandlerTest {

    // Adresse fictive qui joue le rôle de la donnée personnelle contenue dans le message SQL
    private static final String EMAIL = "jeune.test@example.com";
    private static final String MESSAGE_SQL =
            "ERROR: duplicate key value violates unique constraint \"users_email_key\" "
                    + "Detail: Key (email)=(" + EMAIL + ") already exists.";

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/register");

    private Logger logger;
    private ListAppender<ILoggingEvent> logs;

    @BeforeEach
    void captureLogs() {
        logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        logs = new ListAppender<>();
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void stopCapture() {
        logger.detachAppender(logs);
    }

    private String toutLeJournal() {
        StringBuilder sb = new StringBuilder();
        logs.list.forEach(e -> sb.append(e.getFormattedMessage()).append('\n'));
        return sb.toString();
    }

    @Test
    void le409NeJournaliseQueLeNomDeLaContrainte() {
        var cause = new ConstraintViolationException(MESSAGE_SQL, new SQLException(MESSAGE_SQL), "users_email_key");
        var ex = new DataIntegrityViolationException(MESSAGE_SQL, cause);

        ResponseEntity<ErrorResponse> response = handler.handleDataIntegrityViolationException(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody().code()).isEqualTo("DATA_CONFLICT");
        assertThat(response.getBody().message()).doesNotContain(EMAIL);

        assertThat(toutLeJournal()).contains("users_email_key");
        assertThat(toutLeJournal()).doesNotContain(EMAIL);
    }

    @Test
    void sansNomDeContrainteLeJournalIndiqueInconnue() {
        var ex = new DataIntegrityViolationException(MESSAGE_SQL, new SQLException(MESSAGE_SQL));

        handler.handleDataIntegrityViolationException(ex, request);

        assertThat(toutLeJournal()).contains("inconnue");
        assertThat(toutLeJournal()).doesNotContain(EMAIL);
    }
}
