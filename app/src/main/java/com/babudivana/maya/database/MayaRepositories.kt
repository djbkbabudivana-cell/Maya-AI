package com.babudivana.maya.database

import kotlinx.coroutines.flow.Flow
import java.io.File

class ChatRepository(private val chatDao: ChatDao) {
    val conversations: Flow<List<ConversationEntity>> = chatDao.observeConversations()
    val conversationCount: Flow<Int> = chatDao.observeConversationCount()

    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessageEntity> =
        chatDao.getMessagesOnce(conversationId)

    suspend fun createConversation(title: String = "New Chat"): Long =
        chatDao.insertConversation(ConversationEntity(title = title))

    suspend fun addMessage(
        conversationId: Long,
        role: String,
        content: String,
        brainSource: String = "Offline",
        taskId: String? = null,
        taskStatus: String? = null,
        isError: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val id = chatDao.insertMessage(
            ChatMessageEntity(
                conversationId = conversationId,
                role = role,
                content = content,
                brainSource = brainSource,
                taskId = taskId,
                taskStatus = taskStatus,
                isError = isError,
                timestamp = now
            )
        )
        val existing = chatDao.getConversationById(conversationId)
        if (existing != null) {
            val newTitle = if (role == "user" && existing.messageCount == 0) {
                content.trim().take(42).ifBlank { "Maya Chat" }
            } else existing.title
            chatDao.updateConversation(
                existing.copy(
                    title = newTitle,
                    updatedAt = now,
                    messageCount = existing.messageCount + 1
                )
            )
        }
        return id
    }

    suspend fun clearConversation(conversationId: Long) {
        chatDao.clearMessagesInConversation(conversationId)
        chatDao.getConversationById(conversationId)?.let {
            chatDao.updateConversation(it.copy(messageCount = 0, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteConversation(conversationId: Long) = chatDao.deleteConversation(conversationId)

    suspend fun deleteAll() = chatDao.deleteAllConversations()
}

class MemoryRepository(private val memoryDao: MemoryDao) {
    val allMemories: Flow<List<MemoryEntity>> = memoryDao.observeAllMemories()
    val memoryCount: Flow<Int> = memoryDao.observeMemoryCount()

    fun search(query: String): Flow<List<MemoryEntity>> =
        if (query.isBlank()) memoryDao.observeAllMemories() else memoryDao.searchMemories(query)

    suspend fun getAllOnce(): List<MemoryEntity> = memoryDao.getAllMemoriesOnce()

    suspend fun saveMemory(
        title: String,
        content: String,
        category: String = "Personal",
        isImportant: Boolean = false
    ): Long = memoryDao.insertMemory(
        MemoryEntity(
            title = title.trim(),
            content = content.trim(),
            category = category,
            isImportant = isImportant
        )
    )

    suspend fun updateMemory(memory: MemoryEntity) =
        memoryDao.updateMemory(memory.copy(updatedAt = System.currentTimeMillis()))

    suspend fun deleteMemory(memory: MemoryEntity) = memoryDao.deleteMemory(memory)

    suspend fun deleteAll() = memoryDao.deleteAllMemories()
}

class TaskRepository(private val taskDao: TaskDao) {
    val allTasks: Flow<List<TaskRecordEntity>> = taskDao.observeAllTasks()
    val latestTask: Flow<TaskRecordEntity?> = taskDao.observeLatestTask()
    val taskCount: Flow<Int> = taskDao.observeTaskCount()

    suspend fun recordTask(task: TaskRecordEntity) = taskDao.insertTask(task)
    suspend fun deleteTask(id: String) = taskDao.deleteTaskById(id)
    suspend fun clearAll() = taskDao.clearAllTasks()
    suspend fun getAllOnce(): List<TaskRecordEntity> = taskDao.getAllTasksOnce()
}

class RecordingRepository(private val recordingDao: RecordingDao) {
    val allRecordings: Flow<List<RecordingEntity>> = recordingDao.observeAllRecordings()
    val recordingCount: Flow<Int> = recordingDao.observeRecordingCount()

    suspend fun saveRecording(recording: RecordingEntity): Long =
        recordingDao.insertRecording(recording)

    suspend fun deleteRecording(recording: RecordingEntity) {
        runCatching { File(recording.filePath).delete() }
        recordingDao.deleteRecording(recording)
    }
}

class ProfileRepository(private val profileDao: ProfileDao) {
    val profile: Flow<ProfileEntity?> = profileDao.observeProfile()

    suspend fun getOnce(): ProfileEntity = profileDao.getProfileOnce() ?: ProfileEntity()

    suspend fun save(profile: ProfileEntity) =
        profileDao.saveProfile(profile.copy(id = 1, updatedAt = System.currentTimeMillis()))
}
