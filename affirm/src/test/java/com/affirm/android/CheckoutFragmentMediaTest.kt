package com.affirm.android

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import com.affirm.android.AffirmConstants.CHECKOUT_EXTRA
import com.affirm.android.model.CheckoutResponse
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
class CheckoutFragmentMediaTest {

    private val application = RuntimeEnvironment.getApplication()
    private val defaultLogLevel = AffirmLog.getLogLevel()
    private lateinit var controller: ActivityController<CheckoutActivity>
    private lateinit var fragment: CheckoutFragment
    private var granted: Array<String>? = null

    @Before
    fun setup() {
        if (AffirmPlugins.get() == null) {
            Affirm.initialize(
                Affirm.Configuration.Builder("Y8CQXFF044903JC0", Affirm.Environment.SANDBOX)
                    .build()
            )
        }
        val intent = Intent(application, CheckoutActivity::class.java)
            .putExtra(CHECKOUT_EXTRA, CheckoutFactory.create())
        controller = Robolectric.buildActivity(CheckoutActivity::class.java, intent).setup()
        fragment = controller.get().supportFragmentManager.fragments
            .filterIsInstance<CheckoutFragment>().single()
    }

    @After
    fun tearDown() {
        AffirmLog.setLogLevel(defaultLogLevel)
        controller.pause().stop().destroy()
    }

    @Test
    fun mainFrameUrlIsTheCheckoutPage() {
        fragment.innerCheckoutCallback().onSuccess(
            CheckoutResponse.builder().setRedirectUrl(CHECKOUT_URL).build()
        )

        assertThat(fragment.mainFrameUrl()).isEqualTo(CHECKOUT_URL)
    }

    @Test
    fun grantedPermissionIsReportedWithoutPrompting() {
        shadowOf(application).grantPermissions(Manifest.permission.CAMERA)

        request(Manifest.permission.CAMERA)

        assertThat(granted).asList().containsExactly(Manifest.permission.CAMERA)
        assertThat(shadowOf(controller.get()).lastRequestedPermission).isNull()
        assertThat(fragment.webView.settings.mediaPlaybackRequiresUserGesture).isFalse()
    }

    @Test
    fun missingPermissionIsRequestedAndItsResultReported() {
        request(Manifest.permission.CAMERA)

        assertThat(granted).isNull()
        assertThat(shadowOf(controller.get()).lastRequestedPermission.requestedPermissions)
            .asList().containsExactly(Manifest.permission.CAMERA)

        shadowOf(application).grantPermissions(Manifest.permission.CAMERA)
        fragment.onRequestPermissionsResult(
            CheckoutMediaPermissions.REQUEST_CODE,
            arrayOf(Manifest.permission.CAMERA),
            intArrayOf(PackageManager.PERMISSION_GRANTED)
        )

        assertThat(granted).asList().containsExactly(Manifest.permission.CAMERA)
        assertThat(fragment.webView.settings.mediaPlaybackRequiresUserGesture).isFalse()
    }

    @Test
    fun resultForAnotherRequestCodeIsNotReported() {
        request(Manifest.permission.CAMERA)

        fragment.onRequestPermissionsResult(
            1, arrayOf(Manifest.permission.CAMERA), intArrayOf(PackageManager.PERMISSION_GRANTED)
        )

        assertThat(granted).isNull()
    }

    @Test
    fun destroyingTheViewDeniesThePendingRequestAndDetachesTheChromeClient() {
        val webView = fragment.webView
        request(Manifest.permission.CAMERA)

        controller.get().supportFragmentManager.beginTransaction().remove(fragment).commitNow()

        assertThat(granted).isEmpty()
        assertThat(shadowOf(webView).webChromeClient).isNull()
    }

    @Test
    fun undeclaredPermissionIsLoggedAsAWarning() {
        AffirmLog.setLogLevel(Log.WARN)

        request(Manifest.permission.CAMERA)

        val warnings = ShadowLog.getLogsForTag(AffirmConstants.SDK_NAME)
            .filter { it.type == Log.WARN }
        assertThat(warnings.map { it.msg }.single()).contains(Manifest.permission.CAMERA)
    }

    private fun request(vararg permissions: String) {
        fragment.requestWebViewMediaPermissions(arrayOf(*permissions)) { granted = it }
    }

    private companion object {
        const val CHECKOUT_URL = "https://uk.affirm.com/checkout?token=abc"
    }
}
