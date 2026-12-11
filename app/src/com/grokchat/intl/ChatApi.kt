package com.grokchat.intl

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import org.json.JSONArray
import org.json.JSONObject

object ChatApi {

    class Result(val ok: Boolean, val text: String, val model: String, val error: String)

    private fun hasToken(): Boolean =
        Config.TOKEN.isNotEmpty() && !Config.TOKEN.startsWith("__")

    /** 按模型顺序 + 鉴权方式依次尝试，直到拿到真实回复 */
    fun chat(history: List<Msg>, preferred: String): Result {
        var last = Result(false, "", preferred, "UNKNOWN")
        for (model in ordered(preferred)) {
            val attempts = if (hasToken()) listOf(true, false) else listOf(false)
            for (useToken in attempts) {
                val r = post(model, history, useToken)
                if (r.ok) return r
                last = r
                if (r.error == "NET") return r
                if (r.error == "MODEL_UNAVAILABLE") break
                if (r.error == "AUTH" && !useToken) break
            }
        }
        return last
    }

    private fun ordered(preferred: String): List<String> {
        val list = ArrayList<String>()
        list.add(preferred)
        for (m in Config.MODELS) if (m != preferred) list.add(m)
        return list
    }

    private fun post(model: String, history: List<Msg>, useToken: Boolean): Result {
        var conn: HttpURLConnection? = null
        try {
            val msgs = JSONArray()
            val sys = JSONObject()
            sys.put("role", "system")
            sys.put("content", Config.SYSTEM_PROMPT)
            msgs.put(sys)
            for (h in history) {
                val o = JSONObject()
                o.put("role", h.role)
                o.put("content", h.text)
                msgs.put(o)
            }
            val body = JSONObject()
            body.put("model", model)
            body.put("stream", false)
            body.put("messages", msgs)

            conn = URL(Config.ENDPOINT).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 20000
            conn.readTimeout = 120000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "GrokIntl-Android/1.0")
            if (useToken) conn.setRequestProperty("Authorization", "Bearer " + Config.TOKEN)

            val w = OutputStreamWriter(conn.outputStream, "UTF-8")
            w.write(body.toString())
            w.flush()
            w.close()

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val sb = StringBuilder()
            if (stream != null) {
                val br = BufferedReader(InputStreamReader(stream, "UTF-8"))
                var line = br.readLine()
                while (line != null) {
                    sb.append(line).append('\n')
                    line = br.readLine()
                }
                br.close()
            }
            val raw = sb.toString()

            if (code in 200..299) {
                val obj = JSONObject(raw)
                val choices = obj.optJSONArray("choices")
                if (choices != null && choices.length() > 0) {
                    val message = choices.getJSONObject(0).optJSONObject("message")
                    if (message != null) {
                        val content = message.optString("content", "")
                        if (content.trim().isNotEmpty()) {
                            return Result(true, content.trim(), model, "")
                        }
                    }
                }
                return Result(false, "", model, "EMPTY")
            }
            if (code == 404) return Result(false, "", model, "MODEL_UNAVAILABLE")
            if (code == 401 || code == 402 || code == 403) return Result(false, "", model, "AUTH")
            if (code == 429) return Result(false, "", model, "RATE")
            return Result(false, "", model, "HTTP" + code)
        } catch (e: SocketTimeoutException) {
            return Result(false, "", model, "NET")
        } catch (e: Exception) {
            return Result(false, "", model, "NET")
        } finally {
            if (conn != null) conn.disconnect()
        }
    }
}
