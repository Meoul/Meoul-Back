package com.meoul.account

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface SocialAccountRepository : JpaRepository<SocialAccount, Long> {
    fun findByProviderAndSubject(
        provider: SocialProvider,
        subject: String,
    ): SocialAccount?

    @Query("select 1 from pg_advisory_xact_lock(hashtext('social:' || :identityHash))", nativeQuery = true)
    fun lockIdentity(identityHash: String): Int
}
