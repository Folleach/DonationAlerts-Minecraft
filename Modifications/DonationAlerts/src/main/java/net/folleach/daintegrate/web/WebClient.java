package net.folleach.daintegrate.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import okhttp3.*;

import java.io.IOException;
import java.lang.reflect.Type;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

public class WebClient {
    private final Gson gson = new GsonBuilder().create();
    public static final MediaType JSON = MediaType.parse("application/json");
    private final String baseUrl;

    public WebClient(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public <TReq, T> Optional<ApiResult<T>> Post(String path, TReq json, Class<T> t) {
        OkHttpClient client = new OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .build();

        RequestBody body = RequestBody.create(JSON, gson.toJson(json));
        Request request = new Request.Builder()
                .url(baseUrl + path)
                .post(body)
                .build();
        try (Response response = client.newCall(request).execute()) {
            var str = response.body().string();
            Type type = TypeToken.getParameterized(ApiResult.class, t).getType();
            ApiResult<T> obj = gson.fromJson(str, type);
            return Optional.ofNullable(obj);
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
