package com.meoul.account

import com.meoul.global.error.DomainException
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Year
import java.time.ZoneId

@Service
class UserService(
    private val appUserRepository: AppUserRepository,
) {
    @Transactional
    fun getMe(userId: Long): UserResponse {
        val user = findUser(userId)
        return UserResponse.of(user, notice = user.takeNotice())
    }

    @Transactional(readOnly = true)
    fun getTimeZone(userId: Long): ZoneId =
        appUserRepository
            .findByIdOrNull(userId)
            ?.takeIf { it.withdrawnAt == null }
            ?.let { ZoneId.of(it.timeZone) }
            ?: throw DomainException.Unauthorized()

    @Transactional(readOnly = true)
    fun requireActive(userId: Long) {
        val user = appUserRepository.findByIdOrNull(userId)
        if (user == null || user.withdrawnAt != null) throw DomainException.Unauthorized()
    }

    @Transactional
    fun update(
        userId: Long,
        request: UpdateMeRequest,
    ): UserResponse {
        val user = findUser(userId)
        request.nickname?.let(user::changeNickname)
        request.musicApp?.let(user::changeMusicApp)
        return responseWithoutNotice(user)
    }

    @Transactional
    fun updateDemographics(
        userId: Long,
        request: UpdateDemographicsRequest,
    ): UserResponse {
        val user = findUser(userId)
        user.changeDemographics(
            birthYear = request.birthYear,
            gender = request.gender,
            currentYear = Year.now(KOREA).value,
        )
        return responseWithoutNotice(user)
    }

    private fun findUser(userId: Long): AppUser =
        appUserRepository.findActiveByIdForUpdate(userId) ?: throw
            DomainException.Unauthorized()

    // 조치 모달은 접속할 때 띄우므로, 수정 응답에서는 꺼내지 않고 다음 조회까지 남긴다.
    private fun responseWithoutNotice(user: AppUser): UserResponse = UserResponse.of(user, notice = null)

    companion object {
        private val KOREA = ZoneId.of("Asia/Seoul")
    }
}
