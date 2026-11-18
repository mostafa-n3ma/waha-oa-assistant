package com.mostafanema.wahaoa.signedforms

import com.mostafanema.wahaoa.data.network.GatewayOaHealthProbe
import com.mostafanema.wahaoa.data.remote.GatewayDeviceService
import com.mostafanema.wahaoa.domain.gateway.GatewayHealth
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Temporary host for presence until the standalone Windows gateway is introduced. */
class WindowsGatewayPresence(
    private val devices: GatewayDeviceService,
    private val probe: GatewayOaHealthProbe,
    private val isBusy: () -> Boolean,
) {
    @Volatile private var health = GatewayHealth()
    private val checkMutex = Mutex()
    private val deviceId by lazy {
        val file = File(System.getProperty("user.home"), ".waha-oa-assistant/gateway-device-id")
        file.parentFile.mkdirs()
        // The Signed Forms app is the single reporting host on this installation.
        if (!file.exists()) file.writeText(UUID.randomUUID().toString())
        UUID.fromString(file.readText().trim()).toString()
    }

    fun start(scope: CoroutineScope) {
        scope.launch {
            while (isActive) {
                try {
                    devices.report(
                        deviceId,
                        System.getenv("COMPUTERNAME")?.takeIf(String::isNotBlank) ?: "Windows gateway",
                        System.getProperty("waha.app.version", "1.0.0"),
                        health.copy(busy = isBusy()),
                    )
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Keep checking; server heartbeat expiry marks us offline during failures.
                    // Do not log API errors that could contain shared-session data.
                }
                delay(20_000)
            }
        }
    }

    suspend fun refresh() = checkMutex.withLock {
        if (isBusy()) return@withLock
        health = try {
            probe.check()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            GatewayHealth(errorCode = "CHECK_FAILED")
        }
    }
}
