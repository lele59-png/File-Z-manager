package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object GitHubClient {

    private const val BASE_URL = "https://api.github.com/"

    val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun createService(tokenProvider: () -> String?): GitHubApiService {
        val authInterceptor = Interceptor { chain ->
            val token = tokenProvider()?.trim().orEmpty()
            val requestBuilder = chain.request().newBuilder()
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "FileZManager-Android/1.0")
            if (token.isNotEmpty()) {
                requestBuilder.header("Authorization", "Bearer $token")
            }
            chain.proceed(requestBuilder.build())
        }

        val okHttp = OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(180, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(GitHubApiService::class.java)
    }

    fun parseErrorMessage(response: Response<*>): String {
        val raw = runCatching { response.errorBody()?.string() }.getOrNull().orEmpty()
        val parsed = runCatching {
            moshi.adapter(GitHubErrorBody::class.java).fromJson(raw)?.message
        }.getOrNull()
        val base = parsed?.takeIf { it.isNotBlank() } ?: raw.take(180).ifBlank { response.message() }
        return when (response.code()) {
            401 -> "Token tidak sah atau telah tamat tempoh ($base)."
            403 -> "Akses ditolak (HTTP 403). Pastikan token mempunyai skop 'repo'. ($base)"
            404 -> "Repositori atau branch tidak dijumpai (HTTP 404). ($base)"
            409 -> "Konflik atau repositori kosong (HTTP 409). ($base)"
            422 -> "Data tidak diterima oleh GitHub (HTTP 422): $base"
            else -> "Ralat GitHub HTTP ${response.code()}: $base"
        }
    }
}
