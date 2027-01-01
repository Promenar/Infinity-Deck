package com.promenar.infinity.data.remote

import com.promenar.infinity.data.inference.InferenceLedger
import com.promenar.infinity.data.inference.currentInference
import com.promenar.infinity.data.proxy.BuiltInProxyEndpoint
import com.promenar.infinity.data.proxy.BuiltInProxyRouting
import com.promenar.infinity.data.tailnet.DisabledTailnetRouting
import com.promenar.infinity.data.tailnet.TailnetRouting
import com.sun.net.httpserver.HttpServer
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.*

class RuntimeNetworkRouteTest {
    @Test fun concurrentRequestsUseTheirOwnConnectionIncludingPoolReuse() = runBlocking {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            exchange.sendResponseHeaders(200, 2)
            exchange.responseBody.use { it.write("ok".toByteArray()) }
        }
        server.start()
        try {
            val local = Proxy(Proxy.Type.HTTP, server.address)
            val tail = object : TailnetRouting by DisabledTailnetRouting {
                override fun isTailnetHost(host: String) = host == "peer.ts.net"
                override fun agentProxy() = local
                override val proxySelector = object : ProxySelector() {
                    override fun select(uri: URI) = listOf(if (isTailnetHost(uri.host)) local else Proxy.NO_PROXY)
                    override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: java.io.IOException?) = Unit
                }
            }
            val proxy = object : BuiltInProxyRouting {
                override val endpoint = MutableStateFlow<BuiltInProxyEndpoint?>(
                    BuiltInProxyEndpoint(server.address.port, "test", "test"),
                )
            }
            ModelHttp.install({ tail }, { null }, { proxy })
            ModelHttp.client().use { client ->
                suspend fun observe(host: String, viaProxy: Boolean): String? {
                    val ledger = InferenceLedger()
                    val attempt = ledger.start(model = "test-model", local = false)
                    try {
                        withContext(currentInference.asContextElement(attempt)) {
                            client.get("http://$host/") { routeViaBuiltInProxy(viaProxy, "test") }.bodyAsText()
                        }
                        return ledger.latestCloud()?.route
                    } finally {
                        attempt.finish()
                    }
                }
                repeat(2) {
                    val system = async { observe("127.0.0.1:${server.address.port}", true) }
                    val tunnel = async { observe("peer.ts.net", true) }
                    val builtin = async { observe("public.invalid", true) }
                    assertEquals("系统网络", system.await())
                    assertEquals("Tailscale", tunnel.await())
                    assertEquals("mihomo", builtin.await())
                }
            }
        } finally {
            ModelHttp.install({ DisabledTailnetRouting }) { null }
            server.stop(0)
        }
    }
}
