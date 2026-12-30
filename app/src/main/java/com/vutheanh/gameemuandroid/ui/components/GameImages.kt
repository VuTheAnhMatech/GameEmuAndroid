package com.vutheanh.gameemuandroid.ui.components

import androidx.annotation.DrawableRes
import com.vutheanh.gameemuandroid.R
import com.vutheanh.gameemuandroid.core.model.Console

private val avatars = intArrayOf(
    R.drawable.img_profile_1, R.drawable.img_profile_2, R.drawable.img_profile_3, R.drawable.img_profile_4,
    R.drawable.img_profile_5, R.drawable.img_profile_6, R.drawable.img_profile_7, R.drawable.img_profile_8,
    R.drawable.img_profile_9, R.drawable.img_profile_10, R.drawable.img_profile_11, R.drawable.img_profile_12,
    R.drawable.img_profile_13, R.drawable.img_profile_14, R.drawable.img_profile_15, R.drawable.img_profile_16,
    R.drawable.img_profile_17, R.drawable.img_profile_18, R.drawable.img_profile_19, R.drawable.img_profile_20
)

@DrawableRes
internal fun profileAvatar(number: Int) = avatars.getOrElse(number - 1) { avatars.first() }

@DrawableRes
internal fun consoleArt(console: Console) = when (console) {
    Console.GBA -> R.drawable.img_gba
    Console.GB -> R.drawable.img_gbc
    Console.NES -> R.drawable.img_nes
    Console.SNES -> R.drawable.img_snes
    Console.GENESIS -> R.drawable.img_genesis
    Console.DS -> R.drawable.img_nds
    Console.N64 -> R.drawable.img_n64
}
