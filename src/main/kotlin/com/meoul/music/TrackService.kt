package com.meoul.music

import com.meoul.global.config.ApiProperties
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class TrackService(
    private val trackRepository: TrackRepository,
    private val providerMappingRepository: ProviderMappingRepository,
    private val apiProperties: ApiProperties,
) {
    @Transactional(readOnly = true)
    fun findTrackIdByProviderTrackId(providerTrackId: String): Long? =
        providerMappingRepository
            .findByProviderAndProviderTrackId(
                "APPLE_MUSIC",
                providerTrackId,
            )?.trackId

    @Transactional
    fun saveTrack(
        track: Track,
        providerTrackId: String,
        deepLink: String?,
    ): Long {
        val existingTrackId = findTrackIdByProviderTrackId(providerTrackId)

        if (existingTrackId != null) {
            return existingTrackId
        }

        val savedTrack = findOrSaveTrack(track)

        val providerMapping =
            ProviderMapping(
                trackId = savedTrack.id,
                provider = "APPLE_MUSIC",
                providerTrackId = providerTrackId,
                previewUrl = track.previewUrl,
                deepLink = deepLink,
            )

        providerMappingRepository.save(providerMapping)

        return savedTrack.id
    }

    private fun findOrSaveTrack(track: Track): Track {
        val existingTrack =
            track.isrc?.let {
                trackRepository.findByIsrc(it)
            }

        return existingTrack ?: trackRepository.save(track)
    }

    @Transactional(readOnly = true)
    fun findTrackById(trackId: Long): TrackResponse? {
        val track =
            trackRepository.findById(trackId).orElse(null)
                ?: return null

        val mappings = providerMappingRepository.findAllByTrackId(trackId)

        return toTrackResponse(track, mappings)
    }

    @Transactional(readOnly = true)
    fun findTracksByIds(trackIds: Collection<Long>): List<TrackResponse> {
        if (trackIds.isEmpty()) {
            return emptyList()
        }

        val tracks =
            trackRepository
                .findAllById(trackIds)
                .associateBy { it.id }

        val mappings =
            providerMappingRepository
                .findAllByTrackIdIn(trackIds)
                .groupBy { it.trackId }

        return trackIds.mapNotNull { trackId ->
            val track = tracks[trackId] ?: return@mapNotNull null

            toTrackResponse(track, mappings[trackId].orEmpty())
        }
    }

    private fun toTrackResponse(
        track: Track,
        mappings: List<ProviderMapping>,
    ): TrackResponse {
        val appleMusicId =
            mappings
                .filter { it.provider == "APPLE_MUSIC" }
                .minByOrNull { it.id }
                ?.providerTrackId

        val appTrackIds =
            if (appleMusicId != null) {
                mapOf("appleMusic" to appleMusicId)
            } else {
                emptyMap()
            }

        val previewUrl =
            if (track.previewUrl != null) {
                "${apiProperties.baseUrl.trimEnd('/')}/tracks/${track.id}/preview"
            } else {
                null
            }

        return TrackResponse(
            id = track.id.toString(),
            title = track.title,
            artist = track.artist,
            album = track.album,
            artworkUrl = track.artworkUrl,
            durationMs = track.durationMs,
            previewUrl = previewUrl,
            appTrackIds = appTrackIds,
        )
    }
}
