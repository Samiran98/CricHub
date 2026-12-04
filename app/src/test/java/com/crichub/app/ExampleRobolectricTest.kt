package com.crichub.app

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read localized app names across en bn hi`() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("CricHub", base.getString(R.string.app_name))

        val bnConfig = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag("bn")) }
        val bnCtx = base.createConfigurationContext(bnConfig)
        assertEquals("CricHub", bnCtx.getString(R.string.app_name))
        assertEquals("হোম", bnCtx.getString(R.string.nav_home))

        val hiConfig = Configuration(base.resources.configuration).apply { setLocale(Locale.forLanguageTag("hi")) }
        val hiCtx = base.createConfigurationContext(hiConfig)
        assertEquals("होम", hiCtx.getString(R.string.nav_home))
    }
}

