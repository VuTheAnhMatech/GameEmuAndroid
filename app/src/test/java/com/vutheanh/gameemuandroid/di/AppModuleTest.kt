package com.vutheanh.gameemuandroid.di

import android.content.Context
import org.junit.Test
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.test.verify.verify

class AppModuleTest {
    // Constructor cần một phụ thuộc chưa khai báo thì test fail, thay vì app crash khi mở màn.
    // Giới hạn: thứ lấy trực tiếp bằng koinInject()/get() trong Composable không được kiểm tra; ViewModel nên nhận qua constructor.
    @OptIn(KoinExperimentalAPI::class)
    @Test
    fun everyDefinitionCanBeResolved() {
        appModule.verify(extraTypes = listOf(Context::class, String::class))
    }
}
