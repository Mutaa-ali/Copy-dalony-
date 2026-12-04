package com.example.auth

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthSessionStoreTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AuthSessionStore.setLoginActive(context, false)
    }

    @Test
    fun loginSession_persistsAcrossChecksUntilExplicitlyCleared() {
        assertFalse(AuthSessionStore.isLoginActive(context))

        AuthSessionStore.setLoginActive(context, true)
        assertTrue(AuthSessionStore.isLoginActive(context))

        AuthSessionStore.setLoginActive(context, false)
        assertFalse(AuthSessionStore.isLoginActive(context))
        assertEquals("", AuthSessionStore.getLastUserEmail(context))
        assertEquals("", AuthSessionStore.getLastUserName(context))
    }

    @Test
    fun saveActiveSession_marksActiveWithoutClearingWhenUserNull() {
        AuthSessionStore.saveActiveSession(context, null)
        assertTrue(AuthSessionStore.isLoginActive(context))

        AuthSessionStore.setLoginActive(context, false)
        assertFalse(AuthSessionStore.isLoginActive(context))
    }
}
