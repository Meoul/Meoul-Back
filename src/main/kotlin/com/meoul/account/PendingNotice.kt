package com.meoul.account
import com.fasterxml.jackson.annotation.JsonProperty

enum class PendingNotice {
    @JsonProperty("warned")
    WARNED,

    @JsonProperty("banned")
    BANNED,

    @JsonProperty("falseReported")
    FALSE_REPORTED,
}
