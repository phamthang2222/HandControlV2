package com.phamthang.base.domain.template

interface TemplateRepository {

    suspend fun loadTemplates(kind: TemplateKind): Result<List<Template>>
}
