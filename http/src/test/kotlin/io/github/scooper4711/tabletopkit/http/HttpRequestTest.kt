package io.github.scooper4711.tabletopkit.http

import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The request and response types, the encoding of what is posted, and that none of them prints what it carries. */
class HttpRequestTest {
    /** Printed once by the Swift apps' own `formEncode`, so both send a form alike. */
    private val encodedTexts = listOf(
        "correct horse &=+% \u00E9" to "correct+horse+%26%3D%2B%25+%C3%A9",
        "e\u0301" to "e%CC%81",
        "\u0661\u00B2\u2163" to "%D9%A1%C2%B2%E2%85%A3",
        "a~b!c'(d)" to "a%7Eb%21c%27%28d%29",
        "\uD83D\uDE00" to "%F0%9F%98%80",
        "\u4E2D\u00DF" to "%E4%B8%AD%C3%9F",
        "player@example.com" to "player%40example.com",
        "organizedplay/myAccount" to "organizedplay%2FmyAccount",
        "A-z_0.9*" to "A-z_0.9*"
    )

    @Test
    fun theFormIsEncodedAsABrowserEncodesIt() {
        for ((text, encoded) in encodedTexts) {
            assertEquals(encoded, HttpRequest.formEncode(text), text)
        }
    }

    @Test
    fun aFormPostCarriesItsFieldsAndHeaders() {
        val request = HttpRequest.postAjaxForm(
            "https://paizo.com/ajax/x?_u=y&1",
            listOf(FormField("e", "player@example.com"), FormField("zzz", "correct horse &=+% \u00E9"))
        )
        assertEquals(HttpMethod.Post, request.method)
        assertEquals("application/x-www-form-urlencoded; charset=UTF-8", request.header("content-type"))
        assertEquals("XMLHttpRequest", request.header("X-REQUESTED-WITH"))
        val body = "e=player%40example.com&zzz=correct+horse+%26%3D%2B%25+%C3%A9"
        assertContentEquals(body.toByteArray(Charsets.US_ASCII), request.body)
        assertNull(request.header("Cookie"))
    }

    @Test
    fun aRequestsBodyIsItsOwn() {
        val bytes = "a=1".toByteArray()
        val request = HttpRequest("https://paizo.com/", HttpMethod.Post, body = bytes)
        bytes[0] = 'b'.code.toByte()
        request.body?.set(0, 'c'.code.toByte())
        assertContentEquals("a=1".toByteArray(), request.body)
        assertNull(HttpRequest("https://paizo.com/").body)
    }

    @Test
    fun aPlainFormPostSaysNothingOfAjax() {
        val fields = listOf(FormField("e", "player@example.com"), FormField("zzz", "a b"))
        val request = HttpRequest.postForm("https://paizo.com/x", fields)
        assertEquals(HttpMethod.Post, request.method)
        assertEquals(mapOf("Content-Type" to "application/x-www-form-urlencoded"), request.headers)
        assertContentEquals("e=player%40example.com&zzz=a+b".toByteArray(), request.body)
    }

    @Test
    fun aJsonPostKeepsItsFieldsInTheOrderGiven() {
        val fields = listOf(FormField("z", "1"), FormField("a", "two"), FormField("m", ""))
        val request = HttpRequest.postJson("https://paizo.com/x", fields)
        assertEquals(HttpMethod.Post, request.method)
        assertEquals(mapOf("Content-Type" to "application/json"), request.headers)
        assertEquals("""{"z":"1","a":"two","m":""}""", request.body?.toString(Charsets.UTF_8))
        assertEquals("{}", HttpRequest.postJson("https://paizo.com/x", emptyList()).body?.toString(Charsets.UTF_8))
    }

    @Test
    fun aJsonStringEscapesWhatJsonAsksFor() {
        val cases = listOf(
            "" to "",
            "say \"hi\"" to "say \\\"hi\\\"",
            "back\\slash" to "back\\\\slash",
            "a\nb\rc\td" to "a\\nb\\rc\\td",
            "\u0000\u0008\u000C\u001F" to "\\u0000\\u0008\\u000c\\u001f",
            "/ \u007F \u2028 caf\u00E9" to "/ \u007F \u2028 caf\u00E9",
            "\uD83D\uDE00" to "\uD83D\uDE00",
            "\uD83D" to "\\ud83d",
            "\uD83Dx" to "\\ud83dx",
            "\uDE00\uD83D" to "\\ude00\\ud83d",
            "\uD83D\uD83D\uDE00\uDE00" to "\\ud83d\uD83D\uDE00\\ude00"
        )
        for ((text, escaped) in cases) {
            assertEquals("\"$escaped\"", jsonString(text))
        }
    }

