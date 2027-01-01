package com.meoul.activity

import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import java.time.Instant

@Entity
class Notification(
    val userId: Long,
    @Enumerated(EnumType.STRING)
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val trackId: Long?,
    val noteReadId: Long?,
    val pinId: Long?,
    val createdAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0
    var readAt: Instant? = null
        protected set

    companion object {
        fun of(
            userId: Long,
            content: NotificationContent,
            now: Instant,
        ): Notification =
            Notification(
                userId = userId,
                kind = content.kind,
                title = content.title,
                body = content.body,
                trackId = content.trackId,
                noteReadId = content.noteReadId,
                pinId = content.pinId,
                createdAt = now,
            )
    }
}
