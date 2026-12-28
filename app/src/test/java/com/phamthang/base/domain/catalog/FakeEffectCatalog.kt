package com.phamthang.base.domain.catalog

import java.io.File
import java.io.IOException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.consumeAsFlow

/** A catalog that the test runs by hand. */
class FakeEffectCatalog(private val newest: List<CatalogEffect>?, saved: List<CatalogEffect>? = null) : EffectCatalog {

    override val effects = MutableStateFlow(saved)
    var isOnline = true
    private val downloads = mutableMapOf<String, Channel<Download>>()

    override suspend fun refresh(): Result<Unit> {
        if (!isOnline) return Result.failure(IOException())
        effects.value = newest
        return Result.success(Unit)
    }

    override fun download(effect: CatalogEffect): Flow<Download> =
        Channel<Download>(Channel.UNLIMITED).also { downloads[effect.code] = it }.consumeAsFlow()

    fun send(effect: CatalogEffect, download: Download) {
        downloads.getValue(effect.code).trySend(download)
    }

    fun finish(effect: CatalogEffect) = send(effect, Download.Ready(mapOf(FileType.MODEL to File(effect.code))))
}

fun catalogEffect(code: String, feature: Feature = Feature.EFFECT_CONTROL) = CatalogEffect(
    feature, code, mapOf("en" to code), "$code.webp", null, SceneLook(null, null), emptyList()
)
