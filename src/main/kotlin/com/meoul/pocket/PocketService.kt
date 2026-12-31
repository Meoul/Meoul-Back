package com.meoul.pocket

import com.meoul.account.UserService
import com.meoul.global.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

// 확인과 저장 사이에 다른 요청이 끼어들지 않게, 바꾸는 작업은 모두 잠금부터 잡는다.
@Service
class PocketService(
    private val pocketItemRepository: PocketItemRepository,
    private val userService: UserService,
) {
    @Transactional
    fun add(
        userId: Long,
        trackId: Long,
    ) {
        pocketItemRepository.lockPocket(userId)
        val capacity = userService.getPocketCapacity(userId)
        if (findItem(userId = userId, trackId = trackId) != null) throw DomainException.PocketDuplicate()
        if (pocketItemRepository.countByUserIdAndWaitingReasonIsNull(userId) >= capacity) {
            throw DomainException.PocketFull()
        }
        pocketItemRepository.save(PocketItem.fromSearch(userId = userId, trackId = trackId, now = Instant.now()))
    }

    @Transactional
    fun keepWaiting(
        userId: Long,
        trackId: Long,
        dropTrackId: Long,
    ) {
        pocketItemRepository.lockPocket(userId)
        val dropped = findItem(userId = userId, trackId = dropTrackId)
        if (dropped == null || dropped.isWaiting()) throw DomainException.BadRequest()
        val waiting = findItem(userId = userId, trackId = trackId) ?: throw DomainException.BadRequest()
        waiting.keep()
        pocketItemRepository.delete(dropped)
    }

    @Transactional
    fun releaseWaiting(
        userId: Long,
        trackId: Long,
    ) {
        pocketItemRepository.lockPocket(userId)
        findItem(userId = userId, trackId = trackId)
            ?.takeIf { it.isWaiting() }
            ?.let(pocketItemRepository::delete)
    }

    private fun findItem(
        userId: Long,
        trackId: Long,
    ): PocketItem? = pocketItemRepository.findByUserIdAndTrackId(userId = userId, trackId = trackId)
}
