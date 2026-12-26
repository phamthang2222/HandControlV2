package com.phamthang.base.domain.hand

interface DiagnosticLogger {
    fun info(tag: String, message: String)
    fun error(tag: String, message: String, cause: Throwable)
}
