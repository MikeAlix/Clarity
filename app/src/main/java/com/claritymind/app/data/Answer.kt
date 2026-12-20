package com.claritymind.app.data

import java.util.UUID

data class Answer(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long,
    val sober: Boolean,
)
