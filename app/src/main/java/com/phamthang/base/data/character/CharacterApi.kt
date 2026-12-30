package com.phamthang.base.data.character

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Streaming
import retrofit2.http.Url

interface CharacterApi {

    @GET("api/app93/characters")
    suspend fun loadLibrary(): CharacterAnswerDto

    @Streaming
    @GET
    suspend fun download(@Url url: String): ResponseBody
}
