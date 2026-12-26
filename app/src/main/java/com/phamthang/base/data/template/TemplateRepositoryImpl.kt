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
        template("crystal_cave", R.string.template_crystal_cave),
        template("volcano", R.string.template_volcano),
        template("autumn_lake", R.string.template_autumn_lake),
        template("dunes", R.string.template_dunes),
        template("fireworks", R.string.template_fireworks),
        template("winter_village", R.string.template_winter_village),
        template("firefly_forest", R.string.template_firefly_forest),
        template("jellyfish", R.string.template_jellyfish),
        template("koi_pond", R.string.template_koi_pond),
        template("ringed_planet", R.string.template_ringed_planet),
        template("lighthouse", R.string.template_lighthouse)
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
        template("pearl_silk", R.string.template_pearl_silk),
        template("fire_ring", R.string.template_fire_ring),
        template("hologram", R.string.template_hologram),
        template("origami", R.string.template_origami),
        template("jungle", R.string.template_jungle),
        template("agate", R.string.template_agate),
        template("digital_rain", R.string.template_digital_rain),
        template("thunder", R.string.template_thunder),
        template("bubbles", R.string.template_bubbles),
        template("peacock", R.string.template_peacock),
        template("butterflies", R.string.template_butterflies)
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
