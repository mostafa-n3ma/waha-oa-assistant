package com.mostafanema.wahaoa.signedforms

import com.mostafanema.wahaoa.data.remote.OaSessionSyncService
import com.mostafanema.wahaoa.data.remote.GatewayDeviceService
import com.mostafanema.wahaoa.data.remote.OaSubmissionRequest
import com.mostafanema.wahaoa.domain.datasource.CookieSessionDataSource
import com.mostafanema.wahaoa.domain.model.ApplicationBucket
import com.mostafanema.wahaoa.domain.repository.ApplicationRepository
import com.mostafanema.wahaoa.domain.repository.AuthRepository
import com.mostafanema.wahaoa.domain.usecase.RestoreSharedOaSessionUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.context.GlobalContext

/** Polls only while the interactive Windows desktop app is running. */
class WindowsSubmissionQueueWorker(private val submitter: WindowsOaSubmitCoordinator) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val drainMutex = Mutex()
    @Volatile private var busy = false

    fun start() {
        val koin = GlobalContext.get()
        val devices = koin.get<GatewayDeviceService>()
        val presence = WindowsGatewayPresence(
            devices, koin.get(),
            isBusy = { busy },
        )
        presence.start(scope)
        scope.launch {
            val queue = koin.get<OaSessionSyncService>()
            while (isActive) {
                try {
                    devices.listenForWorkOrSessionChanges {
                        presence.refresh()
                        drainQueue(queue)
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    System.err.println("OA submission notification disconnected: ${error.message}")
                }
                delay(30_000)
            }
        }
        scope.launch {
            val queue = GlobalContext.get().get<OaSessionSyncService>()
            while (isActive) {
                try {
                    presence.refresh()
                    drainQueue(queue)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    System.err.println("OA submission recovery check failed: ${error.message}")
                }
                delay(60_000)
            }
        }
    }

    private suspend fun drainQueue(queue: OaSessionSyncService) = drainMutex.withLock {
        val workerName = System.getenv("COMPUTERNAME")?.takeIf(String::isNotBlank)
            ?: "Windows Signed Forms"
        while (true) {
            val request = queue.claimNextSubmission(workerName) ?: break
            busy = true
            try {
                process(request, queue)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                System.err.println("OA submission ${request.runId} needs attention: ${error.message}")
            } finally {
                busy = false
            }
        }
    }

    private suspend fun process(request: OaSubmissionRequest, queue: OaSessionSyncService) {
        val preflight = runCatching {
            val koin = GlobalContext.get()
            val local = koin.get<CookieSessionDataSource>()
            val current = local.getSession()
            require(current == null || current.username.equals(request.oaUsername, ignoreCase = true)) {
                "Windows is signed in to another OA account. Sign in as ${request.oaUsername}."
            }
            if (current == null || !koin.get<AuthRepository>().isSessionValid()) {
                require(koin.get<RestoreSharedOaSessionUseCase>()(request.oaUsername)) {
                    "No valid shared OA session for ${request.oaUsername}."
                }
            }
            val applications = koin.get<ApplicationRepository>()
            applications.syncApplications().getOrThrow()
            applications.observeApplications().first().firstOrNull {
                it.runId == request.runId &&
                    it.flowId == request.flowId &&
                    it.bucket == ApplicationBucket.TODO &&
                    it.sourceAccountUsername.equals(request.oaUsername, ignoreCase = true)
            } ?: error("Draft ${request.runId} is no longer in the OA TODO list.")
        }
        val fresh = preflight.getOrElse { error ->
            queue.finishSubmission(request.id, "needs_review", error.message ?: "OA preflight failed.")
            return
        }
        val submitted = runCatching { submitter.submitClaimed(fresh) }
        queue.finishSubmission(
            request.id,
            if (submitted.isSuccess) "succeeded" else "needs_review",
            submitted.exceptionOrNull()?.message,
        )
        submitted.getOrThrow()
    }
}
