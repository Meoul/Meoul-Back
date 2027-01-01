package com.meoul.activity

import com.meoul.global.api.ListResponse
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.time.Duration
import java.time.Instant
import java.time.temporal.ChronoUnit

@Service
class NotificationService(
    private val notificationRepository: NotificationRepository,
) {
    // 교환이 취소되면 알림도 함께 취소되도록, 부르는 쪽의 트랜잭션 안에서만 저장한다.
    @Transactional(propagation = Propagation.MANDATORY)
    fun notify(
        userId: Long,
        content: NotificationContent,
    ) {
        // 보호 끝남만 예외로, 꺼 두면 알림함에도 남기지 않는다.
        if (content.kind == NotificationKind.PROTECTION_ENDED &&
            !notificationRepository.isProtectionEndedEnabled(userId)
        ) {
            return
        }
        notificationRepository.save(Notification.of(userId = userId, content = content, now = now()))
    }

    @Transactional(readOnly = true)
    fun inbox(userId: Long): ListResponse<NotificationResponse> = recent(userId)

    @Transactional
    fun markRead(
        userId: Long,
        notificationId: Long,
    ): ListResponse<NotificationResponse> {
        notificationRepository.markRead(id = notificationId, userId = userId, now = now())
        return recent(userId)
    }

    @Transactional
    fun markAllRead(userId: Long): ListResponse<NotificationResponse> {
        notificationRepository.markAllRead(userId = userId, now = now())
        return recent(userId)
    }

    private fun recent(userId: Long): ListResponse<NotificationResponse> =
        ListResponse(
            notificationRepository
                .findByUserIdAndCreatedAtAfterOrderByCreatedAtDescIdDesc(
                    userId = userId,
                    after = now().minus(RETENTION),
                ).map(NotificationResponse::from),
        )

    private fun now(): Instant = Instant.now().truncatedTo(ChronoUnit.MICROS)

    companion object {
        private val RETENTION = Duration.ofDays(30)
    }
}
