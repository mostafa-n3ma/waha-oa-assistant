package com.mostafanema.wahaoa.tracking.website

import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.Properties
import java.io.File

fun main() {
    val port = System.getenv("WAHA_TRACKING_PORT")?.toIntOrNull() ?: 8080
    val host = System.getenv("WAHA_TRACKING_HOST") ?: "127.0.0.1"
    val page = checkNotNull(object {}.javaClass.getResourceAsStream("/web/index.html")) {
        "Tracking website resources are missing"
    }.use { it.readBytes() }
    val adminPage = checkNotNull(object {}.javaClass.getResourceAsStream("/web/employees.html")).use { it.readBytes() }
    val firebaseConfig = checkNotNull(object {}.javaClass.getResourceAsStream("/web/firebase-config.json")).use { it.readBytes() }
    val resources = listOf("requests.html", "portal.js", "requests.js", "admin-session.js", "i18n.js", "period.js").associateWith { name ->
        checkNotNull(object {}.javaClass.getResourceAsStream("/web/$name")).use { it.readBytes() }
    }
    val properties = Properties().apply {
        val config = File("waha_duties_planner/supabase/planner.local.properties").takeIf { it.isFile }
            ?: File("../waha_duties_planner/supabase/planner.local.properties")
        if (config.isFile) config.inputStream().use { load(it) }
    }
    val url = System.getenv("SUPABASE_URL") ?: properties.getProperty("SUPABASE_URL", "")
    val key = System.getenv("SUPABASE_PUBLISHABLE_KEY") ?: properties.getProperty("SUPABASE_PUBLISHABLE_KEY", "")
    // Only the public project URL and publishable key are exposed. RLS controls access.
    val configPage = "supabase-url=$url\nsupabase-key=$key".toByteArray()
    val server = HttpServer.create(InetSocketAddress(host, port), 0)
    server.createContext("/") { exchange ->
        val path = exchange.requestURI.path
        val (status, contentType, body) = when {
            exchange.requestMethod != "GET" -> Triple(405, "text/plain", "Method not allowed".toByteArray())
            path == "/" -> Triple(200, "text/html; charset=utf-8", page)
            path == "/admin/employees" -> Triple(200, "text/html; charset=utf-8", adminPage)
            path == "/admin/requests" -> Triple(200, "text/html; charset=utf-8", resources.getValue("requests.html"))
            path in listOf("/portal.js", "/requests.js", "/admin-session.js", "/i18n.js", "/period.js") -> Triple(200, "text/javascript; charset=utf-8", resources.getValue(path.drop(1)))
            path == "/firebase-config.json" -> Triple(200, "application/json", firebaseConfig)
            path == "/api/public-config" -> Triple(200, "text/plain; charset=utf-8", configPage)
            path == "/api/health" -> Triple(200, "application/json", "{\"status\":\"ok\",\"accessMethod\":\"admin_approval\"}".toByteArray())
            else -> Triple(404, "text/plain", "Not found".toByteArray())
        }
        exchange.responseHeaders.set("Content-Type", contentType)
        exchange.responseHeaders.set("Cache-Control", "no-store")
        exchange.responseHeaders.set("X-Content-Type-Options", "nosniff")
        exchange.sendResponseHeaders(status, body.size.toLong())
        exchange.responseBody.use { it.write(body) }
        exchange.close()
    }
    Runtime.getRuntime().addShutdownHook(Thread { server.stop(0) })
    server.start()
    println("Waha Tracking Board: http://$host:$port")
}
