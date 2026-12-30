package com.vutheanh.gameemuandroid.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.vutheanh.gameemuandroid.domain.model.HomePost

@Entity(tableName = "home_posts")
internal data class HomePostEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val body: String,
    /** Index in the server response, so cached reads keep server order. */
    val position: Int
) {
    fun toDomain() = HomePost(id = id, title = title, body = body)

    companion object {
        fun fromDomain(post: HomePost, position: Int) =
            HomePostEntity(post.id, post.title, post.body, position)
    }
}
