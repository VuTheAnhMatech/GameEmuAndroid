package com.vutheanh.gameemuandroid.core.network

import java.io.IOException
import java.net.SocketTimeoutException
import retrofit2.HttpException

internal sealed class NetworkError(message: String, cause: Throwable? = null) : RuntimeException(message, cause) {
    data object InvalidUrl : NetworkError("Invalid URL")
    data object NoInternet : NetworkError("No internet connection")
    data object Timeout : NetworkError("The request timed out")
    data object Unauthorized : NetworkError("Unauthorized")
    data object Forbidden : NetworkError("Forbidden")
    data class Server(val statusCode: Int) : NetworkError("Server error: $statusCode")
    data class Business(val code: Int?, val detail: String?) : NetworkError(detail ?: "Business validation failed")
    data class Decoding(val causeError: Throwable) : NetworkError("Failed to decode response", causeError)
    data class Underlying(val causeError: Throwable) : NetworkError(causeError.localizedMessage ?: "Network request failed", causeError)

    companion object {
        fun from(error: Throwable): NetworkError = when (error) {
            is NetworkError -> error
            is SocketTimeoutException -> Timeout
            is IOException -> NoInternet
            is HttpException -> when (error.code()) {
                401 -> Unauthorized
                403 -> Forbidden
                in 500..599 -> Server(error.code())
                else -> Underlying(error)
            }
            else -> Underlying(error)
        }
    }
}
