package com.meoul.global.security
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Component
import java.time.Duration
import java.time.Instant

@Component
class AccessTokenIssuer(
    private val jwtEncoder: JwtEncoder,
) {
    // global은 account를 참조할 수 없어 역할을 문자열로 받는다.
    fun issue(
        userId: Long,
        role: String,
        now: Instant,
    ): String {
        val header = JwsHeader.with(MacAlgorithm.HS256).build()
        val claims =
            JwtClaimsSet
                .builder()
                .subject(userId.toString())
                .claim(ROLE_CLAIM, role)
                .issuedAt(now)
                .expiresAt(now.plus(TTL))
                .build()
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue
    }

    companion object {
        const val ROLE_CLAIM = "role"
        private val TTL = Duration.ofMinutes(30)
    }
}
