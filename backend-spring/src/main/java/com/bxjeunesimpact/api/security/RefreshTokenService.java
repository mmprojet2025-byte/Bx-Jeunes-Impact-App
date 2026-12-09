package com.bxjeunesimpact.api.security;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Refresh tokens opaques.
 *
 * Un refresh token n'est plus un JWT : c'est une valeur aléatoire sans aucune
 * information dedans. Elle ne peut donc jamais servir de jeton d'accès.
 *
 * La valeur en clair est donnée une seule fois au client. La base ne garde que
 * son hash SHA-256 : si la table refresh_tokens fuitait, les jetons qu'elle
 * contient seraient inutilisables.
 */
@Service
public class RefreshTokenService {

    /** 32 octets = 256 bits d'aléa. */
    private static final int TOKEN_BYTES = 32;

    private final SecureRandom secureRandom = new SecureRandom();

    /** Nouvelle valeur aléatoire, en Base64 URL sans « = » (43 caractères). */
    public String generate() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Hash SHA-256 en hexadécimal (64 caractères) : c'est ce qui est stocké en base. */
    public String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 est toujours présent dans Java : ce cas ne doit jamais arriver
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
