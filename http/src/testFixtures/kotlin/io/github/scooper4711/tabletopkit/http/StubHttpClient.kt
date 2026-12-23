package io.github.scooper4711.tabletopkit.http

/** Answers requests from a list of rules, in order, and records what was asked. It never reaches a real site. */
class StubHttpClient : HttpClient {
    private class Rule(val matches: (HttpRequest) -> Boolean, val respond: () -> HttpResponse)

    private val lock = Any()
    private val rules = mutableListOf<Rule>()
    private val requests = mutableListOf<HttpRequest>()

    /** Answers a request whose address holds `fragment`; a later rule wins over an earlier one. */
    fun on(fragment: String, method: HttpMethod = HttpMethod.Get, respond: () -> HttpResponse) {
        synchronized(lock) { rules += Rule({ fragment in it.url && it.method == method }, respond) }
    }

    override suspend fun send(request: HttpRequest): HttpResponse {
        val rule = synchronized(lock) {
            requests += request
            rules.lastOrNull { it.matches(request) }
        }
        return rule?.respond?.invoke() ?: HttpResponse(ByteArray(0), statusCode = 404)
    }

    val sentRequests: List<HttpRequest>
        get() = synchronized(lock) { requests.toList() }

    /** What `freshSession` gives when a test sets it: a site of its own, such as one where nobody is signed in. */
    var fresh: StubHttpClient? = null

    /** How many times the session was forgotten. */
    var forgotten = 0
        private set

    override fun freshSession(): HttpClient = fresh ?: this

    override fun forgetSession() {
        synchronized(lock) { forgotten += 1 }
    }
}

/** An answer of HTML text with an OK status. */
fun html(text: String): HttpResponse = HttpResponse(text.toByteArray(Charsets.UTF_8))
