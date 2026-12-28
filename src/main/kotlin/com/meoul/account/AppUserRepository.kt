package com.meoul.account
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query

interface AppUserRepository : JpaRepository<AppUser, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from AppUser u where u.id = (select t.userId from RefreshToken t where t.tokenHash = :tokenHash)")
    fun findByRefreshTokenHashForUpdate(tokenHash: String): AppUser?
}
