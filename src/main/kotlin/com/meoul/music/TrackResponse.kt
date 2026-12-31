package com.meoul.music

data class TrackResponse(
    val id: String,
    val title: String,
    val artist: String,
    val album: String?,
    val artworkUrl: String?,
    val durationMs: Int?,
    val previewUrl: String?,
    val appTrackIds: Map<String, String>,
)
