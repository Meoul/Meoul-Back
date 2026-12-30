package com.meoul.account

import org.springframework.data.jpa.repository.JpaRepository

interface SuspendedIdentityRepository : JpaRepository<SuspendedIdentity, String>
