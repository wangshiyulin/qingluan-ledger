package com.qingluan.ledger

import android.content.Context
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.*

internal class AiFailure(message: String) : Exception(message)

internal object AiClient {
    private val client by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .callTimeout(100, TimeUnit.SECONDS)
            .build()
    }

    fun request(p: AiProfile, text: String?, image: String? = null): Request {
        p.validate(text != null)
        val url =
            when {
                text == null && p.provider == "nano" ->
                    "https://api.nano-gpt.com/api/subscription/v1/models"
                text == null -> p.base.trimEnd('/') + "/models"
                p.claude -> p.base.trimEnd('/') + "/messages"
                else -> p.base.trimEnd('/') + "/chat/completions"
            }
        val builder = Request.Builder().url(url)
        if (p.claude) builder.header("x-api-key", p.token).header("anthropic-version", "2023-06-01")
        else builder.header("Authorization", "Bearer " + p.token)
        if (text == null) return builder.build()
        val content: Any =
            if (image == null) text
            else {
                val photo =
                    if (p.claude)
                        JSONObject()
                            .put("type", "image")
                            .put(
                                "source",
                                JSONObject()
                                    .put("type", "base64")
                                    .put("media_type", "image/jpeg")
                                    .put("data", image),
                            )
                    else
                        JSONObject()
                            .put("type", "image_url")
                            .put(
                                "image_url",
                                JSONObject().put("url", "data:image/jpeg;base64," + image),
                            )
                JSONArray().put(JSONObject().put("type", "text").put("text", text)).put(photo)
            }
        val body =
            JSONObject()
                .put("model", p.model)
                .put(
                    "messages",
                    JSONArray().put(JSONObject().put("role", "user").put("content", content)),
                )
                .put("stream", false)
        if (p.claude) body.put("max_tokens", 4096)
        return builder
            .post(body.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
    }

    private suspend fun fetch(context: Context, request: Request): JSONObject {
        if (context.preferences.data.first()[disableAi] == true) throw AiFailure("AI 已禁用")
        return suspendCancellableCoroutine { c ->
            val call = client.newCall(request)
            c.invokeOnCancellation { call.cancel() }
            call.enqueue(
                object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        if (c.isActive) c.resumeWithException(AiFailure("无法连接，请检查网络和接口地址"))
                    }

                    override fun onResponse(call: Call, response: Response) {
                        try {
                            val data = response.use { r ->
                                if (!r.isSuccessful)
                                    throw AiFailure(
                                        when (r.code) {
                                            401,
                                            403 -> "鉴权失败，请检查密钥、地区或模型权限"
                                            402,
                                            429 -> "额度不足或请求过于频繁，请检查套餐"
                                            400,
                                            404,
                                            422 -> "接口或模型不匹配，请检查模型 ID 和图片支持"
                                            else -> "模型请求失败（HTTP ${r.code}）"
                                        }
                                    )
                                val source = r.body?.source() ?: throw AiFailure("返回内容为空")
                                if (source.request(2_097_153)) throw AiFailure("响应过大，请缩小范围")
                                JSONObject(source.readUtf8())
                            }
                            if (c.isActive) c.resume(data)
                        } catch (e: Exception) {
                            if (c.isActive)
                                c.resumeWithException(
                                    if (e is AiFailure) e else AiFailure("未收到有效的模型响应")
                                )
                        }
                    }
                }
            )
        }
    }

    fun answer(p: AiProfile, json: JSONObject): String {
        val result =
            if (p.claude) {
                val blocks = json.optJSONArray("content") ?: JSONArray()
                (0 until blocks.length())
                    .mapNotNull {
                        blocks
                            .optJSONObject(it)
                            ?.takeIf { b -> b.optString("type") == "text" }
                            ?.optString("text")
                    }
                    .joinToString("\n")
            } else
                json
                    .optJSONArray("choices")
                    ?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.opt("content") as? String
        return result?.trim()?.takeIf { it.isNotEmpty() && it.length <= 32000 }
            ?: throw AiFailure("回答为空或过长，请更换模型或缩短输入")
    }

    suspend fun ask(c: Context, p: AiProfile, input: String, image: String? = null) =
        withContext(Dispatchers.Default) {
            answer(p, fetch(c, request(p, input, image)))
        }

    suspend fun models(c: Context, p: AiProfile) =
        withContext(Dispatchers.Default) {
            val data = fetch(c, request(p, null))
            val list = data.optJSONArray("data") ?: data.optJSONArray("models") ?: JSONArray()
            (0 until list.length())
                .mapNotNull { i ->
                    list.optJSONObject(i)?.optString("id") ?: list.opt(i) as? String
                }
                .filter { it.isNotBlank() && it.length <= 180 }
                .distinct()
                .sorted()
                .also { if (it.isEmpty()) throw AiFailure("未返回模型列表，可手动填写模型 ID") }
        }
}

internal fun aiMessage(e: Exception): String {
    if (e is CancellationException) throw e
    return when (e) {
        is AiFailure -> e.message.orEmpty()
        else -> "操作失败，请检查配置或重试"
    }
}
