package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "logs")
data class LogEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val userId: String = "",
    val title: String,
    val content: String,
    val moodEmoji: String,
    val moodLabel: String,
    val category: String,
    val timestamp: Long = System.currentTimeMillis(),
    val dateFormatted: String,
    val isFavorite: Boolean = false,
    val isSynced: Boolean = true,
    val dataHash: String = ""
)
