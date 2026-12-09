package com.bxjeunesimpact.api.repository;

import com.bxjeunesimpact.api.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    // Attention : passer le hash du jeton (RefreshTokenService.hash), pas la valeur en clair
    Optional<RefreshToken> findByToken(String token);
    
    // Requête explicite : le DELETE part tout de suite en base, avant l'INSERT du
    // nouveau jeton. Une méthode dérivée laisserait Hibernate faire l'INSERT d'abord,
    // ce qui viole la contrainte unique sur user_id.
    @Modifying
    @Query("delete from RefreshToken rt where rt.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}