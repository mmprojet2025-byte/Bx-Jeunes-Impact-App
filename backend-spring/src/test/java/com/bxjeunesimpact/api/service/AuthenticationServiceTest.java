package com.bxjeunesimpact.api.service;

import com.bxjeunesimpact.api.dto.request.AuthenticationRequest;
import com.bxjeunesimpact.api.dto.response.AuthenticationResponse;
import com.bxjeunesimpact.api.dto.response.UserResponse;
import com.bxjeunesimpact.api.entity.RefreshToken;
import com.bxjeunesimpact.api.entity.User;
import com.bxjeunesimpact.api.entity.enums.Role;
import com.bxjeunesimpact.api.mapper.UserMapper;
import com.bxjeunesimpact.api.repository.RefreshTokenRepository;
import com.bxjeunesimpact.api.repository.UserRepository;
import com.bxjeunesimpact.api.security.JwtService;
import com.bxjeunesimpact.api.security.RefreshTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de la connexion (AuthenticationService.authenticate), avec des mocks :
 * ni Spring ni base de données.
 */
@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    private static final long ACCESS_EXPIRATION_MS = 86_400_000L;   // 1 jour
    private static final long REFRESH_EXPIRATION_MS = 604_800_000L; // 7 jours

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtService jwtService;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private UserMapper userMapper;

    // Vrai service : on veut vérifier le vrai hachage
    private final RefreshTokenService refreshTokenService = new RefreshTokenService();

    private AuthenticationService authenticationService;
    private User user;

    @BeforeEach
    void setUp() {
        authenticationService = new AuthenticationService(userRepository, passwordEncoder, jwtService,
                authenticationManager, refreshTokenRepository, userMapper, refreshTokenService);

        user = new User();
        user.setId(1L);
        user.setEmail("jeune.test@example.com");
        user.setRoles(Set.of(Role.YOUTH));
        user.setActive(true);

        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("jeton-acces");
        when(jwtService.getJwtExpiration()).thenReturn(ACCESS_EXPIRATION_MS);
        when(jwtService.getRefreshExpiration()).thenReturn(REFRESH_EXPIRATION_MS);
        when(userMapper.toResponse(user)).thenReturn(
                new UserResponse(1L, user.getEmail(), "Test", "Jeune", Set.of("YOUTH"), null, null, true));
    }

    private AuthenticationResponse seConnecter() {
        return authenticationService.authenticate(new AuthenticationRequest(user.getEmail(), "Motdepasse1"));
    }

    @Test
    void expiresInEstCalculeDepuisLaConfiguration() {
        AuthenticationResponse response = seConnecter();

        assertThat(response.expiresIn()).isEqualTo(86_400L);
    }

    @Test
    void leRefreshTokenEstOpaqueEtStockeHache() {
        AuthenticationResponse response = seConnecter();

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());
        String stocke = saved.getValue().getToken();

        // Le client reçoit une valeur opaque, pas un JWT
        assertThat(response.refreshToken()).doesNotContain(".");
        // La base ne reçoit jamais la valeur en clair, seulement son hash SHA-256
        assertThat(stocke).isNotEqualTo(response.refreshToken());
        assertThat(stocke).isEqualTo(refreshTokenService.hash(response.refreshToken()));
        assertThat(stocke).hasSize(64);
    }

    @Test
    void lExpirationDuRefreshTokenVientDeLaConfiguration() {
        seConnecter();

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).save(saved.capture());

        Instant attendu = Instant.now().plusMillis(REFRESH_EXPIRATION_MS);
        assertThat(saved.getValue().getExpiryDate()).isCloseTo(attendu, within(Duration.ofSeconds(5)));
    }

    @Test
    void lAncienRefreshTokenEstSupprimeAvantLEnregistrementDuNouveau() {
        // Non-régression de la PR #70 : l'inverse viole la contrainte unique sur user_id
        seConnecter();

        InOrder ordre = inOrder(refreshTokenRepository);
        ordre.verify(refreshTokenRepository).deleteByUserId(1L);
        ordre.verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void deuxConnexionsDonnentDeuxRefreshTokensDifferents() {
        String premier = seConnecter().refreshToken();
        String second = seConnecter().refreshToken();

        assertThat(premier).isNotEqualTo(second);
    }
}
