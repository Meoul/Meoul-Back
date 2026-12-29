package com.meoul.account

import java.time.Instant

data class ConsentResponse(
    val version: Int,
    val agreedAt: Instant,
) {
    companion object {
        fun from(consent: Consent): ConsentResponse =
            ConsentResponse(
                version = consent.version,
                agreedAt = consent.agreedAt,
            )
    }
}
