package com.grand.uz.launcher.network;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Headers;
import retrofit2.http.Url;

public interface Api {
    @Headers("Cache-Control: no-cache")
    @GET
    Call<Links> getLinks(@Url String url);
}
