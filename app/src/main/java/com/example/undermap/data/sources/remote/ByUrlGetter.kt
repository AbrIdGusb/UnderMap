package com.example.undermap.data.sources.remote

import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class ByUrlGetter {

    companion object {
        // OkHttpClient should be a singleton to share connection pools and threads
        private val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    suspend fun fetchTextFromUrl(url: String): String = suspendCancellableCoroutine { continuation ->
        val request = Request.Builder()
            .url(url)
            .build()

        val call = client.newCall(request)

        // Cancel the network call if the coroutine is cancelled (e.g. user leaves the screen)
        continuation.invokeOnCancellation {
            call.cancel()
        }

        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) {
                    continuation.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use {
                    if (!response.isSuccessful) {
                        continuation.resumeWithException(IOException("Unexpected code $response"))
                    } else {
                        try {
                            val body = response.body?.string()
                            if (body != null) {
                                continuation.resume(body)
                            } else {
                                continuation.resumeWithException(IOException("Empty body"))
                            }
                        } catch (e: IOException) {
                            // Catching socket exceptions during body read
                            continuation.resumeWithException(e)
                        }
                    }
                }
            }
        })
    }
}