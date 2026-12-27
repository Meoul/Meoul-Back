package com.meoul.account

import org.springframework.data.jpa.repository.JpaRepository

interface ConsentRepository : JpaRepository<Consent, Long>
