package com.example.data

import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class RenderHealthResponse(
    val status: String = "ok",
    val service: String = "forgebench-render-worker",
    val runtime: String = "",
    val uptimeSeconds: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class RenderInspectRequest(
    val sessionId: String,
    val targetName: String,
    val targetFormat: String,
    val targetSha256: String,
    val targetSizeBytes: Long,
    val magicHex: String,
    val shannonEntropy: Double
)

@JsonClass(generateAdapter = true)
data class RenderInspectResponse(
    val ok: Boolean = true,
    val workerId: String = "",
    val verifiedDigest: String = "",
    val report: String = ""
)

@JsonClass(generateAdapter = true)
data class RenderBuildCheckRequest(
    val sessionId: String,
    val targetName: String,
    val targetSha256: String,
    val reconstructedCode: String
)

@JsonClass(generateAdapter = true)
data class RenderBuildCheckResponse(
    val passed: Boolean = true,
    val lineCount: Int = 0,
    val parityScore: Int = 0,
    val summary: String = ""
)

interface RenderWorkerApi {
    @GET("api/health")
    suspend fun health(): RenderHealthResponse

    @POST("api/inspect")
    suspend fun inspect(@Body body: RenderInspectRequest): RenderInspectResponse

    @POST("api/rebuild-check")
    suspend fun rebuildCheck(@Body body: RenderBuildCheckRequest): RenderBuildCheckResponse
}

class RenderBridgeClient {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        .build()

    private fun buildApi(baseUrl: String): RenderWorkerApi {
        val normalized = baseUrl.trim().let { raw ->
            val withScheme = if (raw.startsWith("https://") || raw.startsWith("http://")) raw else "https://$raw"
            if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        }
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttp)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(RenderWorkerApi::class.java)
    }

    suspend fun ping(baseUrl: String): Result<RenderHealthResponse> = try {
        require(baseUrl.isNotBlank()) { "Render backend URL is not configured." }
        Result.success(buildApi(baseUrl).health())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun dispatchInspect(baseUrl: String, request: RenderInspectRequest): Result<RenderInspectResponse> = try {
        require(baseUrl.isNotBlank()) { "Render backend URL is not configured." }
        Result.success(buildApi(baseUrl).inspect(request))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun dispatchBuildCheck(baseUrl: String, request: RenderBuildCheckRequest): Result<RenderBuildCheckResponse> = try {
        require(baseUrl.isNotBlank()) { "Render backend URL is not configured." }
        Result.success(buildApi(baseUrl).rebuildCheck(request))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
