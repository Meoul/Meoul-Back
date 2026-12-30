package com.meoul.global.web

import com.github.benmanes.caffeine.cache.Caffeine
import com.meoul.global.error.DomainException
import io.github.bucket4j.Bucket
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.web.servlet.HandlerInterceptor
import java.time.Duration

class RateLimitInterceptor(
    private val requestsPerMinute: Long,
) : HandlerInterceptor {
    private val buckets =
        Caffeine
            .newBuilder()
            .expireAfterAccess(WINDOW)
            .maximumSize(MAX_CLIENTS)
            .build<String, Bucket> { newBucket() }

    override fun preHandle(
        request: HttpServletRequest,
        response: HttpServletResponse,
        handler: Any,
    ): Boolean {
        if (!buckets.get(request.remoteAddr).tryConsume(1)) {
            throw DomainException.TooManyRequests()
        }
        return true
    }

    private fun newBucket(): Bucket =
        Bucket
            .builder()
            .addLimit {
                it.capacity(requestsPerMinute).refillIntervally(requestsPerMinute, WINDOW)
            }.build()

    companion object {
        private val WINDOW = Duration.ofMinutes(1)
        private const val MAX_CLIENTS = 10_000L
    }
}
