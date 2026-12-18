package com.babudivana.maya.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val messageCount: Int = 0
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("conversationId")]
)
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val conversationId: Long,
    val role: String, // "user" | "assistant" | "system"
    val content: String,
    val brainSource: String = "Offline", // "Offline" | "Online Gemini" | "Hybrid" | "Native Device"
    val taskId: String? = null,
    val taskStatus: String? = null,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val content: String,
    val category: String = "Personal", // Personal, Preference, Instruction, Work, Contact, Routine
    val isImportant: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "tasks")
data class TaskRecordEntity(
    @PrimaryKey val id: String,
    val command: String,
    val status: String, // COMPLETED, PARTIAL, FAILED, WAITING_PERMISSION, WAITING_CONFIRMATION, INTERRUPTED
    val plannedActionsJson: String,
    val executedActionsJson: String,
    val actionResultsJson: String,
    val errors: String = "",
    val summary: String,
    val executionTimeMs: Long = 0L,
    val brainSource: String = "Offline",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val filePath: String,
    val durationMs: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val fullName: String = "",
    val nickname: String = "",
    val email: String = "",
    val phone: String = "",
    val city: String = "",
    val occupation: String = "",
    val birthday: String = "",
    val bio: String = "",
    val preferredGreeting: String = "Hello",
    val updatedAt: Long = System.currentTimeMillis()
)
