package com.meoul.account

import com.meoul.global.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant
import java.time.temporal.ChronoUnit

@Service
class ConsentService(
    private val appUserRepository: AppUserRepository,
    private val consentRepository: ConsentRepository,
) {
    @Transactional
    fun agree(
        userId: Long,
        version: Int,
    ): ConsentResponse {
        // DB는 마이크로초까지만 저장하므로, 첫 응답과 이후 조회의 시각이 같도록 미리 자른다.
        val now = Instant.now().truncatedTo(ChronoUnit.MICROS)
        val consent = Consent.agree(userId = userId, version = version, now = now)
        // 같은 동의가 동시에 와도 한 번만 저장되게 회원 행을 먼저 잠근다.
        appUserRepository.findActiveByIdForUpdate(userId) ?: throw DomainException.Unauthorized()
        val saved =
            consentRepository.findByUserIdAndVersion(userId = userId, version = version)
                ?: consentRepository.save(consent)
        return ConsentResponse.from(saved)
    }

    @Transactional(readOnly = true)
    fun latest(userId: Long): ConsentResponse? =
        consentRepository.findFirstByUserIdOrderByVersionDesc(userId)?.let(ConsentResponse::from)
}
