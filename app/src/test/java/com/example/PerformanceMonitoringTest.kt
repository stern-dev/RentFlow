package com.example

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.performance.PerformanceMonitor
import com.example.domain.model.UserRole
import com.example.ui.performance.ReportRentFlowStartupReady
import com.example.ui.performance.TrackScreenPerformance
import com.example.ui.theme.RentFlowTheme
import com.example.ui.viewmodel.UiState
import com.example.ui.viewmodel.asUiState
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.perf.FirebasePerformance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PerformanceMonitoringTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun resetMonitor() {
        PerformanceMonitor.resetForTesting()
    }

    @Test
    fun `cold start lifecycle records rentflow_cold_start once with attributes and metric`() {
        PerformanceMonitor.recordColdStartActivityCreated(
            hasDeepLink = true,
            hasSharedIntent = false
        )
        PerformanceMonitor.recordFirstMeaningfulScreenRendered(
            screenName = "landlord_dashboard",
            roleName = UserRole.LANDLORD.name,
            isAuthenticated = true
        )
        // Subsequent invocations within the same process session must be ignored
        PerformanceMonitor.recordFirstMeaningfulScreenRendered(
            screenName = "tenant_dashboard",
            roleName = UserRole.TENANT.name,
            isAuthenticated = true
        )

        val coldStarts = PerformanceMonitor.recentEventsSnapshot()
            .filter { it.traceName == "rentflow_cold_start" }
        assertEquals(1, coldStarts.size)
        val event = coldStarts.single()
        assertEquals("true", event.attributes["has_deep_link"])
        assertEquals("false", event.attributes["has_shared_intent"])
        assertEquals("landlord_dashboard", event.attributes["entry_screen"])
        assertEquals("LANDLORD", event.attributes["role"])
        assertEquals("true", event.attributes["authenticated"])
        assertTrue((event.metrics["cold_start_ms"] ?: -1L) >= 0L)
    }

    @Test
    fun `trace sanitization enforces Firebase naming rules and attribute caps`() {
        val cleanName = PerformanceMonitor.sanitizeTraceName("___bad trace name!" + "x".repeat(120))
        assertTrue(cleanName.length <= 100)
        assertTrue(!cleanName.startsWith("_"))
        assertTrue(cleanName.matches(Regex("^[a-zA-Z0-9_\\-]+$")))

        val trace = PerformanceMonitor.startTrace(
            name = "_custom_op",
            attributes = mapOf(
                "k1" to "v1",
                "k2" to "v2",
                "k3" to "v3",
                "k4" to "v4",
                "k5" to "v5",
                "k6_overflow" to "v6"
            )
        )
        trace.stop()

        val recorded = PerformanceMonitor.recentEventsSnapshot().last()
        assertEquals("custom_op", recorded.traceName)
        assertEquals(5, recorded.attributes.size)
        assertTrue(!recorded.attributes.containsKey("k6_overflow"))
    }

    @Test
    fun `screen render summary classifies smooth, moderate, and heavy jank across roles`() {
        PerformanceMonitor.recordScreenRenderFrameSummary(
            screenName = "landlord_dashboard",
            roleName = UserRole.LANDLORD.name,
            totalFrames = 100L,
            slowFrames = 5L,
            frozenFrames = 0L,
            activeDurationMs = 4200L
        )
        PerformanceMonitor.recordScreenRenderFrameSummary(
            screenName = "tenant_payments",
            roleName = UserRole.TENANT.name,
            totalFrames = 100L,
            slowFrames = 25L,
            frozenFrames = 0L,
            activeDurationMs = 3100L
        )
        PerformanceMonitor.recordScreenRenderFrameSummary(
            screenName = "admin_overview",
            roleName = UserRole.ADMIN.name,
            totalFrames = 80L,
            slowFrames = 4L,
            frozenFrames = 1L,
            activeDurationMs = 2500L
        )

        val renderEvents = PerformanceMonitor.recentEventsSnapshot()
            .filter { it.traceName == "rentflow_screen_render" }
        assertEquals(3, renderEvents.size)
        assertEquals("smooth", renderEvents[0].attributes["jank_level"])
        assertEquals("LANDLORD", renderEvents[0].attributes["role"])
        assertEquals("moderate", renderEvents[1].attributes["jank_level"])
        assertEquals("TENANT", renderEvents[1].attributes["role"])
        assertEquals("heavy", renderEvents[2].attributes["jank_level"])
        assertEquals("ADMIN", renderEvents[2].attributes["role"])
    }

    @Test
    fun `traceResultOperation and traceOperation record success, failure, error, and cancellation`() = runTest {
        val okRes = PerformanceMonitor.traceResultOperation("net_fs_submit_payment") {
            Result.success("pay_1")
        }
        assertTrue(okRes.isSuccess)

        val failRes = PerformanceMonitor.traceResultOperation<String>("net_fs_verify_payment") {
            Result.failure(IllegalStateException("mismatch"))
        }
        assertTrue(failRes.isFailure)

        var caughtRuntime = false
        try {
            PerformanceMonitor.traceOperation("net_ai_maintenance_triage") {
                throw IllegalArgumentException("bad input")
            }
        } catch (_: IllegalArgumentException) {
            caughtRuntime = true
        }
        assertTrue(caughtRuntime)

        var caughtCancel = false
        try {
            PerformanceMonitor.traceOperation("net_places_autocomplete") {
                throw CancellationException("job cancelled")
            }
        } catch (_: CancellationException) {
            caughtCancel = true
        }
        assertTrue(caughtCancel)

        val events = PerformanceMonitor.recentEventsSnapshot()
        assertEquals("success", events.first { it.traceName == "net_fs_submit_payment" }.attributes["status"])
        assertEquals("failure", events.first { it.traceName == "net_fs_verify_payment" }.attributes["status"])
        assertEquals("error", events.first { it.traceName == "net_ai_maintenance_triage" }.attributes["status"])
        assertEquals("cancelled", events.first { it.traceName == "net_places_autocomplete" }.attributes["status"])
    }

    @Test
    fun `Flow asUiState records firestore_stream_first_sync once for multi-emission, empty, error, and cancel`() = runTest {
        val multiValues = flowOf("snap1", "snap2", "snap3")
            .asUiState(tag = "LandlordVM", fallbackError = "Failed")
            .toList()
        assertEquals(3, multiValues.size)
        assertTrue(multiValues.all { it is UiState.Success })

        val emptyValues = emptyFlow<String>()
            .asUiState(tag = "TenantVM", fallbackError = "Failed")
            .toList()
        assertTrue(emptyValues.isEmpty())

        val errValues = flow<String> {
            throw FirebaseFirestoreException("Offline", FirebaseFirestoreException.Code.UNAVAILABLE)
        }.asUiState(tag = "OperationsVM", fallbackError = "Network failed").toList()
        assertEquals(1, errValues.size)
        assertTrue(errValues.single() is UiState.Error)

        var cancelPropagated = false
        try {
            flow<String> { throw CancellationException("scope disposed") }
                .asUiState(tag = "AdminVM", fallbackError = "Cancelled")
                .toList()
        } catch (_: CancellationException) {
            cancelPropagated = true
        }
        assertTrue(cancelPropagated)

        val syncEvents = PerformanceMonitor.recentEventsSnapshot()
            .filter { it.traceName == "firestore_stream_first_sync" }
        assertEquals(4, syncEvents.size)
        assertEquals("LandlordVM", syncEvents[0].attributes["vm_scope"])
        assertEquals("success", syncEvents[0].attributes["status"])
        assertEquals("TenantVM", syncEvents[1].attributes["vm_scope"])
        assertEquals("empty", syncEvents[1].attributes["status"])
        assertEquals("OperationsVM", syncEvents[2].attributes["vm_scope"])
        assertEquals("error", syncEvents[2].attributes["status"])
        assertEquals("AdminVM", syncEvents[3].attributes["vm_scope"])
        assertEquals("cancelled", syncEvents[3].attributes["status"])
    }

    @Test
    fun `Compose TrackScreenPerformance and ReportRentFlowStartupReady track role switches cleanly`() {
        PerformanceMonitor.recordColdStartActivityCreated(hasDeepLink = false, hasSharedIntent = false)
        var currentRole by mutableStateOf(UserRole.LANDLORD)
        var currentScreen by mutableStateOf("landlord_dashboard")

        composeTestRule.setContent {
            RentFlowTheme {
                ReportRentFlowStartupReady(
                    ready = true,
                    entryScreen = currentScreen,
                    roleName = currentRole.name,
                    isAuthenticated = true
                )
                TrackScreenPerformance(
                    screenName = currentScreen,
                    roleName = currentRole.name
                )
                Text("Screen: $currentScreen")
            }
        }
        composeTestRule.waitForIdle()

        currentRole = UserRole.TENANT
        currentScreen = "tenant_dashboard"
        composeTestRule.waitForIdle()

        currentRole = UserRole.MAINTENANCE_STAFF
        currentScreen = "staff_jobs"
        composeTestRule.waitForIdle()

        currentRole = UserRole.ADMIN
        currentScreen = "admin_overview"
        composeTestRule.waitForIdle()

        val events = PerformanceMonitor.recentEventsSnapshot()
        assertTrue(events.any { it.traceName == "rentflow_cold_start" && it.attributes["entry_screen"] == "landlord_dashboard" })
        val launches = events.filter { it.traceName == "rentflow_screen_launch" }
        assertTrue(launches.any { it.attributes["role"] == "LANDLORD" && it.attributes["screen"] == "landlord_dashboard" })
        assertTrue(launches.any { it.attributes["role"] == "TENANT" && it.attributes["screen"] == "tenant_dashboard" })
        assertTrue(launches.any { it.attributes["role"] == "MAINTENANCE_STAFF" && it.attributes["screen"] == "staff_jobs" })
        assertTrue(launches.any { it.attributes["role"] == "ADMIN" && it.attributes["screen"] == "admin_overview" })

        val renders = events.filter { it.traceName == "rentflow_screen_render" }
        assertTrue(renders.any { it.attributes["role"] == "LANDLORD" })
        assertTrue(renders.any { it.attributes["role"] == "TENANT" })
        assertTrue(renders.any { it.attributes["role"] == "MAINTENANCE_STAFF" })
    }

    @Test
    fun `FirebasePerformance SDK class is linked on classpath`() {
        assertNotNull(FirebasePerformance::class.java)
    }
}
