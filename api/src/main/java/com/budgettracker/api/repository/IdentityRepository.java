package com.budgettracker.api.repository;

import com.budgettracker.api.entity.Identity;
import com.budgettracker.api.entity.IdentityProvider;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Repository for Identities
 */
public interface IdentityRepository extends JpaRepository<Identity, Long> {

    Optional<Identity> findByProviderAndProviderUserId(
            IdentityProvider provider,
            String providerUserId
    );

    Optional<Identity> findFirstByUser_Id(Long userId);

    /**
    * Finds all authentication identites belonging to a user.
    *
    * @param userId the user's ID
     * @return list of authentication identities
     */
     List<Identity> findAllByUser_Id(Long userId);
}