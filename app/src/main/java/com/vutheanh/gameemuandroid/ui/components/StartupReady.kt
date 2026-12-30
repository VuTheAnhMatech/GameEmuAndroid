package com.vutheanh.gameemuandroid.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.semantics.testTagsAsResourceId

internal fun Modifier.startupReady(tag: String, ready: Boolean = true): Modifier = if (!ready) this else semantics {
    testTagsAsResourceId = true
    testTag = tag
}
