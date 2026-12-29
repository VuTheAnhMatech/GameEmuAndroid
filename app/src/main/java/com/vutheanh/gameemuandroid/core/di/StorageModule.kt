package com.vutheanh.gameemuandroid.core.di

import android.content.Context
import androidx.room.Room
import com.vutheanh.gameemuandroid.core.network.SecureTokenStore
import com.vutheanh.gameemuandroid.core.network.TokenStore
import com.vutheanh.gameemuandroid.data.local.BaseDatabase
import com.vutheanh.gameemuandroid.data.local.HomePostDao
import com.vutheanh.gameemuandroid.data.repository.RoomHomePostRepository
import com.vutheanh.gameemuandroid.domain.repository.HomePostRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class StorageBindings {
    @Binds abstract fun bindTokenStore(store: SecureTokenStore): TokenStore
    @Binds abstract fun bindHomePostRepository(repository: RoomHomePostRepository): HomePostRepository
}

@Module
@InstallIn(SingletonComponent::class)
object StorageModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): BaseDatabase =
        Room.databaseBuilder(context, BaseDatabase::class.java, "game_emu_android.db")
            // The database only caches server data, so dropping it on schema changes is safe.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideHomePostDao(database: BaseDatabase): HomePostDao = database.homePostDao()
}
