package com.example.zcar.models

import com.example.zcar.dto.AutoCompleteItem

data class RiderRequest(
    val fromUid: String,
    val startLocation: AutoCompleteItem,
    val endLocation: AutoCompleteItem,
    val processState: ProcessState,
    val timestamp: Long,
){
    constructor(): this("", AutoCompleteItem(), AutoCompleteItem(), ProcessState.REQUEST, 0)
}

enum class ProcessState {
    REQUEST,
    PENDING,
}