package com.meoul.account
import com.fasterxml.jackson.annotation.JsonProperty

enum class MusicApp {
    @JsonProperty("spotify")
    SPOTIFY,

    @JsonProperty("youtubeMusic")
    YOUTUBE_MUSIC,

    @JsonProperty("appleMusic")
    APPLE_MUSIC,
}
