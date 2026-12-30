package com.meoul.account

import jakarta.persistence.Entity
import jakarta.persistence.Id
import java.time.Instant

@Entity
class SuspendedIdentity(
    @Id
    val subjectHash: String,
    val bannedUntil: Instant,
)
