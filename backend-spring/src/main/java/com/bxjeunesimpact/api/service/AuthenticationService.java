package com.bxjeunesimpact.api.service;

import com.bxjeunesimpact.api.dto.request.AuthenticationRequest;
import com.bxjeunesimpact.api.dto.request.UserCreateRequest;
import com.bxjeunesimpact.api.dto.response.AuthenticationResponse;
import com.bxjeunesimpact.api.dto.response.UserResponse;
import com.bxjeunesimpact.api.entity.RefreshToken;
import com.bxjeunesimpact.api.entity.User;
import com.bxjeunesimpact.api.entity.enums.Role;
import com.bxjeunesimpact.api.exception.ResourceNotFoundException;
import com.bxjeunesimpact.api.mapper.UserMapper;
import com.bxjeunesimpact.api.repository.RefreshTokenRepository;
import com.bxjeunesimpact.api.repository.UserRepository;
import com.bxjeunesimpact.api.security.JwtService;
import com.bxjeunesimpact.api.security.RefreshTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserMapper userMapper;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public AuthenticationResponse register(UserCreateRequest request) {
        // Vérification si l'email existe déjà
        if (userRepository.existsByEmail(request.email())) {
            throw new IllegalStateException("Cet email est déjà utilisé.");
        }

        // Création de l'utilisateur
        User user = new User();
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password())); // Hachage du mot de passe !
        user.setFirstName(request.firstName());
        user.setLastName(request.lastName());
        user.setRoles(Set.of(Role.YOUTH)); // Rôle par défaut
        user.setActive(true);

        user = userRepository.save(user);

        // Nouvel utilisateur : il n'a pas encore de refresh token à supprimer
        return issueTokens(user);
    }

    @Transactional
    public AuthenticationResponse authenticate(AuthenticationRequest request) {
        // 1. Spring Security s'occupe de vérifier email + mot de passe
        // S'ils sont faux, cela lance automatiquement une BadCredentialsException (401)
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password())
        );

        // 2. Si on arrive ici, les identifiants sont bons. On récupère l'utilisateur.
        var user = userRepository.findByEmail(request.email()).orElseThrow();

        // 3. On supprime l'ancien refresh token (s'il existe) AVANT d'en créer un nouveau :
        //    la contrainte unique sur user_id n'en permet qu'un par utilisateur.
        refreshTokenRepository.deleteByUserId(user.getId());

        // 4. Nouveaux jetons et réponse
        return issueTokens(user);
    }

    /**
     * Crée un jeton d'accès et un refresh token pour l'utilisateur, enregistre le
     * refresh token en base et prépare la réponse. Les durées viennent de
     * application.properties (via JwtService), jamais de valeurs écrites en dur.
     */
    private AuthenticationResponse issueTokens(User user) {
        var accessToken = jwtService.generateToken(user);
        // Refresh token opaque : le client reçoit la valeur en clair, la base n'en garde que le hash
        var refreshToken = refreshTokenService.generate();

        RefreshToken rt = new RefreshToken();
        rt.setToken(refreshTokenService.hash(refreshToken));
        rt.setExpiryDate(Instant.now().plusMillis(jwtService.getRefreshExpiration()));
        rt.setUser(user);
        refreshTokenRepository.save(rt);

        UserResponse userResponse = userMapper.toResponse(user);
        long expiresInSeconds = jwtService.getJwtExpiration() / 1000;

        return new AuthenticationResponse(userResponse, accessToken, refreshToken, expiresInSeconds);
    }
    @Transactional(readOnly = true)
    public UserResponse toUserResponse(User user) {
        Set<String> roleNames = user.getRoles().stream()
                .map(Enum::name)
                .collect(java.util.stream.Collectors.toSet());

        return new UserResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                roleNames,
                user.getGroup() != null ? user.getGroup().getId() : null,
                user.getGroup() != null ? user.getGroup().getName() : null,
                user.isActive()
        );
    }
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable"));
        return toUserResponse(user);
    }
}