package com.phamthang.base.data.placeholder

import com.phamthang.base.domain.template.Template
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.domain.template.TemplateRepository
import javax.inject.Inject

/**
 * Stands in until Hand Tracking and Reverse Effects have effects of their own.
 *
 * To replace it, write another [TemplateRepository] and bind that one in RepositoryModule. The
 * pictures can be web addresses too.
 */
class PlaceholderTemplateRepository @Inject constructor() : TemplateRepository {

    override suspend fun loadTemplates(kind: TemplateKind): Result<List<Template>> {
        val preview = when (kind) {
            TemplateKind.HAND_TRACKING -> "preview_hand_tracking"
            TemplateKind.REVERSE_EFFECTS -> "preview_reverse"
        }
        return Result.success(
            List(COUNT) { index ->
                Template(
                    id = "${kind.name}_$index",
                    name = "Name filter ${index + 1}",
                    thumbnail = placeholderAsset("template"),
                    preview = placeholderAsset(preview)
                )
            }
        )
    }

    private companion object {
        const val COUNT = 10
    }
}
