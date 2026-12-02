package com.example

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.domain.finance.ReportExporter
import com.example.domain.model.UserRole
import com.example.ui.components.supportsHardwareGlassBlur
import com.example.ui.media.DocumentScanProcessor
import com.example.ui.media.MaintenancePhotoProcessor
import com.example.ui.viewmodel.RoleScopePolicy
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import kotlin.math.max

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionReadinessAuditTest {

    @Test
    fun `RoleScopePolicy isolates ViewModel subscriptions strictly by active role`() {
        assertTrue(RoleScopePolicy.shouldCollectLandlord(UserRole.LANDLORD))
        assertTrue(RoleScopePolicy.shouldCollectLandlord(UserRole.PROPERTY_MANAGER))
        assertFalse(RoleScopePolicy.shouldCollectLandlord(UserRole.TENANT))
        assertFalse(RoleScopePolicy.shouldCollectLandlord(UserRole.MAINTENANCE_STAFF))
        assertFalse(RoleScopePolicy.shouldCollectLandlord(UserRole.ADMIN))

        assertTrue(RoleScopePolicy.shouldCollectTenant(UserRole.TENANT))
        assertFalse(RoleScopePolicy.shouldCollectTenant(UserRole.LANDLORD))
        assertFalse(RoleScopePolicy.shouldCollectTenant(UserRole.MAINTENANCE_STAFF))

        assertTrue(RoleScopePolicy.shouldCollectAdmin(UserRole.ADMIN))
        assertFalse(RoleScopePolicy.shouldCollectAdmin(UserRole.LANDLORD))
        assertFalse(RoleScopePolicy.shouldCollectAdmin(UserRole.TENANT))

        assertTrue(RoleScopePolicy.shouldCollectDiscovery(UserRole.TENANT, landlordViewingPublicListings = false))
        assertFalse(RoleScopePolicy.shouldCollectDiscovery(UserRole.LANDLORD, landlordViewingPublicListings = false))
        assertTrue(RoleScopePolicy.shouldCollectDiscovery(UserRole.LANDLORD, landlordViewingPublicListings = true))
        assertFalse(RoleScopePolicy.shouldCollectDiscovery(UserRole.ADMIN, landlordViewingPublicListings = true))

        assertFalse(
            RoleScopePolicy.shouldCollectFinanceChannels(
                role = UserRole.MAINTENANCE_STAFF,
                showPaymentMethodsOverlay = false,
                showMpesaReconcileOverlay = false,
                currentRoute = "staff_jobs",
                hasPendingSharedSms = false
            )
        )
        assertTrue(
            RoleScopePolicy.shouldCollectFinanceChannels(
                role = UserRole.MAINTENANCE_STAFF,
                showPaymentMethodsOverlay = false,
                showMpesaReconcileOverlay = false,
                currentRoute = "profile",
                hasPendingSharedSms = false
            )
        )
    }

    @Test
    fun `data URI image decoders bound oversized bitmaps to safe dimensions`() {
        val oversized = Bitmap.createBitmap(2200, 1600, Bitmap.Config.ARGB_8888)
        Canvas(oversized).drawColor(Color.rgb(22, 68, 128))
        val out = ByteArrayOutputStream()
        oversized.compress(Bitmap.CompressFormat.JPEG, 70, out)
        oversized.recycle()
        val dataUri = "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

        val maintImage = MaintenancePhotoProcessor.decodeDataUriToImageBitmap(dataUri)
        assertNotNull(maintImage)
        assertTrue(max(maintImage!!.width, maintImage.height) <= 1280)

        val scanBitmap = DocumentScanProcessor.decodeDataUriToBitmap(dataUri)
        assertNotNull(scanBitmap)
        assertTrue(max(scanBitmap!!.width, scanBitmap.height) <= 1600)
        scanBitmap.recycle()

        val sigBitmap = ReportExporter.decodeSignatureDataUri(dataUri)
        assertNotNull(sigBitmap)
        assertTrue(max(sigBitmap!!.width, sigBitmap.height) <= 640)
        sigBitmap.recycle()
    }

    @Test
    fun `manifest disables backup, omits prohibited storage permissions, and follows Play title rules`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val appFlags = context.applicationInfo.flags
        assertEquals(0, appFlags and ApplicationInfo.FLAG_ALLOW_BACKUP)

        @Suppress("DEPRECATION")
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse(requested.contains(Manifest.permission.READ_EXTERNAL_STORAGE))
        assertFalse(requested.contains(Manifest.permission.WRITE_EXTERNAL_STORAGE))
        assertFalse(requested.contains("android.permission.READ_MEDIA_IMAGES"))
        assertFalse(requested.contains("android.permission.READ_MEDIA_VIDEO"))

        val appTitle = context.getString(R.string.app_name)
        assertTrue(appTitle.length in 1..30)
        assertFalse(appTitle.contains("Free", ignoreCase = true))
        assertFalse(appTitle.contains("Best", ignoreCase = true))
    }

    @Test
    fun `glass hardware blur is enabled on Android 12 and newer`() {
        assertTrue(supportsHardwareGlassBlur())
    }

    @Test
    @Config(sdk = [29])
    fun `glass hardware blur falls back cleanly below Android 12`() {
        assertFalse(supportsHardwareGlassBlur())
    }

    @Test
    fun `friendlyFirestoreMessage translates gRPC status codes to clear user guidance`() {
        val unauthenticated = FirebaseFirestoreException(
            "UNAUTHENTICATED: Token expired",
            FirebaseFirestoreException.Code.UNAUTHENTICATED
        )
        assertTrue(friendlyFirestoreMessage(unauthenticated, "Fallback").contains("Sign in again"))

        val timeout = FirebaseFirestoreException(
            "DEADLINE_EXCEEDED: timed out",
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
        )
        assertTrue(friendlyFirestoreMessage(timeout, "Fallback").contains("timed out"))

        val notFound = FirebaseFirestoreException(
            "NOT_FOUND: Missing doc",
            FirebaseFirestoreException.Code.NOT_FOUND
        )
        assertTrue(friendlyFirestoreMessage(notFound, "Fallback").contains("could not be found"))
    }
}
