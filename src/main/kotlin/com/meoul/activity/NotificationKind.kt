package com.meoul.activity

import com.fasterxml.jackson.annotation.JsonValue
import jakarta.persistence.EnumeratedValue

// DB와 응답에 같은 값(value)을 쓴다. 근처 알림(nearby)은 기기가 띄우고 저장하지 않아 여기에 없다.
enum class NotificationKind(
    @field:EnumeratedValue
    @get:JsonValue
    val value: String,
) {
    TAKEN("taken"),
    CONTINUED("continued"),
    LISTENED("listened"),
    PROTECTION_ENDED("protectionEnded"),
    MILESTONE("milestone"),
    REPLIED("replied"),
    RETURNED("returned"),
    GIFTED("gifted"),
    WEEKLY_SUMMARY("weeklySummary"),
    FIRST_FOUND("firstFound"),
    REPORT_RECEIVED("reportReceived"),
}
