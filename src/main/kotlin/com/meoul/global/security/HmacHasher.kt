package com.meoul.global.security

import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.stereotype.Component
import java.util.HexFormat
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

// 회원번호처럼 짧은 값은 그냥 해시하면 대입해서 되돌릴 수 있어 서버 비밀값을 섞는다.
@Component
@EnableConfigurationProperties(HandleProperties::class)
class HmacHasher(
    properties: HandleProperties,
) {
    private val key = SecretKeySpec(properties.secret.toByteArray(), ALGORITHM)

    fun hash(value: String): String {
        val mac = Mac.getInstance(ALGORITHM).apply { init(key) }
        return HexFormat.of().formatHex(mac.doFinal(value.toByteArray()))
    }

    companion object {
        private const val ALGORITHM = "HmacSHA256"
    }
}
