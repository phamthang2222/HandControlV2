package com.phamthang.base.data.network

import com.phamthang.base.domain.hand.DiagnosticLogger
import java.io.IOException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response

/**
 * Asks again when a request fails for a reason that often goes away by itself, such as a weak signal or a
 * server that is starting. Logs how every request went, under the tag `Api` in debug builds.
 *
 * @param waitMillis before the second try, and twice as long before the third
 */
class RetryInterceptor(
    private val logger: DiagnosticLogger,
    private val waitMillis: Long = 500
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val startedAt = System.nanoTime()
        for (attempt in 1 until ATTEMPTS) {
            val hasTime = { millisSince(startedAt) < MAX_MILLIS && !chain.call().isCanceled() }
            try {
                val response = ask(chain, request)
                if (request.method != "GET" || response.code !in BUSY || !hasTime()) return response
                response.close()
            } catch (e: IOException) {
                // Without a connection it is better to say so at once.
                if (request.method != "GET" || e is UnknownHostException || !hasTime()) throw e
            }
            Thread.sleep(waitMillis * attempt)
        }
        return ask(chain, request)
    }

    private fun ask(chain: Interceptor.Chain, request: Request): Response {
        val startedAt = System.nanoTime()
        val name = "${request.method} ${request.url.encodedPath}"
        try {
            return chain.proceed(request).also {
                logger.info(TAG, "$name: ${it.code} in ${millisSince(startedAt)} ms")
            }
        } catch (e: IOException) {
            logger.info(TAG, "$name: $e after ${millisSince(startedAt)} ms")
            throw e
        }
    }

    private fun millisSince(nanos: Long) = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - nanos)

    private companion object {
        const val TAG = "Api"
        const val ATTEMPTS = 3

        /** Someone who has waited this long should get an answer, even if it is a bad one. */
        const val MAX_MILLIS = 8_000L

        /** Bad gateway, service unavailable and gateway timeout. */
        val BUSY = 502..504
    }
}
