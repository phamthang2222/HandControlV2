package com.phamthang.base.domain.hand

fun interface DiagnosticLogger {
    fun error(tag: String, message: String, cause: Throwable)
}
