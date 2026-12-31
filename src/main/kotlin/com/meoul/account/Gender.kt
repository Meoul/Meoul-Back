package com.meoul.account
import com.fasterxml.jackson.annotation.JsonProperty

enum class Gender {
    @JsonProperty("female")
    FEMALE,

    @JsonProperty("male")
    MALE,
}
