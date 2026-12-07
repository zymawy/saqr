package app.mycar.platform.install

import app.mycar.core.UploadRequest
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

internal object UploadHttp {
    private const val MAX_LINE = 4_096
    private const val MAX_HEADER_BYTES = 16_384

    fun readRequest(input: InputStream): UploadRequest {
        val start = readLine(input).split(' ')
        if (start.size != 3 || start[2] != "HTTP/1.1" || start.take(2).any(String::isEmpty)) malformed()
        val headers = mutableMapOf<String, String>()
        var headerBytes = 0
        while (true) {
            val line = readLine(input)
            if (line.isEmpty()) break
            headerBytes += line.length + 2
            if (headerBytes > MAX_HEADER_BYTES || headers.size >= 48) malformed()
            val separator = line.indexOf(':')
            if (separator <= 0) malformed()
            val name = line.substring(0, separator).lowercase()
            if (!name.all { it in 'a'..'z' || it in '0'..'9' || it == '-' } || name in headers) malformed()
            headers[name] = line.substring(separator + 1).trim()
        }
        return UploadRequest(start[0], start[1], headers)
    }

    fun respond(output: OutputStream, status: Int, body: String, html: Boolean = false) {
        val content = body.encodeToByteArray()
        val description = when (status) {
            200 -> "OK"
            201 -> "Created"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            411 -> "Length Required"
            413 -> "Content Too Large"
            415 -> "Unsupported Media Type"
            else -> "Bad Request"
        }
        val type = if (html) "text/html" else "text/plain"
        val headers = "HTTP/1.1 $status $description\r\nContent-Type: $type; charset=utf-8\r\n" +
            "Content-Length: ${content.size}\r\nConnection: close\r\nCache-Control: no-store\r\n" +
            "Referrer-Policy: no-referrer\r\nX-Content-Type-Options: nosniff\r\n" +
            "Content-Security-Policy: default-src 'none'; script-src 'unsafe-inline'; connect-src 'self'; frame-ancestors 'none'\r\n\r\n"
        output.write(headers.encodeToByteArray())
        output.write(content)
        output.flush()
    }

    private fun readLine(input: InputStream): String {
        val line = StringBuilder()
        while (line.length <= MAX_LINE) {
            when (val character = input.read()) {
                '\r'.code -> {
                    if (input.read() != '\n'.code) malformed()
                    return line.toString()
                }
                '\t'.code, in 32..126 -> line.append(character.toChar())
                else -> malformed()
            }
        }
        malformed()
    }

    private fun malformed(): Nothing = throw IOException("Malformed HTTP request.")
}
