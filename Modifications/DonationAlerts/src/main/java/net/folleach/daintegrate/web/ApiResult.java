package net.folleach.daintegrate.web;

import com.google.gson.annotations.SerializedName;

public class ApiResult<T> {
    @SerializedName("value")
    public T Value;
    @SerializedName("hasError")
    public boolean HasError;
}
