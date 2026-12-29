package com.vutheanh.gameemuandroid.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
internal abstract class HomePostDao {
    @Query("SELECT * FROM home_posts ORDER BY position ASC")
    abstract suspend fun getAll(): List<HomePostEntity>

    @Query("SELECT * FROM home_posts WHERE id = :id")
    abstract suspend fun getById(id: Int): HomePostEntity?

    // IGNORE keeps the first occurrence of a duplicate ID, matching LoadHomePostsUseCase.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertAll(posts: List<HomePostEntity>)

    @Query("DELETE FROM home_posts")
    abstract suspend fun clear()

    @Transaction
    open suspend fun replaceAll(posts: List<HomePostEntity>) {
        clear()
        insertAll(posts)
    }
}
