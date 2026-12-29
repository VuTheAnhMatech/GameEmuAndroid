package com.vutheanh.gameemuandroid.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AppPreferencesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun firstOpenDefaultsToTrueUntilSet() = runTest {
        val store = PreferenceDataStoreFactory.create(scope = backgroundScope) { File(folder.root, "app.preferences_pb") }
        val preferences = AppPreferences(store)

        assertTrue(preferences.firstOpen.first())
        preferences.setFirstOpen(false)
        assertFalse(preferences.firstOpen.first())
    }
}
