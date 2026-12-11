package com.example.zcar.dto

data class MatchingResult(
    val tracepoints: List<Tracepoint?>
)

data class Tracepoint(
    val location: List<Double>
)