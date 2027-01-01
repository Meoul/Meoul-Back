package com.meoul.music

import com.meoul.TestcontainersConfiguration
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

@SpringBootTest(
    properties = ["meoul.api.base-url=https://api.example.test"],
)
@Import(TestcontainersConfiguration::class)
@Transactional
class TrackServiceTest(
    @Autowired private val trackService: TrackService,
    @Autowired private val trackRepository: TrackRepository,
    @Autowired private val providerMappingRepository: ProviderMappingRepository,
) {
    @Test
    fun `새로운 곡을 저장하면 곡과 매핑 정보가 함께 저장된다`() {
        val track = createTrack()

        val trackId =
            trackService.saveTrack(
                track = track,
                providerTrackId = "12345678",
                deepLink = null,
            )

        val savedTrack = trackRepository.findById(trackId).orElseThrow()
        val mappings = providerMappingRepository.findAllByTrackId(trackId)

        assertThat(savedTrack.title).isEqualTo("좋은 날")
        assertThat(savedTrack.artist).isEqualTo("아이유")
        assertThat(mappings).hasSize(1)
        assertThat(mappings.first().provider).isEqualTo("APPLE_MUSIC")
        assertThat(mappings.first().providerTrackId).isEqualTo("12345678")
    }

    @Test
    fun `동일한 외부 음원 ID로 저장하면 기존 곡 ID를 반환한다`() {
        val trackCount = trackRepository.count()
        val mappingCount = providerMappingRepository.count()

        val firstId =
            trackService.saveTrack(
                track = createTrack(isrc = null),
                providerTrackId = "12345678",
                deepLink = null,
            )

        val secondId =
            trackService.saveTrack(
                track = createTrack(isrc = null),
                providerTrackId = "12345678",
                deepLink = null,
            )

        assertThat(firstId).isEqualTo(secondId)
        assertThat(trackRepository.count()).isEqualTo(trackCount + 1)
        assertThat(providerMappingRepository.count()).isEqualTo(mappingCount + 1)
    }

    @Test
    fun `외부 음원 ID가 달라도 ISRC가 동일하면 기존 곡을 재사용한다`() {
        val trackCount = trackRepository.count()
        val mappingCount = providerMappingRepository.count()

        val firstId =
            trackService.saveTrack(
                track = createTrack(),
                providerTrackId = "12345678",
                deepLink = null,
            )

        val secondId =
            trackService.saveTrack(
                track = createTrack(),
                providerTrackId = "87654321",
                deepLink = null,
            )

        assertThat(firstId).isEqualTo(secondId)
        assertThat(trackRepository.count()).isEqualTo(trackCount + 1)
        assertThat(providerMappingRepository.count()).isEqualTo(mappingCount + 2)

        val mappings = providerMappingRepository.findAllByTrackId(firstId)

        assertThat(mappings.map { it.providerTrackId })
            .containsExactlyInAnyOrder("12345678", "87654321")
    }

    @Test
    fun `ISRC가 없고 외부 음원 ID가 다르면 별개의 곡으로 저장한다`() {
        val trackCount = trackRepository.count()
        val mappingCount = providerMappingRepository.count()

        val firstId =
            trackService.saveTrack(
                track = createTrack(isrc = null),
                providerTrackId = "12345678",
                deepLink = null,
            )

        val secondId =
            trackService.saveTrack(
                track = createTrack(isrc = null),
                providerTrackId = "87654321",
                deepLink = null,
            )

        assertThat(firstId).isNotEqualTo(secondId)
        assertThat(trackRepository.count()).isEqualTo(trackCount + 2)
        assertThat(providerMappingRepository.count()).isEqualTo(mappingCount + 2)
    }

    @Test
    fun `곡 ID로 조회하면 곡 정보를 DTO로 반환한다`() {
        val trackId =
            trackService.saveTrack(
                track = createTrack(),
                providerTrackId = "12345678",
                deepLink = null,
            )

        val response = requireNotNull(trackService.findTrackById(trackId))

        assertThat(response.id).isEqualTo(trackId.toString())
        assertThat(response.title).isEqualTo("좋은 날")
        assertThat(response.artist).isEqualTo("아이유")
        assertThat(response.album).isEqualTo("Real")
        assertThat(response.durationMs).isEqualTo(233000)
        assertThat(response.artworkUrl).isNull()
        assertThat(response.previewUrl).isNull()
        assertThat(response.appTrackIds)
            .containsExactlyEntriesOf(mapOf("appleMusic" to "12345678"))
    }

    @Test
    fun `존재하지 않는 곡 ID로 조회하면 null을 반환한다`() {
        val response = trackService.findTrackById(-1L)

        assertThat(response).isNull()
    }

    @Test
    fun `미리듣기 URL이 있으면 머울 서버의 미리듣기 URL을 반환한다`() {
        val trackId =
            trackService.saveTrack(
                track =
                    createTrack(
                        previewUrl = "https://example.com/preview.m4a",
                    ),
                providerTrackId = "12345678",
                deepLink = null,
            )

        val response = requireNotNull(trackService.findTrackById(trackId))

        assertThat(response.previewUrl)
            .isEqualTo("https://api.example.test/tracks/$trackId/preview")
    }

    @Test
    fun `여러 곡을 조회하면 요청한 순서대로 곡 정보를 반환한다`() {
        val firstId =
            trackService.saveTrack(
                track = createTrack(isrc = "KRABC2600001"),
                providerTrackId = "12345678",
                deepLink = null,
            )

        val secondId =
            trackService.saveTrack(
                track = createTrack(isrc = "KRABC2600002"),
                providerTrackId = "87654321",
                deepLink = null,
            )

        val responses =
            trackService.findTracksByIds(
                listOf(secondId, -1L, firstId),
            )

        assertThat(responses).hasSize(2)
        assertThat(responses.map { it.id })
            .containsExactly(secondId.toString(), firstId.toString())

        assertThat(responses[0].appTrackIds)
            .containsEntry("appleMusic", "87654321")

        assertThat(responses[1].appTrackIds)
            .containsEntry("appleMusic", "12345678")
    }

    @Test
    fun `빈 곡 ID 목록을 조회하면 빈 목록을 반환한다`() {
        val responses = trackService.findTracksByIds(emptyList())

        assertThat(responses).isEmpty()
    }

    private fun createTrack(
        isrc: String? = "KRABC2600001",
        previewUrl: String? = null,
    ): Track =
        Track(
            title = "좋은 날",
            artist = "아이유",
            album = "Real",
            artworkUrl = null,
            durationMs = 233000,
            isrc = isrc,
            previewUrl = previewUrl,
            createdAt = Instant.now(),
        )
}
