package com.qingluan.ledger

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONObject

internal data class AiProvider(
    val label: String,
    val base: String,
    val model: String,
    val plan: String? = null,
)

internal val providers =
    linkedMapOf(
        "deepseek" to AiProvider("DeepSeek", "https://api.deepseek.com", "deepseek-v4-flash"),
        "openai" to AiProvider("OpenAI", "https://api.openai.com/v1", "gpt-5-mini"),
        "claude" to
            AiProvider("Anthropic · Claude", "https://api.anthropic.com/v1", "claude-haiku-4-5"),
        "gemini" to
            AiProvider(
                "Google · Gemini",
                "https://generativelanguage.googleapis.com/v1beta/openai",
                "gemini-2.5-flash",
            ),
        "qwen" to
            AiProvider(
                "通义千问 · 百炼",
                "https://dashscope.aliyuncs.com/compatible-mode/v1",
                "qwen-plus",
            ),
        "kimi" to AiProvider("Kimi · 月之暗面", "https://api.moonshot.cn/v1", "kimi-k2.5"),
        "glm" to AiProvider("智谱 · GLM", "https://open.bigmodel.cn/api/paas/v4", "glm-4.5-flash"),
        "doubao" to AiProvider("豆包 · 火山方舟", "https://ark.cn-beijing.volces.com/api/v3", ""),
        "mistral" to AiProvider("Mistral", "https://api.mistral.ai/v1", "mistral-small-latest"),
        "openrouter" to
            AiProvider("OpenRouter", "https://openrouter.ai/api/v1", "openai/gpt-5-mini"),
        "ollama" to
            AiProvider(
                "Ollama Cloud · 订阅",
                "https://ollama.com/v1",
                "gemma4:31b",
                "https://ollama.com/pricing",
            ),
        "nano" to
            AiProvider(
                "NanoGPT Pro · 订阅",
                "https://api.nano-gpt.com/api/v1",
                "z-ai/glm-5.3",
                "https://docs.nano-gpt.com/introduction",
            ),
        "custom" to AiProvider("自定义 · OpenAI 兼容", "", ""),
    )

internal data class AiProfile(
    val provider: String,
    val base: String,
    val model: String,
    val token: String,
) {
    override fun toString() = "AiProfile($provider)"

    val preset
        get() = providers.getValue(provider)

    val claude
        get() = provider == "claude"

    fun validate(needsModel: Boolean = true) {
        val url = base.toHttpUrlOrNull()
        require(
            url != null &&
                url.isHttps &&
                url.username.isBlank() &&
                url.password.isBlank() &&
                url.query == null &&
                url.fragment == null &&
                (provider == "custom" || base == preset.base)
        ) {
            "请填写 HTTPS 接口根地址，不要包含密钥或查询参数"
        }
        require(!base.endsWith("/chat/completions")) { "根地址应截止到版本路径，如 /v1" }
        require(token.length in 1..4096 && token.all { it.code in 33..126 }) { "请检查 API Key" }
        require(
            !needsModel ||
                model.isNotBlank() && model.length <= 180 && !model.any { it.isISOControl() }
        ) {
            "请填写模型 ID"
        }
    }

    fun encode() =
        JSONObject()
            .put("provider", provider)
            .put("base", base)
            .put("model", model)
            .put("token", token)
            .toString()

    companion object {
        fun blank(id: String): AiProfile {
            val p = providers.getValue(id)
            return AiProfile(id, p.base, p.model, "")
        }

        fun read(s: String): AiProfile {
            val j = JSONObject(s)
            return AiProfile(
                    j.getString("provider"),
                    j.getString("base"),
                    j.getString("model"),
                    j.getString("token"),
                )
                .also { it.validate() }
        }
    }
}
