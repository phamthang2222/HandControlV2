package com.phamthang.base.data.catalog

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Streaming
import retrofit2.http.Url

interface CatalogApi {

    @GET("api/app93/effects")
    suspend fun loadEffects(): CatalogDto

    @Streaming
    @GET
    suspend fun download(@Url url: String): ResponseBody
}
