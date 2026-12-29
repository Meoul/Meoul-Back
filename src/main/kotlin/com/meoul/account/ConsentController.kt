package com.meoul.account

import com.meoul.global.security.CurrentUserId
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.Optional

@RestController
@RequestMapping("/consents")
class ConsentController(
    private val consentService: ConsentService,
) {
    @PostMapping
    fun agree(
        @CurrentUserId userId: Long,
        @Valid @RequestBody request: ConsentRequest,
    ): ConsentResponse = consentService.agree(userId = userId, version = request.version)

    // null을 그대로 반환하면 본문이 비어, JSON null이 나가게 Optional로 감싼다.
    @GetMapping("/latest")
    fun latest(
        @CurrentUserId userId: Long,
    ): Optional<ConsentResponse> = Optional.ofNullable(consentService.latest(userId))
}
