package com.example.zcar.models

data class VehicleInfo(
    val vehicleType: VehicleType,
    val vehicleModel: String,
    val vehicleNumber: String
){
    constructor(): this(VehicleType.SEDAN, "", "")
}
