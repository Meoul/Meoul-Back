package com.meoul.activity

import com.meoul.global.api.ListResponse
import com.meoul.global.security.CurrentUserId
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/notifications")
class NotificationController(
    private val notificationService: NotificationService,
) {
    @GetMapping
    fun inbox(
        @CurrentUserId userId: Long,
    ): ListResponse<NotificationResponse> = notificationService.inbox(userId)

    @PostMapping("/{id}/read")
    fun markRead(
        @CurrentUserId userId: Long,
        @PathVariable id: Long,
    ): ListResponse<NotificationResponse> = notificationService.markRead(userId = userId, notificationId = id)

    @PostMapping("/read-all")
    fun markAllRead(
        @CurrentUserId userId: Long,
    ): ListResponse<NotificationResponse> = notificationService.markAllRead(userId)
}
