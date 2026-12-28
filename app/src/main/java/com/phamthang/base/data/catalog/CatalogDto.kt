package com.phamthang.base.data.catalog

import com.google.gson.annotations.SerializedName
import com.phamthang.base.domain.catalog.CatalogEffect
import com.phamthang.base.domain.catalog.CatalogFile
import com.phamthang.base.domain.catalog.Feature
import com.phamthang.base.domain.catalog.FileType
import com.phamthang.base.domain.catalog.SceneLook

/** What the server answers. Gson fills in null for whatever is missing. */
data class CatalogDto(
    @SerializedName("data") val effects: List<EffectDto?>? = null
)

data class EffectDto(
    @SerializedName("feature") val feature: String? = null,
    @SerializedName("code") val code: String? = null,
    @SerializedName("name") val names: Map<String, String?>? = null,
    @SerializedName("thumbnail_url") val thumbnailUrl: String? = null,
    @SerializedName("preview_url") val previewUrl: String? = null,
    @SerializedName("config") val config: ConfigDto? = null,
    @SerializedName("min_app_version") val minAppVersion: Int? = null,
    @SerializedName("files") val files: List<FileDto?>? = null
)

data class ConfigDto(
    @SerializedName("rim") val rim: List<Float?>? = null,
    @SerializedName("usesCamera") val usesCamera: Boolean? = null
)

data class FileDto(
    @SerializedName("type") val type: String? = null,
    @SerializedName("url") val url: String? = null,
    @SerializedName("size_bytes") val sizeBytes: Long? = null,
    @SerializedName("sha256") val sha256: String? = null
)

/** Leaves out the effects that need a newer app or that are broken, so that they do not take the others with them. */
fun CatalogDto.toEffects(appVersion: Int): List<CatalogEffect>? =
    effects?.filterNotNull()?.filter { (it.minAppVersion ?: 0) <= appVersion }?.mapNotNull(EffectDto::toEffect)

private fun EffectDto.toEffect(): CatalogEffect? {
    return CatalogEffect(
        feature = Feature.entries.find { it.name.lowercase() == feature } ?: return null,
        code = code ?: return null,
        names = names.orEmpty().mapNotNull { (language, name) -> name?.let { language to it } }.toMap(),
        thumbnail = thumbnailUrl ?: return null,
        preview = previewUrl,
        look = SceneLook(config?.rim?.filterNotNull()?.takeIf { it.size == COLORS }, config?.usesCamera),
        files = files.orEmpty().map { it?.toFile() ?: return null }
    )
}

private fun FileDto.toFile(): CatalogFile? {
    return CatalogFile(
        type = FileType.entries.find { it.name.lowercase() == type } ?: return null,
        url = url ?: return null,
        sizeBytes = sizeBytes ?: return null,
        // It becomes the name of a file, so it must not be anything else.
        sha256 = sha256?.lowercase()?.takeIf(SHA_256::matches) ?: return null
    )
}

private const val COLORS = 3
private val SHA_256 = Regex("[0-9a-f]{64}")
