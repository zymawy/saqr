package app.mycar.platform.install

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.nio.file.Files
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PhoneUploadServerTest {
    @Test
    fun `pairing page and bad requests leave exactly one upload available`() {
        val executor = Executors.newSingleThreadExecutor()
        val file = Files.createTempFile("saqr-upload-test-", ".apk").toFile()
        val link = CompletableFuture<String>()
        val localhost = InetAddress.getByName("127.0.0.1")

        try {
            val received = executor.submit<CachedApk> {
                PhoneUploadServer(PhoneUploadAddress(localhost, 8)).receive(file, { link.complete(it) }) { _, _ -> }
            }
            val url = URI.create(link.get(5, TimeUnit.SECONDS))
            assertTrue(request(url, "GET").startsWith("HTTP/1.1 200 OK"))
            assertTrue(request(url, "POST", "Content-Length: 3\r\nContent-Length: 3\r\n", "abc").startsWith("HTTP/1.1 400"))

            val response = request(
                url, "POST", "Content-Type: application/octet-stream\r\nContent-Length: 3\r\nX-Apk-Name: ../app.apk\r\n", "abc",
            )
            val staged = received.get(5, TimeUnit.SECONDS)

            assertTrue(response.startsWith("HTTP/1.1 201 Created"))
            assertEquals("app.apk", staged.name)
            assertEquals("abc", file.readText())
            assertTrue(executor.submit<Boolean> {
                try {
                    Socket().use { it.connect(InetSocketAddress(localhost, url.port), 500) }
                    false
                } catch (_: java.io.IOException) {
                    true
                }
            }.get(3, TimeUnit.SECONDS))
        } finally {
            executor.shutdownNow()
            executor.awaitTermination(5, TimeUnit.SECONDS)
            file.delete()
        }
    }

    private fun request(url: URI, method: String, headers: String = "", body: String = ""): String = Socket().use { socket ->
        socket.connect(InetSocketAddress(url.host, url.port), 2_000)
        socket.soTimeout = 5_000
        socket.getOutputStream().apply {
            write("$method ${url.path} HTTP/1.1\r\nHost: ${url.rawAuthority}\r\n$headers\r\n$body".encodeToByteArray())
            flush()
        }
        socket.getInputStream().bufferedReader().readText()
    }
}
