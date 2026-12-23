package com.grand.uz.launcher.network;

import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public final class ApiService {
    public static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .followSslRedirects(false)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .build();

    public static final Api API = new Retrofit.Builder()
            .client(HTTP.newBuilder().callTimeout(15, TimeUnit.SECONDS).build())
            .baseUrl("https://raw.githubusercontent.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build().create(Api.class);

    private ApiService() {}
}
