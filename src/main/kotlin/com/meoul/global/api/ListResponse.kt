package com.meoul.global.api

data class ListResponse<T>(
    val items: List<T>,
    val next: String? = null,
)