    @Test
    fun aFieldsNameIsEscapedToo() {
        val request = HttpRequest.postJson("https://paizo.com/x", listOf(FormField("a\"b", "c")))
        assertEquals("""{"a\"b":"c"}""", request.body?.toString(Charsets.UTF_8))
    }

    @Test
    fun noRequestOrFieldPrintsWhatItCarries() {
        val fields = listOf(FormField("e", "player@example.com"), FormField("zzz", "correct horse"))
        val url = "https://paizo.com/cgi-bin/WebObjects/Store.woa/1/ajax/SESSIONID/0.1?_u=SignIn&1"
        val requests = listOf(
            HttpRequest.postAjaxForm(url, fields), HttpRequest.postForm(url, fields), HttpRequest.postJson(url, fields)
        )
        for (text in requests.map { it.toString() } + fields.toString()) {
            for (secret in listOf("player", "example", "correct", "horse", "SESSIONID", "_u=")) {
                assertFalse(secret in text, "$secret in $text")
            }
        }
        for (request in requests) assertEquals("HttpRequest(POST https://paizo.com/...)", request.toString())
        assertEquals("[FormField(e), FormField(zzz)]", fields.toString())
        assertEquals("HttpRequest(GET ...)", HttpRequest("no address").toString())
        assertEquals("HttpRequest(GET https://paizo.com)", HttpRequest("https://paizo.com").toString())
    }

    @Test
    fun anAjaxGetSaysItIsOne() {
        val request = HttpRequest.ajaxGet("https://paizo.com/x")
        assertEquals(HttpMethod.Get, request.method)
        assertEquals("XMLHttpRequest", request.header("x-requested-with"))
        assertNull(request.body)
    }

    @Test
    fun aResponseIsCheckedAndReadAsText() {
        val response = HttpResponse("caf\u00E9".toByteArray(), finalURL = "https://paizo.com/x?session=1")
        assertSame(response, response.validated("Reading"))
        assertEquals("caf\u00E9", response.text)
        assertEquals("HttpResponse(HTTP 200, 5 bytes)", response.toString())
        assertEquals("\uFFFD", HttpResponse(byteArrayOf(0xC3.toByte())).text)
        val error = assertFailsWith<HttpStatusError> { HttpResponse(ByteArray(0), 302).validated("Reading") }
        assertEquals("Reading failed: the server answered with HTTP 302.", error.message)
        assertEquals(HttpStatusError("Reading", 302), error)
        assertTrue(HttpResponse(ByteArray(0), 299).validated("Reading").statusCode == 299)
    }

    @Test
    fun aRefusedAnswerSaysNothingOfItsAddressHeadersOrText() {
        val response = HttpResponse(
            "secret text".toByteArray(), 500, "https://paizo.com/x?session=1", mapOf("Set-Cookie" to "session=1")
        )
        val error = assertFailsWith<HttpStatusError> { response.validated("Reading") }
        for (text in listOf(response.toString(), error.toString(), error.message.orEmpty())) {
            assertFalse("secret" in text || "session" in text || "paizo" in text, text)
        }
        assertNull(error.cause)
        assertFalse(IOException::class.java.isInstance(error), "an answer is not a lost connection")
    }

    @Test
    fun aResponsesHeaderIsFoundInAnyCase() {
        val response = HttpResponse(ByteArray(0), headers = mapOf("Content-Type" to "text/html", "ETAG" to "1"))
        assertEquals(mapOf("content-type" to "text/html", "etag" to "1"), response.headers)
        assertEquals("text/html", response.header("CONTENT-type"))
        assertNull(response.header("Location"))
        assertTrue(HttpResponse(ByteArray(0)).headers.isEmpty())
    }
}
