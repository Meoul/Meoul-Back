package com.meoul.music

import org.springframework.data.jpa.repository.JpaRepository

interface ProviderMappingRepository : JpaRepository<ProviderMapping, Long> {
    fun findByProviderAndProviderTrackId(
        provider: String,
        providerTrackId: String,
    ): ProviderMapping?

    fun findAllByTrackId(trackId: Long): List<ProviderMapping>

    fun findAllByTrackIdIn(trackIds: Collection<Long>): List<ProviderMapping>
}
