package com.meoul.account

import com.meoul.global.security.CurrentUserId
import jakarta.validation.Valid
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/me")
class UserController(
    private val userService: UserService,
) {
    @GetMapping
    fun getMe(
        @CurrentUserId userId: Long,
    ): UserResponse = userService.getMe(userId)

    @PatchMapping
    fun update(
        @CurrentUserId userId: Long,
        @Valid @RequestBody request: UpdateMeRequest,
    ): UserResponse = userService.update(userId = userId, request = request)

    @PutMapping("/demographics")
    fun updateDemographics(
        @CurrentUserId userId: Long,
        @Valid @RequestBody request: UpdateDemographicsRequest,
    ): UserResponse = userService.updateDemographics(userId = userId, request = request)
}
