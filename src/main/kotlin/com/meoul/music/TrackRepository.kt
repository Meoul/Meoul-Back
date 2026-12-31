package com.meoul.music

import org.springframework.data.jpa.repository.JpaRepository

interface TrackRepository : JpaRepository<Track, Long> {
    fun findByIsrc(isrc: String): Track?
}
