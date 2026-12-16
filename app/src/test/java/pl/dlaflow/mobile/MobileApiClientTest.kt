package pl.dlaflow.mobile

import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class MobileApiClientTest {
    @Test
    fun `order media urls are normalized to tenant scoped mobile endpoint`() {
        assertEquals(
            "/api/mobile/orders/media/product.webp?variant=thumb",
            normalizeMobileOrderMediaUrl("/api/products/media/product.webp"),
        )
        assertEquals(
            "/api/mobile/orders/media/product.webp?variant=thumb",
            normalizeMobileOrderMediaUrl("https://panel.dlayou.pl/api/products/media/product.webp"),
        )
        assertEquals(
            "/api/mobile/products/media/product.webp",
            normalizeMobileOrderMediaUrl("/api/mobile/products/media/product.webp"),
        )
        assertEquals("", normalizeMobileOrderMediaUrl("/api/auth/me"))
    }

    @Test
    fun `mobile media path keeps same origin query and rejects bearer exfiltration targets`() {
        val baseUrl = "https://panel.dlayou.pl"

        assertEquals(
            "/api/mobile/products/media/thumb%20one.webp?width=96&fit=cover",
            resolveMobileMediaPath(
                apiUrl = baseUrl,
                mediaUrl = "https://panel.dlayou.pl/api/mobile/products/media/thumb%20one.webp?width=96&fit=cover",
            ),
        )
        assertEquals(
            "/api/mobile/orders/media/thumb.webp?width=64",
            resolveMobileMediaPath(baseUrl, "/api/mobile/orders/media/thumb.webp?width=64"),
        )
        assertNull(resolveMobileMediaPath(baseUrl, "https://example.test/api/mobile/products/media/thumb.webp"))
        assertNull(resolveMobileMediaPath(baseUrl, "/api/auth/me"))
        assertNull(resolveMobileMediaPath(baseUrl, "//example.test/api/mobile/products/media/thumb.webp"))
        assertNull(resolveMobileMediaPath(baseUrl, "/api/mobile/notifications?limit=20"))
        assertNull(resolveMobileMediaPath(baseUrl, "/api/mobile/photo-tasks/task-1/media"))
        assertNull(resolveMobileMediaPath(baseUrl, "/api/mobile/orders/media"))
    }

    @Test
    fun `account avatar is accepted only from the private mobile media route`() {
        val path = "/api/mobile/me/avatar/11111111-2222-4333-8444-555555555555.webp"
        val baseUrl = "https://panel.dlayou.pl"
        assertEquals(path, resolveMobileMediaPath(baseUrl, path))
        assertNull(resolveMobileMediaPath(baseUrl, "$path?variant=thumb"))
        assertNull(resolveMobileMediaPath(baseUrl, "https://other.example.test$path"))
        assertNull(resolveMobileMediaPath(baseUrl, "/api/mobile/me/avatar/../orders.webp"))
        assertNull(resolveMobileMediaPath(baseUrl, "/api/auth/avatar/11111111-2222-4333-8444-555555555555.webp"))

        withSingleJsonResponse(
            """{"data":{"device":{"id":"device-1","name":"Telefon"},"tenant":{"name":"Firma"},"user":{"email":"operator@example.test","avatarUrl":"$path"}}}""",
        ) { client, requestPath ->
            assertEquals(path, client.verifySession("token").avatarUrl)
            assertEquals("/api/mobile/me", requestPath.get())
        }
    }

    @Test
    fun `mobile media redirect is not followed to foreign origin`() {
        val redirectServer = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val foreignServer = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).apply {
            soTimeout = 1_000
        }
        val foreignConnections = AtomicInteger(0)
        val foreignAuthorization = AtomicReference("")
        val executor = Executors.newFixedThreadPool(2)
        val redirectFuture = executor.submit {
            redirectServer.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                val headers = buildString {
                    append("HTTP/1.1 302 Found\r\n")
                    append("Location: http://127.0.0.1:${foreignServer.localPort}/api/mobile/products/media/redirected.webp\r\n")
                    append("Content-Length: 0\r\n")
                    append("Connection: close\r\n\r\n")
                }
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                }
            }
        }
        val foreignFuture = executor.submit {
            runCatching {
                foreignServer.accept().use { socket ->
                    foreignConnections.incrementAndGet()
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    generateSequence { reader.readLine() }
                        .takeWhile { it.isNotEmpty() }
                        .forEach { header ->
                            if (header.startsWith("Authorization:", ignoreCase = true)) {
                                foreignAuthorization.set(header.substringAfter(":").trim())
                            }
                        }
                }
            }
        }

        try {
            val client = MobileApiClient("http://127.0.0.1:${redirectServer.localPort}")

            assertNull(client.getMobileMedia("mobile-token", "/api/mobile/products/media/thumb.webp"))
            redirectFuture.get(2, TimeUnit.SECONDS)
            foreignFuture.get(2, TimeUnit.SECONDS)
            assertEquals(0, foreignConnections.get())
            assertEquals("", foreignAuthorization.get())
        } finally {
            redirectServer.close()
            foreignServer.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `mobile media path rejects literal and encoded traversal segments`() {
        val baseUrl = "https://panel.dlayou.pl"

        listOf(
            "/api/mobile/products/media/../secret.webp",
            "/api/mobile/products/media/./thumb.webp",
            "/api/mobile/products/media/%2e%2e/secret.webp",
            "/api/mobile/products/media/%2E/thumb.webp",
            "/api/mobile/products/media/%252e%252e/secret.webp",
            "/api/mobile/products/media/%2e%2e%2fsecret.webp",
            "https://panel.dlayou.pl/api/mobile/products/media/%2E%2E/secret.webp?width=96",
        ).forEach { mediaUrl ->
            assertNull(mediaUrl, resolveMobileMediaPath(baseUrl, mediaUrl))
        }

        assertEquals(
            "/api/mobile/products/media/thumb..final.webp?width=96",
            resolveMobileMediaPath(baseUrl, "/api/mobile/products/media/thumb..final.webp?width=96"),
        )
    }

    @Test
    fun `photo task status transport fetches canonical task endpoint`() {
        val method = runCatching {
            MobileApiClient::class.java.getMethod(
                "getPhotoTask",
                String::class.java,
                String::class.java,
            )
        }.getOrNull()
        assertTrue("MobileApiClient must expose signed photo-task status GET", method != null)
        if (method == null) return

        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        val requestPath = AtomicReference("")
        executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                requestPath.set(reader.readLine().orEmpty().split(" ").getOrElse(1) { "" })
                generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                val body = """
                    {"data":{"id":"task-1","productName":"Produkt","productSku":"SKU-1","status":"pending","mediaCount":1,"maxPhotos":3,"expiresAt":"2030-01-01T00:00:00Z","media":[{"id":"media-1","filename":"produkt.jpg","status":"READY","progress":100,"previewUrl":"/api/products/media/preview.webp","url":"/api/products/media/final.webp","errorCode":null}]}}
                """.trimIndent().toByteArray(Charsets.UTF_8)
                val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    output.write(body)
                }
            }
        }

        try {
            val client = MobileApiClient("http://127.0.0.1:${server.localPort}")
            val task = method.invoke(client, "token", "task/one") as MobilePhotoTask

            assertEquals("/api/mobile/photo-tasks/task%2Fone", requestPath.get())
            assertEquals("task-1", task.id)
            assertEquals("READY", task.media.single().status)
            assertEquals(100, task.media.single().progress)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `mobile media rejects declared content length above thumbnail limit`() {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                val headers = "HTTP/1.1 200 OK\r\nContent-Type: image/webp\r\nContent-Length: 5\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    output.write(byteArrayOf(1, 2, 3, 4, 5))
                }
            }
        }

        try {
            val client = MobileApiClient(
                baseUrl = "http://127.0.0.1:${server.localPort}",
                mobileMediaMaxBytes = 4,
            )

            assertNull(client.getMobileMedia("mobile-token", "/api/mobile/products/media/thumb.webp"))
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `mobile media stops chunked stream after thumbnail limit`() {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                val response = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: image/webp\r\n")
                    append("Transfer-Encoding: chunked\r\n")
                    append("Connection: close\r\n\r\n")
                    append("5\r\n12345\r\n")
                    append("0\r\n\r\n")
                }
                socket.getOutputStream().use { output ->
                    output.write(response.toByteArray(Charsets.UTF_8))
                }
            }
        }

        try {
            val client = MobileApiClient(
                baseUrl = "http://127.0.0.1:${server.localPort}",
                mobileMediaMaxBytes = 4,
            )

            assertNull(client.getMobileMedia("mobile-token", "/api/mobile/orders/media/thumb.webp"))
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `signed mobile media get preserves exact query and adds all authentication headers`() {
        val method = AtomicReference("")
        val path = AtomicReference("")
        val authorization = AtomicReference("")
        val signatureVersion = AtomicReference("")
        val deviceId = AtomicReference("")
        val timestamp = AtomicReference("")
        val nonce = AtomicReference("")
        val bodySha256 = AtomicReference("")
        val signature = AtomicReference("")
        val signer = FakeMobileRequestSigner()
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine().orEmpty()
                val parts = requestLine.split(" ")
                method.set(parts.getOrElse(0) { "" })
                path.set(parts.getOrElse(1) { "" })

                generateSequence { reader.readLine() }
                    .takeWhile { it.isNotEmpty() }
                    .forEach { header ->
                        when {
                            header.startsWith("Authorization:", ignoreCase = true) -> authorization.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Signature-Version:", ignoreCase = true) -> signatureVersion.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Device-Id:", ignoreCase = true) -> deviceId.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Timestamp:", ignoreCase = true) -> timestamp.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Nonce:", ignoreCase = true) -> nonce.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Body-SHA256:", ignoreCase = true) -> bodySha256.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Signature:", ignoreCase = true) -> signature.set(header.substringAfter(":").trim())
                        }
                    }

                val body = byteArrayOf(1, 2, 3, 4)
                val headers = "HTTP/1.1 200 OK\r\nContent-Type: image/webp\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    output.write(body)
                }
            }
        }

        try {
            val client = MobileApiClient(
                baseUrl = "http://127.0.0.1:${server.localPort}",
                requestSigner = signer,
                deviceIdProvider = { "device-media-123" },
                nowMillis = { 1_783_540_000_123L },
                nonceFactory = { "nonce-media-123456" },
            )
            val pathWithQuery = "/api/mobile/products/media/thumb%20one.webp?width=96&fit=cover"

            val bytes = client.getMobileMedia(token = "mobile-token", pathWithQuery = pathWithQuery)

            val expectedBodyHash = sha256Hex(ByteArray(0))
            assertEquals(listOf<Byte>(1, 2, 3, 4), bytes?.toList())
            assertEquals("GET", method.get())
            assertEquals(pathWithQuery, path.get())
            assertEquals("Bearer mobile-token", authorization.get())
            assertEquals("v1", signatureVersion.get())
            assertEquals("device-media-123", deviceId.get())
            assertEquals("1783540000", timestamp.get())
            assertEquals("nonce-media-123456", nonce.get())
            assertEquals(expectedBodyHash, bodySha256.get())
            assertEquals("fake-signature", signature.get())
            assertEquals(
                "v1\nGET\n$pathWithQuery\n$expectedBodyHash\n1783540000\nnonce-media-123456\ndevice-media-123",
                signer.lastCanonical,
            )
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `mobile media response exposes etag and cache freshness`() {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                val body = byteArrayOf(9, 8, 7)
                val headers = buildString {
                    append("HTTP/1.1 200 OK\r\n")
                    append("Content-Type: image/webp\r\n")
                    append("Cache-Control: private, max-age=1800\r\n")
                    append("ETag: \"media-v1\"\r\n")
                    append("Content-Length: ${body.size}\r\n")
                    append("Connection: close\r\n\r\n")
                }
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    output.write(body)
                }
            }
        }

        try {
            val response = MobileApiClient("http://127.0.0.1:${server.localPort}")
                .getMobileMediaResponse("mobile-token", "/api/mobile/products/media/thumb.webp")

            assertEquals(listOf<Byte>(9, 8, 7), response?.bytes?.toList())
            assertEquals("\"media-v1\"", response?.etag)
            assertEquals(1_800_000L, response?.maxAgeMillis)
            assertTrue(response?.notModified == false)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `mobile media response sends etag and accepts not modified`() {
        val ifNoneMatch = AtomicReference("")
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                generateSequence { reader.readLine() }
                    .takeWhile { it.isNotEmpty() }
                    .forEach { header ->
                        if (header.startsWith("If-None-Match:", ignoreCase = true)) {
                            ifNoneMatch.set(header.substringAfter(":").trim())
                        }
                    }
                socket.getOutputStream().use { output ->
                    output.write(
                        "HTTP/1.1 304 Not Modified\r\nCache-Control: private, max-age=1800\r\nETag: \"media-v1\"\r\nConnection: close\r\n\r\n"
                            .toByteArray(Charsets.UTF_8),
                    )
                }
            }
        }

        try {
            val response = MobileApiClient("http://127.0.0.1:${server.localPort}")
                .getMobileMediaResponse(
                    token = "mobile-token",
                    pathWithQuery = "/api/mobile/products/media/thumb.webp",
                    ifNoneMatch = "\"media-v1\"",
                )

            assertEquals("\"media-v1\"", ifNoneMatch.get())
            assertNull(response?.bytes)
            assertEquals("\"media-v1\"", response?.etag)
            assertEquals(1_800_000L, response?.maxAgeMillis)
            assertTrue(response?.notModified == true)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `unauthorized helper media response returns no bytes`() {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                val body = """{"error":{"code":"AUTH_REQUIRED"}}""".toByteArray(Charsets.UTF_8)
                val headers = "HTTP/1.1 401 Unauthorized\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    output.write(body)
                }
            }
        }

        try {
            val client = MobileApiClient("http://127.0.0.1:${server.localPort}")

            assertNull(client.getMobileMedia("mobile-token", "/api/mobile/orders/media/thumb.webp"))
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `revoke current device posts to mobile self revoke endpoint with bearer token`() {
        val method = AtomicReference("")
        val path = AtomicReference("")
        val authorization = AtomicReference("")
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine().orEmpty()
                val parts = requestLine.split(" ")
                method.set(parts.getOrElse(0) { "" })
                path.set(parts.getOrElse(1) { "" })

                generateSequence { reader.readLine() }
                    .takeWhile { it.isNotEmpty() }
                    .forEach { header ->
                        if (header.startsWith("Authorization:", ignoreCase = true)) {
                            authorization.set(header.substringAfter(":").trim())
                        }
                    }

                val body = """{"data":{"device":{"id":"device-1","status":"REVOKED"}}}""".toByteArray(Charsets.UTF_8)
                val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    output.write(body)
                }
            }
        }

        try {
            val client = MobileApiClient("http://127.0.0.1:${server.localPort}")

            client.revokeCurrentDevice("mobile-token")

            assertEquals("POST", method.get())
            assertEquals("/api/mobile/me/revoke", path.get())
            assertEquals("Bearer mobile-token", authorization.get())
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `signed mobile request adds canonical signature headers`() {
        val method = AtomicReference("")
        val path = AtomicReference("")
        val authorization = AtomicReference("")
        val signatureVersion = AtomicReference("")
        val deviceId = AtomicReference("")
        val timestamp = AtomicReference("")
        val nonce = AtomicReference("")
        val bodySha256 = AtomicReference("")
        val signature = AtomicReference("")
        val signer = FakeMobileRequestSigner()
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine().orEmpty()
                val parts = requestLine.split(" ")
                method.set(parts.getOrElse(0) { "" })
                path.set(parts.getOrElse(1) { "" })

                generateSequence { reader.readLine() }
                    .takeWhile { it.isNotEmpty() }
                    .forEach { header ->
                        when {
                            header.startsWith("Authorization:", ignoreCase = true) -> authorization.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Signature-Version:", ignoreCase = true) -> signatureVersion.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Device-Id:", ignoreCase = true) -> deviceId.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Timestamp:", ignoreCase = true) -> timestamp.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Nonce:", ignoreCase = true) -> nonce.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Body-SHA256:", ignoreCase = true) -> bodySha256.set(header.substringAfter(":").trim())
                            header.startsWith("X-DlaFlow-Signature:", ignoreCase = true) -> signature.set(header.substringAfter(":").trim())
                        }
                    }

                val body = """{"data":{"device":{"id":"device-1","status":"REVOKED"}}}""".toByteArray(Charsets.UTF_8)
                val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    output.write(body)
                }
            }
        }

        try {
            val client = MobileApiClient(
                baseUrl = "http://127.0.0.1:${server.localPort}",
                requestSigner = signer,
                deviceIdProvider = { "device-123" },
                nowMillis = { 1_783_540_000_123L },
                nonceFactory = { "nonce-abc-123456" },
            )

            client.revokeCurrentDevice("mobile-token")

            val expectedBodyHash = sha256Hex("{}".toByteArray(Charsets.UTF_8))
            assertEquals("POST", method.get())
            assertEquals("/api/mobile/me/revoke", path.get())
            assertEquals("Bearer mobile-token", authorization.get())
            assertEquals("v1", signatureVersion.get())
            assertEquals("device-123", deviceId.get())
            assertEquals("1783540000", timestamp.get())
            assertEquals("nonce-abc-123456", nonce.get())
            assertEquals(expectedBodyHash, bodySha256.get())
            assertEquals("fake-signature", signature.get())
            assertEquals(
                "v1\nPOST\n/api/mobile/me/revoke\n$expectedBodyHash\n1783540000\nnonce-abc-123456\ndevice-123",
                signer.lastCanonical,
            )
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `complete pairing sends device public key and signs first session lookup`() {
        val firstBody = AtomicReference("")
        val secondDeviceId = AtomicReference("")
        val signer = FakeMobileRequestSigner(publicKey = "PUBLIC_KEY_BASE64_VALUE_WITH_ENOUGH_LENGTH_1234567890")
        val server = ServerSocket(0, 2, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            repeat(2) { index ->
                server.accept().use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    val requestLine = reader.readLine().orEmpty()
                    val headers = mutableMapOf<String, String>()
                    var contentLength = 0
                    generateSequence { reader.readLine() }
                        .takeWhile { it.isNotEmpty() }
                        .forEach { header ->
                            val name = header.substringBefore(":").trim()
                            val value = header.substringAfter(":").trim()
                            headers[name.lowercase()] = value
                            if (name.equals("Content-Length", ignoreCase = true)) {
                                contentLength = value.toIntOrNull() ?: 0
                            }
                        }

                    if (index == 0) {
                        val chars = CharArray(contentLength)
                        reader.read(chars)
                        firstBody.set(String(chars))
                    } else {
                        assertEquals("GET /api/mobile/me HTTP/1.1", requestLine)
                        secondDeviceId.set(headers["x-dlaflow-device-id"].orEmpty())
                    }

                    val body = if (index == 0) {
                        """{"data":{"token":"mobile-token","device":{"id":"paired-device-7","name":"Telefon"}}}"""
                    } else {
                        """{"data":{"device":{"id":"paired-device-7","name":"Telefon"},"tenant":{"name":"Firma"},"user":{"email":"mobile@example.test"}}}"""
                    }.toByteArray(Charsets.UTF_8)
                    val responseHeaders = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().use { output ->
                        output.write(responseHeaders.toByteArray(Charsets.UTF_8))
                        output.write(body)
                    }
                }
            }
        }

        try {
            val client = MobileApiClient(
                baseUrl = "http://127.0.0.1:${server.localPort}",
                requestSigner = signer,
                nowMillis = { 1_783_540_000_123L },
                nonceFactory = { "nonce-pairing-123" },
                appVersionCode = 16,
                appVersionName = "0.4.2",
            )

            val session = client.completePairing("ABC-123", "Magazyn")

            val pairingBody = JSONObject(firstBody.get())
            assertEquals("Magazyn", pairingBody.getString("deviceName"))
            assertEquals(16, pairingBody.getInt("appVersionCode"))
            assertEquals("0.4.2", pairingBody.getString("appVersionName"))
            assertEquals(
                "PUBLIC_KEY_BASE64_VALUE_WITH_ENOUGH_LENGTH_1234567890",
                pairingBody.getString("requestSigningPublicKey"),
            )
            assertEquals("paired-device-7", secondDeviceId.get())
            assertEquals("paired-device-7", session.deviceId)
            assertEquals("mobile-token", session.token)
            assertEquals("", session.avatarUrl)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `push registration sends the current app version for an existing device`() {
        val requestBody = AtomicReference("")
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        val future = executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                reader.readLine()
                var contentLength = 0
                generateSequence { reader.readLine() }
                    .takeWhile { it.isNotEmpty() }
                    .forEach { header ->
                        if (header.startsWith("Content-Length:", ignoreCase = true)) {
                            contentLength = header.substringAfter(":").trim().toInt()
                        }
                    }
                val chars = CharArray(contentLength)
                reader.read(chars)
                requestBody.set(String(chars))
                val body = "{\"data\":{}}".toByteArray(Charsets.UTF_8)
                val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    output.write(body)
                }
            }
        }

        try {
            val client = MobileApiClient(
                baseUrl = "http://127.0.0.1:${server.localPort}",
                appVersionCode = 35,
                appVersionName = "0.7.7",
            )
            client.updatePushInstallation("token", "device-1", "fid-1")
            future.get(2, TimeUnit.SECONDS)

            val body = JSONObject(requestBody.get())
            assertEquals("fid-1", body.getString("installationId"))
            assertEquals(35, body.getInt("appVersionCode"))
            assertEquals("0.7.7", body.getString("appVersionName"))
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `first orders page requests exact category counts and preserves zero`() {
        withSingleJsonResponse(
            """{"data":[],"meta":{"filterCounts":{"all":42,"new":7,"toShip":8,"overdue":0}}}""",
        ) { client, requestPath ->
            val page = client.listOrders("synthetic-token", "", MobileOrderFilter.NEW)

            assertEquals("/api/mobile/orders?limit=20&offset=0&filter=new&includeCounts=true", requestPath.get())
            assertEquals(MobileOrderFilterCounts(42, 7, 8, 0), page.filterCounts)
        }
    }

    @Test
    fun `older orders API rejecting counts is retried without opt in and keeps counts unknown`() {
        val server = ServerSocket(0, 2, InetAddress.getByName("127.0.0.1")).apply { soTimeout = 2_000 }
        val executor = Executors.newSingleThreadExecutor()
        val paths = mutableListOf<String>()
        val responseFuture = executor.submit {
            listOf(
                "400 Bad Request" to """{"error":{"code":"VALIDATION_ERROR","message":"Invalid query"}}""",
                "200 OK" to """{"data":[],"meta":{"total":0}}""",
            ).forEach { (status, json) ->
                server.accept().use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    paths.add(reader.readLine().orEmpty().split(" ")[1])
                    generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                    val body = json.toByteArray(Charsets.UTF_8)
                    val headers = "HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().use { output ->
                        output.write(headers.toByteArray(Charsets.UTF_8))
                        output.write(body)
                    }
                }
            }
        }
        try {
            val page = MobileApiClient("http://127.0.0.1:${server.localPort}")
                .listOrders("synthetic-token", "", MobileOrderFilter.ALL)
            responseFuture.get(3, TimeUnit.SECONDS)

            assertEquals(
                listOf(
                    "/api/mobile/orders?limit=20&offset=0&includeCounts=true",
                    "/api/mobile/orders?limit=20&offset=0",
                ),
                paths,
            )
            assertNull(page.filterCounts)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `orders page parser preserves rows badges and pagination metadata`() {
        withSingleJsonResponse(
            """{
                "data":[{
                    "id":"order-1",
                    "orderNumber":"ORD-1001",
                    "amount":149.99,
                    "currency":"PLN",
                    "customer":"Jan Testowy",
                    "itemCount":2,
                    "status":"new",
                    "statusTone":"brand",
                    "statusColor":"#112233",
                    "paymentStatus":"paid",
                    "paymentTone":"success",
                    "createdAt":"2026-06-27T08:30:00.000Z",
                    "shippingDeadlineAt":"2026-06-28T16:00:00.000Z",
                    "shipmentStatus":"W trasie",
                    "shipmentStage":"transit",
                    "shippedAt":"2026-06-27T10:00:00.000Z",
                    "deliveredAt":"",
                    "items":[
                        {"name":"Produkt A","quantity":1,"sku":"SKU-A","image":"/api/mobile/products/media/a.webp"},
                        {"name":"Produkt B","quantity":2,"sku":"SKU-B","image":"/api/mobile/products/media/b.webp"}
                    ],
                    "badges":{"documents":1,"messages":2,"shipments":1}
                }],
                "meta":{"count":1,"limit":20,"offset":20,"nextOffset":"40","total":42}
            }""".trimIndent(),
        ) { client, requestPath ->
            val page = client.listOrders(
                token = "synthetic-token",
                search = "ORD 1001",
                filter = MobileOrderFilter.TO_SHIP,
                offset = 20,
            )

            assertEquals(
                "/api/mobile/orders?limit=20&offset=20&search=ORD+1001&filter=to-ship",
                requestPath.get(),
            )
            assertEquals(42, page.total)
            assertNull(page.filterCounts)
            assertEquals(40, page.nextOffset)
            assertEquals("ORD-1001", page.data.single().orderNumber)
            assertEquals(2, page.data.single().badges.messages)
            assertEquals("success", page.data.single().paymentTone)
            assertEquals("#112233", page.data.single().statusColor)
            assertEquals("2026-06-28T16:00:00.000Z", page.data.single().shippingDeadlineAt)
            assertEquals("W trasie", page.data.single().shipmentStatus)
            assertEquals("transit", page.data.single().shipmentStage)
            assertEquals("2026-06-27T10:00:00.000Z", page.data.single().shippedAt)
            assertEquals("", page.data.single().deliveredAt)
            assertEquals(
                listOf(
                    MobileOrderListProduct("/api/mobile/products/media/a.webp", "Produkt A", 1, "SKU-A"),
                    MobileOrderListProduct("/api/mobile/products/media/b.webp", "Produkt B", 2, "SKU-B"),
                ),
                page.data.single().productItems,
            )
        }
    }

    @Test
    fun `products page parser preserves gallery media when primary image is missing`() {
        withSingleJsonResponse(
            """{
                "data":[{
                    "id":"product-flowers",
                    "name":"Sztuczne kwiatki",
                    "grossPrice":12.5,
                    "stock":4,
                    "status":"ACTIVE",
                    "media":["/api/mobile/products/media/flowers.webp?variant=thumb"],
                    "image":"",
                    "thumbnailUrl":""
                }],
                "meta":{"total":1,"nextCursor":null,"canEdit":false}
            }""".trimIndent(),
        ) { client, requestPath ->
            val page = client.listProducts("synthetic-token", "", MobileProductFilter.ALL)

            assertEquals(
                "/api/mobile/products?limit=20&countMode=window&sort=id&direction=asc",
                requestPath.get(),
            )
            assertEquals(listOf("/api/mobile/products/media/flowers.webp?variant=thumb"), page.data.single().media)
            assertEquals("", page.data.single().thumbnailUrl)
        }
    }

    @Test
    fun `order detail parser applies safe defaults to partial response`() {
        withSingleJsonResponse(
            """{
                "data":{
                    "orderNumber":"ORD/1002",
                    "customer":{},
                    "delivery":{},
                    "payment":{},
                    "items":[{}]
                }
            }""".trimIndent(),
        ) { client, requestPath ->
            val detail = client.getOrder("synthetic-token", "ORD/1002")

            assertEquals("/api/mobile/orders/ORD%2F1002", requestPath.get())
            assertEquals("ORD/1002", detail.orderNumber)
            assertEquals("ORD/1002", detail.id)
            assertEquals("Klient", detail.customer.name)
            assertEquals("PLN", detail.payment.currency)
            assertEquals("neutral", detail.payment.tone)
            assertEquals("Produkt", detail.items.single().name)
            assertTrue(detail.documents.isEmpty())
            assertTrue(detail.shipments.isEmpty())
        }
    }

    @Test
    fun `message list parses bounded provider customer preview and cursor`() {
        withSingleJsonResponse(
            """{
                "data": {
                    "items": [{
                        "id": "thread-1",
                        "providerId": "allegro",
                        "integrationId": "connection-1",
                        "buyer": {"name": "Anna Kowalska", "login": "anna"},
                        "subject": "Pytanie",
                        "lastMessage": {"body": "Czy paczka wyjdzie dzisiaj?", "direction": "inbound", "messageAt": "2026-08-24T10:00:00Z"},
                        "lastMessageAt": "2026-08-24T10:00:00Z",
                        "messageCount": 3,
                        "orderLink": {"id": "12345", "orderId": "order-1"},
                        "readAt": null,
                        "status": "unread"
                    }],
                    "total": 1,
                    "nextCursor": "cursor-next",
                    "unreadCount": 1
                }
            }""".trimIndent(),
        ) { client, requestPath ->
            val page = client.listMessages("token", "Anna", "all", true, null, 99)

            assertEquals("/api/mobile/messages?limit=20&search=Anna&unreadOnly=true", requestPath.get())
            assertEquals("thread-1", page.items.single().id)
            assertEquals("allegro", page.items.single().providerId)
            assertEquals("Anna Kowalska", page.items.single().buyer.name)
            assertEquals("cursor-next", page.nextCursor)
            assertEquals("inbound", page.items.single().lastMessage?.direction)
            assertEquals("12345", page.items.single().orderLink?.id)
        }
    }

    @Test
    fun `message transport preserves utf8 Polish characters for the presentation mapper`() {
        withSingleJsonResponse(
            """{
                "data": {
                    "items": [{
                        "id": "thread-utf8",
                        "providerId": "allegro",
                        "integrationId": "connection-1",
                        "buyer": {"name": "Żółć", "login": "klient"},
                        "subject": "Pytanie o wysyłkę",
                        "lastMessage": {"body": "Dziękuję za pomoc", "direction": "inbound", "messageAt": "2026-08-24T10:00:00Z"},
                        "lastMessageAt": "2026-08-24T10:00:00Z",
                        "messageCount": 1,
                        "orderLink": null,
                        "readAt": null,
                        "status": "unread"
                    }],
                    "total": 1,
                    "nextCursor": null,
                    "unreadCount": 1
                }
            }""".trimIndent(),
        ) { client, _ ->
            val page = client.listMessages("token", "", "all", false, null, 20)

            assertEquals("Żółć", page.items.single().buyer.name)
            assertEquals("Pytanie o wysyłkę", page.items.single().subject)
            assertEquals("Dziękuję za pomoc", page.items.single().lastMessage?.body)
        }
    }

    @Test
    fun `message detail parses bounded messages attachments and cursor`() {
        withSingleJsonResponse(
            """{
                "data": {
                    "id": "thread/one",
                    "providerId": "gmail",
                    "integrationId": "connection-1",
                    "buyer": {"name": "Anna", "login": "anna", "email": "anna@example.test"},
                    "subject": "Temat",
                    "lastMessageAt": "2026-08-24T10:00:00Z",
                    "readAt": null,
                    "status": "unread",
                    "orderLink": null,
                    "relatedOffer": {
                        "offerId": "1234567890",
                        "title": "Bluza Classic",
                        "sku": "BLUZA-01",
                        "image": "/api/mobile/products/media/0123456789abcdef0123456789abcdef.webp?variant=thumb"
                    },
                    "customerContext": {"orderCount": 2, "totalOrderAmount": 99.5, "currency": "PLN", "customerSince": "2025-01-01", "activeConversationCount": 1},
                    "messages": [{
                        "id": "message-1",
                        "author": "Anna",
                        "direction": "inbound",
                        "body": "Treść",
                        "messageAt": "2026-08-24T10:00:00Z",
                        "status": "received",
                        "attachments": [{"id":"attachment-1","filename":"invoice.pdf","contentType":"application/pdf","size":12,"status":"ready","url":"/api/orders/messages/media/invoice.pdf"}]
                    }]
                },
                "meta": {"total": 1, "nextCursor": "detail-next"}
            }""".trimIndent(),
        ) { client, requestPath ->
            val detail = client.getMessageThread("token", "thread/one", "opaque cursor", 101)

            assertEquals("/api/mobile/messages/thread%2Fone?limit=100&cursor=opaque+cursor", requestPath.get())
            assertEquals("thread/one", detail.id)
            assertEquals("detail-next", detail.nextCursor)
            assertEquals("message-1", detail.messages.single().id)
            assertEquals("invoice.pdf", detail.messages.single().attachments.single().filename)
            assertEquals("/api/orders/messages/media/invoice.pdf", detail.messages.single().attachments.single().url)
            assertEquals(2, detail.customerContext?.orderCount)
            assertEquals("1234567890", detail.relatedOffer?.offerId)
            assertEquals("Bluza Classic", detail.relatedOffer?.title)
            assertEquals("BLUZA-01", detail.relatedOffer?.sku)
            assertEquals("/api/mobile/products/media/0123456789abcdef0123456789abcdef.webp?variant=thumb", detail.relatedOffer?.image)
        }
    }

    @Test
    fun `message detail bounds offer ids and rejects external related offer images`() {
        val oversizedOfferId = "o".repeat(150)
        val oversizedOfferTitle = "t".repeat(600)
        val oversizedOfferSku = "s".repeat(160)
        withSingleJsonResponse(
            """{"data":{"id":"thread-offer","relatedOffer":{"offerId":"$oversizedOfferId","title":"$oversizedOfferTitle","sku":"$oversizedOfferSku","image":"https://outside.example.test/api/mobile/products/media/pic.webp?variant=thumb"}}}""",
        ) { client, _ ->
            val relatedOffer = client.getMessageThread("token", "thread-offer", null, 20).relatedOffer

            assertEquals(128, relatedOffer?.offerId?.length)
            assertEquals(500, relatedOffer?.title?.length)
            assertEquals(128, relatedOffer?.sku?.length)
            assertNull(relatedOffer?.image)
        }
    }

    @Test
    fun `message detail keeps semantic tail when provider html exceeds reply limit`() {
        val providerBody = "<table data-style=\"${"x".repeat(2_200)}\"><tr><td>Wstęp</td></tr></table>" +
            "<p>Gratulacje, Kamilla_85 poleca zakupy u Ciebie.</p>" +
            "<p>Drewniany Bon na Pieniądze Prezent na Imieniny Urodziny 9x14cm</p>"
        val response = JSONObject()
            .put(
                "data",
                JSONObject()
                    .put("id", "thread-full-html")
                    .put("providerId", "gmail")
                    .put("integrationId", "connection-1")
                    .put("buyer", JSONObject().put("name", "Allegro").put("login", "powiadomienia@allegro.pl"))
                    .put("subject", "Ocena")
                    .put("lastMessageAt", "2026-09-16T18:33:47Z")
                    .put("readAt", JSONObject.NULL)
                    .put("status", "unread")
                    .put("orderLink", JSONObject.NULL)
                    .put("messages", JSONArray().put(
                        JSONObject()
                            .put("id", "message-full-html")
                            .put("author", "Allegro")
                            .put("direction", "inbound")
                            .put("body", providerBody)
                            .put("messageAt", "2026-09-16T18:33:47Z")
                            .put("status", "received")
                            .put("attachments", JSONArray()),
                    )),
            )
            .put("meta", JSONObject().put("total", 1).put("nextCursor", JSONObject.NULL))
            .toString()

        withSingleJsonResponse(response) { client, _ ->
            val detail = client.getMessageThread("token", "thread-full-html", null, 100)

            assertTrue(detail.messages.single().body.length > 2_000)
            assertTrue(detail.messages.single().body.contains("Drewniany Bon na Pieniądze Prezent na Imieniny Urodziny 9x14cm"))
            assertNull(detail.relatedOffer)
        }
    }

    @Test
    fun `message mutations use encoded thread paths and expose operation data`() {
        val responses = ArrayDeque(
            listOf(
                """{"data":{"operationId":"read-op","readAt":"2026-09-17T10:15:00Z","status":"read"}}""",
                """{"data":{"operationId":"refresh-op","queued":true,"status":"queued"}}""",
                """{"data":{"operationId":"reply-op","messageId":"message-1","queued":true,"duplicate":false,"status":"queued"}}""",
            ),
        )
        val requests = mutableListOf<String>()
        val server = ServerSocket(0, 3, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        val future = executor.submit {
            repeat(3) {
                server.accept().use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    requests += reader.readLine().orEmpty().split(" ").getOrElse(1) { "" }
                    generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                    val body = responses.removeFirst().toByteArray(Charsets.UTF_8)
                    val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().use { output -> output.write(headers.toByteArray(Charsets.UTF_8)); output.write(body) }
                }
            }
        }
        try {
            val client = MobileApiClient("http://127.0.0.1:${server.localPort}")
            val read = client.markMessageRead("token", "thread/one")
            assertEquals("read-op", read.operationId)
            assertEquals("2026-09-17T10:15:00Z", read.readAt)
            assertEquals("refresh-op", client.refreshMessageThread("token", "thread/one").operationId)
            assertEquals("reply-op", client.replyToMessageThread("token", "thread/one", " Odpowiedź ", "request-1").operationId)
            future.get(2, TimeUnit.SECONDS)
            assertEquals(
                listOf(
                    "/api/mobile/messages/thread%2Fone/read",
                    "/api/mobile/messages/thread%2Fone/refresh",
                    "/api/mobile/messages/thread%2Fone/reply",
                ),
                requests,
            )
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `bulk read signs queued operation and status polls with canonical partial result`() {
        val requestId = "2cda9335-b772-4f7c-95e0-b1f0c41056c2"
        val requestBody = JSONObject().put("requestId", requestId).toString()
        withMessageJsonResponses(listOf(
            "202 Accepted" to """{"data":{"queued":true,"operationId":"operation/one"}}""",
            "200 OK" to """{"data":{"status":"queued","result":null}}""",
            "200 OK" to """{"data":{"status":"running","result":null}}""",
            "200 OK" to """{"data":{"status":"completed","result":{"readCount":8,"failedCount":2,"readAt":"2026-12-13T12:00:00Z","unreadCount":3}}}""",
            "200 OK" to """{"data":{"status":"failed","result":null}}""",
        )) { client, requests, signer ->
            val queued = client.markAllMessagesRead("token", requestId)
            assertEquals("operation/one", queued.operationId)
            assertEquals("queued", queued.status)
            assertNull(queued.result)
            assertEquals("queued", client.getMessagesReadAllStatus("token", queued.operationId).status)
            assertEquals("running", client.getMessagesReadAllStatus("token", queued.operationId).status)
            val completed = client.getMessagesReadAllStatus("token", queued.operationId)
            assertEquals("completed", completed.status)
            val result = requireNotNull(completed.result)
            assertEquals(8, result.readCount)
            assertEquals(2, result.failedCount)
            assertEquals(3, result.unreadCount)
            assertEquals("2026-12-13T12:00:00Z", result.readAt)
            val failed = client.getMessagesReadAllStatus("token", queued.operationId)
            assertEquals("failed", failed.status)
            assertNull(failed.result)
            assertEquals("POST", requests.first().method)
            assertEquals(requestBody, requests.first().body)
            assertEquals("/api/mobile/messages/read-all", requests.first().path)
            assertEquals(4, requests.drop(1).count { it.method == "GET" && it.path == "/api/mobile/messages/read-all/operation%2Fone" })
            requests.forEachIndexed { index, request ->
                assertEquals("Bearer token", request.headers["authorization"])
                assertEquals("v1", request.headers["x-dlaflow-signature-version"])
                assertEquals("device-123", request.headers["x-dlaflow-device-id"])
                assertEquals("fake-signature", request.headers["x-dlaflow-signature"])
                assertEquals(sha256Hex(if (index == 0) requestBody.toByteArray() else byteArrayOf()), request.headers["x-dlaflow-body-sha256"])
            }
            assertEquals("v1\nGET\n/api/mobile/messages/read-all/operation%2Fone\n${sha256Hex(byteArrayOf())}\n1783540000\nnonce-abc-123456\ndevice-123", signer.lastCanonical)
        }
    }

    @Test
    fun `message read snapshots encode requested ids and preserve omitted deleted ids`() {
        val response = """{"data":{"items":[],"total":0,"unreadCount":0,"knownThreads":[{"id":"thread/one","readAt":"2026-12-13T12:00:00Z","status":"read"},{"id":"thread?two","readAt":null,"status":"unread"}]}}"""
        withMessageJsonResponses(listOf("200 OK" to response)) { client, requests, signer ->
            val page = client.listMessages("token", "", "all", true, null, 20, listOf("thread/one", "thread?two", "deleted"))
            val expectedPath = "/api/mobile/messages?limit=20&unreadOnly=true&knownThreadIds=thread%2Fone%2Cthread%3Ftwo%2Cdeleted"
            assertEquals(expectedPath, requests.single().path)
            val snapshots = requireNotNull(page.knownThreads)
            assertEquals(listOf("thread/one", "thread?two"), snapshots.map { it.id })
            assertEquals("read", snapshots.first().status)
            assertEquals("2026-12-13T12:00:00Z", snapshots.first().readAt)
            assertNull(snapshots.last().readAt)
            assertEquals("v1\nGET\n$expectedPath\n${sha256Hex(byteArrayOf())}\n1783540000\nnonce-abc-123456\ndevice-123", signer.lastCanonical)
        }
        withSingleJsonResponse("""{"data":{"items":[],"total":0,"unreadCount":0,"knownThreads":[]}}""") { client, _ ->
            assertEquals(emptyList<MobileMessageReadSnapshot>(), client.listMessages("token", "", "all", false, null, 20, listOf("deleted")).knownThreads)
        }
        withSingleJsonResponse("""{"data":{"items":[],"total":0,"unreadCount":0}}""") { client, _ ->
            assertNull(client.listMessages("token", "", "all", false, null, 20).knownThreads)
        }
    }

    @Test
    fun `bulk read retry preserves the same signed idempotency key`() {
        val response = "202 Accepted" to """{"data":{"queued":true,"operationId":"operation-1"}}"""
        val requestId = "2cda9335-b772-4f7c-95e0-b1f0c41056c2"
        withMessageJsonResponses(listOf(response, response)) { client, requests, _ ->
            assertEquals(client.markAllMessagesRead("token", requestId), client.markAllMessagesRead("token", requestId))
            assertEquals(2, requests.size)
            assertTrue(requests.all { JSONObject(it.body).getString("requestId") == requestId })
            assertEquals(requests.first().headers["x-dlaflow-body-sha256"], requests.last().headers["x-dlaflow-body-sha256"])
        }
    }

    @Test
    fun `bulk read rejects malformed typed results and never echoes response fields`() {
        listOf(
            """{"data":{"status":"unknown-private-value","result":null}}""",
            """{"data":{"status":"completed","result":null}}""",
            """{"data":{"status":"running","result":{"readCount":0,"failedCount":0,"readAt":null,"unreadCount":0}}}""",
            """{"data":{"status":"completed","result":{"readCount":"8","failedCount":0,"readAt":null,"unreadCount":0}}}""",
            """{"data":{"status":"completed","result":{"readCount":-1,"failedCount":0,"readAt":null,"unreadCount":0}}}""",
            """{"data":{"status":"completed","result":{"readCount":2147483648,"failedCount":0,"readAt":null,"unreadCount":0}}}""",
            """{"data":{"status":"completed","result":{"readCount":1.5,"failedCount":0,"readAt":null,"unreadCount":0}}}""",
            """{"data":{"status":"completed","result":{"readCount":1,"failedCount":0,"readAt":false,"unreadCount":0}}}""",
            """{"data":{"status":"completed","result":{"readCount":1,"failedCount":0,"readAt":"private-invalid-date","unreadCount":0}}}""",
            """{"data":{"status":"completed","result":{"readCount":1,"failedCount":0,"unreadCount":0}}}""",
        ).forEach { response ->
            withSingleJsonResponse(response) { client, _ ->
                val error = assertThrows(IllegalStateException::class.java) { client.getMessagesReadAllStatus("token", "operation-1") }
                assertEquals("Invalid mobile message response.", error.message)
            }
        }
        listOf(
            """{"data":{"queued":"true","operationId":"operation-1"}}""",
            """{"data":{"queued":false,"operationId":"operation-1"}}""",
            """{"data":{"queued":true,"operationId":""}}""",
        ).forEach { response ->
            withSingleJsonResponse(response) { client, _ ->
                val error = assertThrows(IllegalStateException::class.java) { client.markAllMessagesRead("token", "2cda9335-b772-4f7c-95e0-b1f0c41056c2") }
                assertEquals("Invalid mobile message response.", error.message)
            }
        }
        withSingleJsonResponse("""{"data":{"status":"completed","result":{"readCount":0,"failedCount":0,"readAt":null,"unreadCount":0}}}""") { client, _ ->
            assertNull(client.getMessagesReadAllStatus("token", "operation-1").result!!.readAt)
        }
    }

    @Test
    fun `message snapshot transport caps ids and rejects invalid or unrelated snapshots`() {
        val client = MobileApiClient("http://127.0.0.1:1")
        listOf("", " ", "x".repeat(201), "thread,other", "thread\nprivate").forEach { invalidId ->
            assertThrows(IllegalArgumentException::class.java) { client.getMessagesReadAllStatus("token", invalidId) }
            assertThrows(IllegalArgumentException::class.java) { client.listMessages("token", "", "all", false, null, 20, listOf(invalidId)) }
        }
        listOf("", " ", "not-a-uuid", "1-1-1-1-1", "x".repeat(121), "2cda9335-b772-4f7c-95e0-b1f0c41056c2\nprivate").forEach { invalidId ->
            assertThrows(IllegalArgumentException::class.java) { client.markAllMessagesRead("token", invalidId) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            client.listMessages("token", "", "all", false, null, 20, (1..101).map { "thread-$it" })
        }
        val tooMany = JSONArray().apply { repeat(101) { put(JSONObject().put("id", "thread-1").put("readAt", JSONObject.NULL).put("status", "read")) } }
        listOf(
            """[{"id":"foreign","readAt":null,"status":"read"}]""",
            """[{"id":"thread-1","readAt":null,"status":"read"},{"id":"thread-1","readAt":null,"status":"read"}]""",
            """[{"id":2,"readAt":null,"status":"read"}]""",
            """[{"id":"thread-1","readAt":null,"status":true}]""",
            """[{"id":"thread-1","status":"read"}]""",
            tooMany.toString(),
        ).forEach { snapshots ->
            withSingleJsonResponse("""{"data":{"items":[],"total":0,"unreadCount":0,"knownThreads":$snapshots}}""") { endpointClient, _ ->
                val error = assertThrows(IllegalStateException::class.java) {
                    endpointClient.listMessages("token", "", "all", false, null, 20, listOf("thread-1"))
                }
                assertEquals("Invalid mobile message response.", error.message)
            }
        }
        val ids = (1..100).map { "thread-$it" }
        val snapshots = JSONArray().apply { ids.forEach { put(JSONObject().put("id", it).put("readAt", JSONObject.NULL).put("status", "unread")) } }
        withSingleJsonResponse("""{"data":{"items":[],"total":0,"unreadCount":100,"knownThreads":$snapshots}}""") { endpointClient, _ ->
            assertEquals(100, endpointClient.listMessages("token", "", "all", false, null, 20, ids).knownThreads!!.size)
        }
    }

    @Test
    fun `message methods reject blank ids and invalid reply bodies`() {
        val client = MobileApiClient("http://127.0.0.1:1")
        assertThrows(IllegalArgumentException::class.java) { client.getMessageThread("token", " ", null, 1) }
        assertThrows(IllegalArgumentException::class.java) { client.markMessageRead("token", "") }
        assertThrows(IllegalArgumentException::class.java) { client.replyToMessageThread("token", "thread-1", " ", "request-1") }
        assertThrows(IllegalArgumentException::class.java) { client.replyToMessageThread("token", "thread-1", "x".repeat(2001), "request-1") }
    }

    private fun withSingleJsonResponse(
        responseJson: String,
        action: (MobileApiClient, AtomicReference<String>) -> Unit,
    ) {
        val requestPath = AtomicReference("")
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        val responseFuture = executor.submit {
            server.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                val requestLine = reader.readLine().orEmpty().split(" ")
                requestPath.set(requestLine.getOrElse(1) { "" })
                generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()

                val body = responseJson.toByteArray(Charsets.UTF_8)
                val headers = "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                socket.getOutputStream().use { output ->
                    output.write(headers.toByteArray(Charsets.UTF_8))
                    output.write(body)
                }
            }
        }

        try {
            action(MobileApiClient("http://127.0.0.1:${server.localPort}"), requestPath)
            responseFuture.get(2, TimeUnit.SECONDS)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    private data class CapturedMessageRequest(val method: String, val path: String, val headers: Map<String, String>, val body: String)

    private fun withMessageJsonResponses(
        responses: List<Pair<String, String>>,
        action: (MobileApiClient, List<CapturedMessageRequest>, FakeMobileRequestSigner) -> Unit,
    ) {
        val requests = mutableListOf<CapturedMessageRequest>()
        val server = ServerSocket(0, responses.size, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        val future = executor.submit {
            responses.forEach { (status, response) ->
                server.accept().use { socket ->
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream(), Charsets.UTF_8))
                    val requestLine = reader.readLine().orEmpty().split(" ")
                    val requestHeaders = generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }
                        .associate { it.substringBefore(":").lowercase(java.util.Locale.ROOT) to it.substringAfter(":").trim() }
                    val body = CharArray(requestHeaders["content-length"]?.toInt() ?: 0)
                    var offset = 0
                    while (offset < body.size) {
                        val count = reader.read(body, offset, body.size - offset)
                        check(count > 0)
                        offset += count
                    }
                    requests += CapturedMessageRequest(requestLine[0], requestLine[1], requestHeaders, String(body))
                    val bytes = response.toByteArray(Charsets.UTF_8)
                    val headers = "HTTP/1.1 $status\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                    socket.getOutputStream().use { output -> output.write(headers.toByteArray()); output.write(bytes) }
                }
            }
        }
        try {
            val signer = FakeMobileRequestSigner()
            action(MobileApiClient(
                baseUrl = "http://127.0.0.1:${server.localPort}",
                requestSigner = signer,
                deviceIdProvider = { "device-123" },
                nowMillis = { 1_783_540_000_123L },
                nonceFactory = { "nonce-abc-123456" },
            ), requests, signer)
            future.get(2, TimeUnit.SECONDS)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    private class FakeMobileRequestSigner(
        private val publicKey: String = "PUBLIC_KEY_BASE64_VALUE_WITH_ENOUGH_LENGTH",
    ) : MobileRequestSigner {
        var lastCanonical: String = ""

        override fun publicKeySpkiBase64(): String = publicKey

        override fun sign(canonical: String): String {
            lastCanonical = canonical
            return "fake-signature"
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        return MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { byte -> "%02x".format(byte) }
    }
}
