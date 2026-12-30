package com.vutheanh.gameemuandroid.ui.screen.skins

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class SkinPreviewTest {
    @Test fun galleryUsesThePhoneCanvasInsideEightDpInsets() {
        assertEquals(438f, previewHeight(211.dp, false).value, .01f)
        assertEquals(211f, previewHeight(438.dp, true).value, .01f)
        for (width in listOf(104, 129, 156, 234, 270, 360)) {
            val height = previewHeight(width.dp, false)
            assertEquals(width.toFloat(), previewHeight(height, true).value, .01f)
        }
    }
}
