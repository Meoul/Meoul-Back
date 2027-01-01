package com.meoul.activity

import com.fasterxml.jackson.annotation.JsonValue

enum class JourneyState(
    @get:JsonValue
    val value: String,
) {
    STAYING("staying"),
    EXCHANGED("exchanged"),
    HANDED_OVER("handedOver"),
    RETURNED("returned"),
}
