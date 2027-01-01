package com.meoul.account
import com.meoul.global.security.CurrentUserId
import io.swagger.v3.oas.annotations.security.SecurityRequirements
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/auth")
class AuthController(
    private val socialSignInService: SocialSignInService,
    private val tokenService: TokenService,
) {
    @SecurityRequirements
    @PostMapping("/social")
    fun signIn(
        @Valid @RequestBody request: SocialSignInRequest,
    ): SocialSignInResponse = socialSignInService.signIn(request)

    @SecurityRequirements
    @PostMapping("/refresh")
    fun refresh(
        @Valid @RequestBody request: RefreshTokenRequest,
    ): TokenResponse = tokenService.refresh(request.refreshToken)

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(
        @CurrentUserId userId: Long,
        @Valid @RequestBody request: RefreshTokenRequest,
    ) {
        tokenService.logout(userId = userId, refreshToken = request.refreshToken)
    }
}
