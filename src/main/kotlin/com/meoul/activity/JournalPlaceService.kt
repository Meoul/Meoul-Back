package com.meoul.activity

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional

// 놓기나 교환이 취소되면 지도 기록도 함께 취소되도록, 부르는 쪽의 트랜잭션 안에서만 저장한다.
@Service
class JournalPlaceService(
    private val journalPlaceRepository: JournalPlaceRepository,
) {
    @Transactional(propagation = Propagation.MANDATORY)
    fun recordPlaced(
        userId: Long,
        pinId: Long,
        trackId: Long,
        spotName: String,
        lat: Double,
        lng: Double,
    ) {
        journalPlaceRepository.insert(
            userId = userId,
            kind = "PLACED",
            pinId = pinId,
            trackId = trackId,
            spotName = spotName,
            lat = lat,
            lng = lng,
        )
    }

    @Transactional(propagation = Propagation.MANDATORY)
    fun recordFound(
        userId: Long,
        pinId: Long,
        trackId: Long,
        spotName: String,
        lat: Double,
        lng: Double,
    ) {
        journalPlaceRepository.insert(
            userId = userId,
            kind = "FOUND",
            pinId = pinId,
            trackId = trackId,
            spotName = spotName,
            lat = lat,
            lng = lng,
        )
    }
}
