package app.myproxy.model

/** A POSIX shell command that repeats the request. Binary and truncated bodies are left out. */
fun HttpFlowItem.toCurl(): String {
    val body = requestBody.text?.takeIf { requestBody.kind == BodyKind.Text && !requestBody.truncated }
    val headers = requestHeaders.filterNot {
        // curl sets these itself; HTTP/2 pseudo headers are not valid header names.
        it.name.startsWith(":") || it.name.equals("Content-Length", ignoreCase = true)
    }
    return buildList {
        add(if (method.equals("HEAD", ignoreCase = true)) "curl --head" else "curl -X ${quote(method)}")
        add(quote(url))
        headers.forEach { add("-H ${quote("${it.name}: ${it.value}")}") }
        if (headers.any { it.name.equals("Accept-Encoding", ignoreCase = true) }) add("--compressed")
        if (body != null) add("--data-raw ${quote(body)}")
    }.joinToString(" \\\n  ")
}

private fun quote(value: String) = "'" + value.replace("'", "'\\''") + "'"
