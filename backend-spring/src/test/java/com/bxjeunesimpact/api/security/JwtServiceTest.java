package com.bxjeunesimpact.api.security;

import com.bxjeunesimpact.api.entity.User;
import com.bxjeunesimpact.api.entity.enums.Role;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Date;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitaires de JwtService, sans Spring ni base de données.
 * La clé de signature est générée au hasard pour chaque test : aucun secret n'est écrit ici.
 */
class JwtServiceTest {

    private static final long ACCESS_EXPIRATION_MS = 86_400_000L;   // 1 jour
    private static final long REFRESH_EXPIRATION_MS = 604_800_000L; // 7 jours

    private JwtService jwtService;
    private String secretKey;
    private User user;

    @BeforeEach
    void setUp() {
        byte[] keyBytes = new byte[32];
        new SecureRandom().nextBytes(keyBytes);
        secretKey = Base64.getEncoder().encodeToString(keyBytes);

        jwtService = new JwtService();
        ReflectionTestUtils.setField(jwtService, "secretKey", secretKey);
        ReflectionTestUtils.setField(jwtService, "jwtExpiration", ACCESS_EXPIRATION_MS);
        ReflectionTestUtils.setField(jwtService, "refreshExpiration", REFRESH_EXPIRATION_MS);

        user = new User();
        user.setId(1L);
        user.setEmail("jeune.test@example.com");
        user.setRoles(Set.of(Role.YOUTH));
        user.setActive(true);
    }

    @Test
    void leJetonDAccesPorteLeTypeAccess() {
        String token = jwtService.generateToken(user);

        String type = jwtService.extractClaim(token, claims -> claims.get("token_type", String.class));

        assertThat(type).isEqualTo("access");
    }

    @Test
    void unJetonDAccesValideEstAccepte() {
        String token = jwtService.generateToken(user);

        assertThat(jwtService.isTokenValid(token, user)).isTrue();
    }

    @Test
    void unCompteDesactiveEstRefuseMemeAvecUnJetonValide() {
        String token = jwtService.generateToken(user);

        user.setActive(false);

        assertThat(jwtService.isTokenValid(token, user)).isFalse();
    }

    @Test
    void unJetonSansTypeAccessEstRefuse() {
        // Même clé, même utilisateur, pas expiré : seul le type manque (comme les anciens refresh tokens JWT)
        String tokenSansType = Jwts.builder()
                .setSubject(user.getEmail())
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + ACCESS_EXPIRATION_MS))
                .signWith(Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey)), SignatureAlgorithm.HS256)
                .compact();

        assertThat(jwtService.isTokenValid(tokenSansType, user)).isFalse();
    }

    @Test
    void unJetonDUnAutreUtilisateurEstRefuse() {
        String token = jwtService.generateToken(user);

        User autre = new User();
        autre.setEmail("autre.test@example.com");
        autre.setActive(true);

        assertThat(jwtService.isTokenValid(token, autre)).isFalse();
    }

    @Test
    void lesDureesViennentDeLaConfiguration() {
        assertThat(jwtService.getJwtExpiration()).isEqualTo(ACCESS_EXPIRATION_MS);
        assertThat(jwtService.getRefreshExpiration()).isEqualTo(REFRESH_EXPIRATION_MS);
    }
}
