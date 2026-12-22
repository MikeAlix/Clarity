package com.claritymind.app.data

import java.util.UUID

data class CheckIn(
    val id: String = UUID.randomUUID().toString(),
    val habitId: String,
    val timestamp: Long,
    val yes: Boolean,
)
