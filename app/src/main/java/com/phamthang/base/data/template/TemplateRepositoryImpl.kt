package com.phamthang.base.data.template

import android.content.Context
import androidx.annotation.StringRes
import com.phamthang.base.R
import com.phamthang.base.domain.template.Template
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.domain.template.TemplateRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The effects that come with the app. Their pictures are in assets/templates. */
class TemplateRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : TemplateRepository {

    override suspend fun loadTemplates(kind: TemplateKind): Result<List<Template>> = Result.success(
        when (kind) {
            TemplateKind.HAND_TRACKING -> handTracking()
            TemplateKind.REVERSE_EFFECTS -> reverseEffects()
        }
    )

    private fun handTracking() = listOf(
        template("galaxy", R.string.template_galaxy),
        template("meadow", R.string.template_meadow),
        template("aurora", R.string.template_aurora),
        template("ocean", R.string.template_ocean),
        template("sakura", R.string.template_sakura),
        template("neon_city", R.string.template_neon_city),
        template("cloud_sea", R.string.template_cloud_sea),
        template("lanterns", R.string.template_lanterns),
        template("black_hole", R.string.template_black_hole),
        template("crystal_cave", R.string.template_crystal_cave)
    )

    private fun reverseEffects() = listOf(
        template("frost", R.string.template_frost),
        template("rain", R.string.template_rain),
        template("ink", R.string.template_ink),
        template("kaleidoscope", R.string.template_kaleidoscope),
        template("stained_glass", R.string.template_stained_glass),
        template("starry_oil", R.string.template_starry_oil),
        template("mandala", R.string.template_mandala),
        template("petal_storm", R.string.template_petal_storm),
        template("underwater", R.string.template_underwater),
        template("pearl_silk", R.string.template_pearl_silk)
    )

    private fun template(id: String, @StringRes name: Int) = Template(
        id = id,
        name = context.getString(name),
        thumbnail = "$PICTURES/$id.webp",
        preview = "$PICTURES/${id}_preview.webp"
    )

    private companion object {
        const val PICTURES = "file:///android_asset/templates"
    }
}
