package com.meoul.account

import com.meoul.global.error.DomainException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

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
        val consent = Consent.agree(userId = userId, version = version, now = Instant.now())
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
