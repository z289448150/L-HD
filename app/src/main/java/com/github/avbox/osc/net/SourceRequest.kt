package com.github.avbox.osc.net

import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request

internal fun sourceRequest(address: String): Request {
    val url = address.toHttpUrl()
    val builder = Request.Builder().url(url.newBuilder().username("").password("").build())
    if (url.username.isNotEmpty() || url.password.isNotEmpty()) {
        require(url.isHttps) { "请使用 HTTPS 传输带账号的配置" }
        builder.header("Authorization", Credentials.basic(url.username, url.password, Charsets.UTF_8))
    }
    return builder.build()
}
