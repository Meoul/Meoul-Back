package com.meoul.activity

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.time.Instant

interface NotificationRepository : JpaRepository<Notification, Long> {
    fun findByUserIdAndCreatedAtAfterOrderByCreatedAtDescIdDesc(
        userId: Long,
        after: Instant,
    ): List<Notification>

    // userId를 함께 봐서 남의 알림은 바뀌지 않는다.
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Notification n set n.readAt = :now where n.id = :id and n.userId = :userId and n.readAt is null")
    fun markRead(
        id: Long,
        userId: Long,
        now: Instant,
    ): Int

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Notification n set n.readAt = :now where n.userId = :userId and n.readAt is null")
    fun markAllRead(
        userId: Long,
        now: Instant,
    ): Int

    // 설정 행이 없으면 기본값(꺼짐)이다.
    @Query(
        value = """
            select exists(
                select 1 from notification_setting
                where user_id = :userId and 'protectionEnded' <> all(disabled_kinds)
            )
        """,
        nativeQuery = true,
    )
    fun isProtectionEndedEnabled(userId: Long): Boolean
}
