package com.meoul.pocket

import com.fasterxml.jackson.annotation.JsonProperty

enum class WaitingReason {
    @JsonProperty("returned")
    RETURNED,

    @JsonProperty("membershipEnded")
    MEMBERSHIP_ENDED,
}
