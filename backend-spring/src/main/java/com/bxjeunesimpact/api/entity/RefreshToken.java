package com.bxjeunesimpact.api.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;

@Entity
@Table(name = "refresh_tokens")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Hash SHA-256 (hexadécimal) du refresh token, jamais la valeur en clair : voir RefreshTokenService
    @Column(nullable = false, unique = true)
    private String token;

    // V7 crée une colonne TIMESTAMP (sans fuseau). Par défaut, Hibernate associe Instant à
    // « timestamp with time zone » : on lui indique le vrai type de la colonne.
    @JdbcTypeCode(SqlTypes.TIMESTAMP)
    @Column(nullable = false)
    private Instant expiryDate;

    @OneToOne
    @JoinColumn(name = "user_id", referencedColumnName = "id")
    private User user;
}