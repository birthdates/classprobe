package io.github.birthdates.classprobe.server

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import io.github.birthdates.classprobe.demo.DemoFixtures
import io.github.birthdates.classprobe.diff.ApiDiffEngine
import io.github.birthdates.classprobe.json.JsonWriter
import io.github.birthdates.classprobe.parser.ClassFileParser
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets

class StudioServer(private val port: Int = 8484) {

    private var server: HttpServer? = null

    fun start(block: Boolean = true) {
        val srv = HttpServer.create(InetSocketAddress(port), 0)
        srv.createContext("/api/health") { ex ->
            sendJson(ex, 200, """{"status":"ok","tool":"classprobe","version":"1.0.0"}""")
        }
        srv.createContext("/api/demo") { ex ->
            val report = DemoFixtures.loadDemoReport()
            val classes = DemoFixtures.loadDemoClasses()
            val classesJson = classes.joinToString(",") { JsonWriter.writeClassSnapshot(it, includeInstructions = true) }
            val body = """{"report":${JsonWriter.writeReport(report)},"classes":[$classesJson]}"""
            sendJson(ex, 200, body)
        }
        srv.createContext("/api/inspect") { ex ->
            if (ex.requestMethod != "POST") {
                sendJson(ex, 405, """{"error":"Use POST with raw .class bytes"}""")
                return@createContext
            }
            try {
                val bytes = ex.requestBody.readBytes()
                val snap = ClassFileParser.parseBytes(bytes)
                sendJson(ex, 200, JsonWriter.writeClassSnapshot(snap, includeInstructions = true))
            } catch (t: Throwable) {
                sendJson(ex, 400, """{"error":"${JsonWriter.escape(t.message ?: "Invalid class file")}"}""")
            }
        }
        srv.createContext("/") { ex ->
            val path = ex.requestURI.path
            val resourcePath = when (path) {
                "/", "/index.html" -> "/web/index.html"
                "/styles.css" -> "/web/styles.css"
                "/app.js" -> "/web/app.js"
                else -> "/web/index.html"
            }
            val stream = StudioServer::class.java.getResourceAsStream(resourcePath)
            if (stream == null) {
                sendText(ex, 404, "Not found", "text/plain")
                return@createContext
            }
            val contentType = when {
                resourcePath.endsWith(".css") -> "text/css; charset=utf-8"
                resourcePath.endsWith(".js") -> "application/javascript; charset=utf-8"
                else -> "text/html; charset=utf-8"
            }
            val bytes = stream.use { it.readBytes() }
            ex.responseHeaders.add("Content-Type", contentType)
            ex.sendResponseHeaders(200, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }
        srv.executor = null
        srv.start()
        server = srv
        println("classprobe studio running at http://localhost:$port")
        if (block) {
            Thread.currentThread().join()
        }
    }

    fun stop() {
        server?.stop(0)
        server = null
    }

    private fun sendJson(ex: HttpExchange, code: Int, json: String) {
        sendText(ex, code, json, "application/json; charset=utf-8")
    }

    private fun sendText(ex: HttpExchange, code: Int, text: String, contentType: String) {
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        ex.responseHeaders.add("Content-Type", contentType)
        ex.responseHeaders.add("Access-Control-Allow-Origin", "*")
        ex.sendResponseHeaders(code, bytes.size.toLong())
        ex.responseBody.use { it.write(bytes) }
    }
}
