package com.meoul.activity

import java.time.Instant

data class NotificationResponse(
    val id: String,
    val kind: NotificationKind,
    val title: String,
    val body: String,
    val at: Instant,
    val read: Boolean,
    // 곡을 조회하는 Service가 생기면 그 응답 타입으로 바꾼다. 그 전까지는 늘 null이다.
    val track: Nothing?,
    val noteId: String?,
    val pinId: String?,
) {
    companion object {
        fun from(notification: Notification): NotificationResponse =
            NotificationResponse(
                id = notification.id.toString(),
                kind = notification.kind,
                title = notification.title,
                body = notification.body,
                at = notification.createdAt,
                read = notification.readAt != null,
                track = null,
                noteId = notification.noteReadId?.toString(),
                pinId = notification.pinId?.toString(),
            )
    }
}
