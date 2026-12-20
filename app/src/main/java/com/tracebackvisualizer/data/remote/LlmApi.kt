package com.tracebackvisualizer.data.remote

import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/**
 * Minimal OpenAI-compatible chat-completions endpoint. We keep the interface
 * this small so a user can point it at another compatible provider if desired.
 */
interface LlmApi {
    @POST("chat/completions")
    suspend fun complete(
        @Header("Authorization") authorization: String,
        @Body body: RequestBody,
    ): ResponseBody
}
