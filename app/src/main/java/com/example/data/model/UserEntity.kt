package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val email: String,
    val passwordHash: String,
    val firstName: String,
    val lastName: String,
    val avatarUrl: String = "avatar_1",
    val createdAt: Long = System.currentTimeMillis()
)
