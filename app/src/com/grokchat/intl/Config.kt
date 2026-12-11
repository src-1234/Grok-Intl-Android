package com.grokchat.intl

/**
 * 内置配置 —— 无需用户在 App 内填写任何 API Key。
 * TOKEN 在打包时由 build.sh 注入（占位符 __POLLINATIONS_TOKEN__ 表示未注入）。
 */
object Config {
    const val ENDPOINT = "https://text.pollinations.ai/openai"
    const val TOKEN = "__POLLINATIONS_TOKEN__"

    /** 请求优先级：先真 grok，再 grok 备选，最后匿名兜底模型 */
    val MODELS = arrayOf("grok-4", "grok-3", "grok-2-1212", "openai-fast")

    const val SYSTEM_PROMPT =
        "You are Grok, a helpful, witty and direct AI assistant. " +
        "Answer in the same language the user writes in. Be concise but substantive."
}
