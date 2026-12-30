package com.vutheanh.gameemuandroid.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [HomePostEntity::class], version = 2, exportSchema = true)
internal abstract class BaseDatabase : RoomDatabase() {
    abstract fun homePostDao(): HomePostDao
}
