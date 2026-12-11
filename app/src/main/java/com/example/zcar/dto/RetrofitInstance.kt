package com.example.zcar.dto

import android.util.Log
import com.example.zcar.utils.Constants
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitInstance {
    val locationIQApi: LocationIQApi by lazy {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
//                Log.d("RETROFIT_URL", request.url.toString())
                chain.proceed(request)
            }
            .build()
        Retrofit.Builder()
            .baseUrl(Constants.LOCATIONIQ_BASEURL)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(LocationIQApi::class.java)
    }
}