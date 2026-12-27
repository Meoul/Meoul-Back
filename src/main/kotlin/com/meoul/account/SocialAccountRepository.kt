package com.meoul.account

import org.springframework.data.jpa.repository.JpaRepository

interface SocialAccountRepository : JpaRepository<SocialAccount, Long> {
    fun findByProviderAndSubject(
        provider: SocialProvider,
        subject: String,
    ): SocialAccount?
}
