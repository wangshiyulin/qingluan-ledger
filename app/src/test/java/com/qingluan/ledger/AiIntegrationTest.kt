package com.qingluan.ledger

import java.time.YearMonth
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AiIntegrationTest {
    private val cats = listOf(Category(1, "餐饮", "EXPENSE"))

    private fun profile(id: String) = AiProfile.blank(id).copy(token = "test-key")

    @Test
    fun protocol() {
        val p = profile("openai")
        val req = AiClient.request(p, "example", "AAA")
        assertEquals("Bearer test-key", req.header("Authorization"))
        assertEquals("/v1/chat/completions", req.url.encodedPath)
        assertTrue(
            okio.Buffer().apply { req.body!!.writeTo(this) }.readUtf8().contains("image_url")
        )
        assertEquals(
            "ok",
            AiClient.answer(p, JSONObject("""{"choices":[{"message":{"content":"ok"}}]}""")),
        )
        val a = profile("claude")
        val native = AiClient.request(a, "example", "AAA")
        assertEquals("/v1/messages", native.url.encodedPath)
        assertEquals("test-key", native.header("x-api-key"))
        assertNull(native.header("Authorization"))
        assertTrue(
            okio.Buffer().apply { native.body!!.writeTo(this) }.readUtf8().contains("base64")
        )
        assertEquals(
            "hello",
            AiClient.answer(a, JSONObject("""{"content":[{"type":"text","text":"hello"}]}""")),
        )
        assertEquals(
            "/api/subscription/v1/models",
            AiClient.request(profile("nano"), null).url.encodedPath,
        )
        assertEquals("ollama.com", AiClient.request(profile("ollama"), "test").url.host)
        assertFalse(p.toString().contains("test-key"))
        assertThrows(IllegalArgumentException::class.java) {
            p.copy(base = "https://example.com").validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            p.copy(provider = "custom", base = "http://example.com").validate()
        }
    }

    @Test
    fun drafts() {
        val s =
            """{"bills":[{"amount":"12.34","type":"EXPENSE","date":"2026-03-12","currency":"CNY","category":"餐饮"}]}"""
        assertEquals(1234L, decodeDrafts(s, cats).single().entry()!!.amount)
        assertNull(decodeDrafts(s, emptyList()).single().entry())
        for (bad in
            listOf(
                s.replace("12.34", "-5"),
                s.replace("03-12", "02-30"),
                s.replace("EXPENSE", "TRANSFER"),
                s.replace("CNY", "INVALID"),
                "{}",
            )) {
            assertThrows(AiFailure::class.java) { decodeDrafts(bad, cats) }
        }
    }

    @Test
    fun reports() {
        val bill = Entry(amount = 1359, categoryId = 1, note = "private-note")
        val prompt =
            reportPrompt(
                "review",
                YearMonth.from(bill.date()),
                "CNY",
                listOf(bill, bill.copy(currencyCode = "USD", amount = 7001)),
                cats,
                emptyList(),
                "",
            )
        assertTrue(prompt.contains("13.59"))
        assertFalse(prompt.contains("private-note"))
        assertFalse(prompt.contains("70.01"))
    }
}
