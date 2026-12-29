package com.meoul.account

import org.springframework.data.jpa.repository.JpaRepository

interface ConsentRepository : JpaRepository<Consent, Long> {
    fun findByUserIdAndVersion(
        userId: Long,
        version: Int,
    ): Consent?

    fun findFirstByUserIdOrderByVersionDesc(userId: Long): Consent?
}
