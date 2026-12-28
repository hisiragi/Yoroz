package com.yoroz.agent.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bots")
data class BotEntity(
    @PrimaryKey val id: String,
    val payloadJson: String,
    val updatedAt: Long
)

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val sessionId: String,
    val botId: String,
    val payloadJson: String,
    val updatedAt: Long
)

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val botId: String,
    val payloadJson: String,
    val createdAt: Long
)

@Entity(tableName = "task_runs")
data class TaskRunEntity(
    @PrimaryKey val runId: String,
    val botId: String,
    val payloadJson: String,
    val updatedAt: Long
)

@Entity(tableName = "approvals")
data class ApprovalEntity(
    @PrimaryKey val approvalId: String,
    val botId: String,
    val decision: String,
    val payloadJson: String,
    val createdAt: Long
)

@Entity(tableName = "triggers")
data class TriggerEntity(
    @PrimaryKey val triggerId: String,
    val botId: String,
    val payloadJson: String
)

@Entity(tableName = "trigger_logs")
data class TriggerLogEntity(
    @PrimaryKey val logId: String,
    val triggerId: String,
    val payloadJson: String,
    val executedAt: Long
)

@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey val skillId: String,
    val payloadJson: String
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey val memoryId: String,
    val botId: String,
    val payloadJson: String,
    val updatedAt: Long
)

@Entity(tableName = "harnesses")
data class HarnessEntity(
    @PrimaryKey val adapterId: String,
    val botId: String,
    val payloadJson: String
)

@Entity(tableName = "custom_providers")
data class CustomProviderEntity(
    @PrimaryKey val providerId: String,
    val payloadJson: String
)

@Entity(tableName = "gateways")
data class GatewayEntity(
    @PrimaryKey val endpointId: String,
    val payloadJson: String
)

@Dao
interface YorozDao {
    @Query("SELECT * FROM bots ORDER BY updatedAt DESC")
    fun observeBots(): Flow<List<BotEntity>>

    @Query("SELECT * FROM bots WHERE id = :botId LIMIT 1")
    suspend fun getBot(botId: String): BotEntity?

    @Query("SELECT COUNT(*) FROM bots")
    suspend fun countBots(): Int

    @Upsert
    suspend fun upsertBot(entity: BotEntity)

    @Query("DELETE FROM bots WHERE id = :botId")
    suspend fun deleteBot(botId: String)

    @Query("SELECT * FROM sessions WHERE botId = :botId ORDER BY updatedAt DESC")
    fun observeSessions(botId: String): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE botId = :botId ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLatestSession(botId: String): SessionEntity?

    @Upsert
    suspend fun upsertSession(entity: SessionEntity)

    @Query("SELECT * FROM messages WHERE sessionId = :sessionId ORDER BY createdAt ASC")
    fun observeMessages(sessionId: String): Flow<List<MessageEntity>>

    @Upsert
    suspend fun upsertMessage(entity: MessageEntity)

    @Query("SELECT * FROM task_runs WHERE botId = :botId ORDER BY updatedAt DESC")
    fun observeTaskRunsForBot(botId: String): Flow<List<TaskRunEntity>>

    @Query("SELECT * FROM task_runs ORDER BY updatedAt DESC")
    fun observeAllTaskRuns(): Flow<List<TaskRunEntity>>

    @Upsert
    suspend fun upsertTaskRun(entity: TaskRunEntity)

    @Query("SELECT * FROM approvals WHERE decision = 'PENDING' ORDER BY createdAt DESC")
    fun observePendingApprovals(): Flow<List<ApprovalEntity>>

    @Query("SELECT * FROM approvals WHERE approvalId = :approvalId LIMIT 1")
    suspend fun getApproval(approvalId: String): ApprovalEntity?

    @Upsert
    suspend fun upsertApproval(entity: ApprovalEntity)

    @Query("SELECT * FROM triggers ORDER BY triggerId ASC")
    fun observeTriggers(): Flow<List<TriggerEntity>>

    @Query("SELECT * FROM triggers WHERE triggerId = :triggerId LIMIT 1")
    suspend fun getTrigger(triggerId: String): TriggerEntity?

    @Upsert
    suspend fun upsertTrigger(entity: TriggerEntity)

    @Query("DELETE FROM triggers WHERE triggerId = :triggerId")
    suspend fun deleteTrigger(triggerId: String)

    @Query("SELECT * FROM trigger_logs ORDER BY executedAt DESC LIMIT 50")
    fun observeTriggerLogs(): Flow<List<TriggerLogEntity>>

    @Upsert
    suspend fun upsertTriggerLog(entity: TriggerLogEntity)

    @Query("SELECT * FROM skills ORDER BY skillId ASC")
    fun observeSkills(): Flow<List<SkillEntity>>

    @Query("SELECT * FROM skills WHERE skillId = :skillId LIMIT 1")
    suspend fun getSkill(skillId: String): SkillEntity?

    @Upsert
    suspend fun upsertSkill(entity: SkillEntity)

    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE botId = :botId ORDER BY updatedAt DESC")
    fun observeMemoriesForBot(botId: String): Flow<List<MemoryEntity>>

    @Upsert
    suspend fun upsertMemory(entity: MemoryEntity)

    @Query("DELETE FROM memories WHERE memoryId = :memoryId")
    suspend fun deleteMemory(memoryId: String)

    @Query("SELECT * FROM harnesses ORDER BY adapterId ASC")
    fun observeHarnesses(): Flow<List<HarnessEntity>>

    @Upsert
    suspend fun upsertHarness(entity: HarnessEntity)

    @Query("SELECT * FROM custom_providers ORDER BY providerId ASC")
    fun observeCustomProviders(): Flow<List<CustomProviderEntity>>

    @Upsert
    suspend fun upsertCustomProvider(entity: CustomProviderEntity)

    @Query("DELETE FROM custom_providers WHERE providerId = :providerId")
    suspend fun deleteCustomProvider(providerId: String)

    @Query("SELECT * FROM gateways ORDER BY endpointId ASC")
    fun observeGateways(): Flow<List<GatewayEntity>>

    @Upsert
    suspend fun upsertGateway(entity: GatewayEntity)

    @Query("DELETE FROM gateways WHERE endpointId = :endpointId")
    suspend fun deleteGateway(endpointId: String)
}

@Database(
    entities = [
        BotEntity::class,
        SessionEntity::class,
        MessageEntity::class,
        TaskRunEntity::class,
        ApprovalEntity::class,
        TriggerEntity::class,
        TriggerLogEntity::class,
        SkillEntity::class,
        MemoryEntity::class,
        HarnessEntity::class,
        CustomProviderEntity::class,
        GatewayEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class YorozDatabase : RoomDatabase() {
    abstract fun yorozDao(): YorozDao

    companion object {
        fun create(context: Context): YorozDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                YorozDatabase::class.java,
                "yoroz_agent.db"
            ).build()
    }
}
