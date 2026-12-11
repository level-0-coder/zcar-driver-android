package com.example.zcar.dto

data class AutoCompleteItem(
//    val place_id: String,
//    val osm_id: String,
//    val osm_type: String,
    val lat: Double,
    val lon: Double,
    val display_name: String,
    val display_place: String,
    val display_address: String,
//    val address: Address?
){
    constructor(): this(0.0,0.0,"","","")
}
//
//data class Address(
//    val name: String?,
//    val house_number: String?,
//    val road: String?,
//    val city: String?,
//    val state: String?,
//    val postcode: String?,
//    val country: String?
//)