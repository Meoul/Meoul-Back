package com.meoul.music

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.Instant

@Entity
class Track(
    @Column(length = 300, nullable = false)
    val title: String,
    @Column(length = 300, nullable = false)
    val artist: String,
    @Column(length = 300)
    val album: String?,
    @Column(length = 500)
    val artworkUrl: String?,
    val durationMs: Int?,
    @Column(length = 12, unique = true)
    val isrc: String?,
    @Column(length = 500)
    val previewUrl: String?,
    val createdAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0
}
