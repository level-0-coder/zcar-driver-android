package com.example.zcar.models

data class DriverResponse(
    val fromUid: String,
    val responseState: ResponseState,
    val driverInfo: DriverInfo?
)

enum class ResponseState {
    ACCEPTED,
    REJECTED
}