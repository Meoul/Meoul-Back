package com.meoul.music

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id

@Entity
class ProviderMapping(
    val trackId: Long,
    @Column(length = 20, nullable = false)
    val provider: String,
    @Column(length = 100, nullable = false)
    val providerTrackId: String,
    @Column(length = 500)
    val previewUrl: String?,
    @Column(length = 500)
    val deepLink: String?,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0
}
