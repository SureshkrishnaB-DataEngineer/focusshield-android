package io.github.sureshkrishnab.focusshield.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM focus_tasks ORDER BY startTimeMillis ASC, id ASC")
    fun observeAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM focus_tasks ORDER BY startTimeMillis ASC, id ASC")
    suspend fun getAllTasks(): List<TaskEntity>

    @Query("SELECT * FROM focus_tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query(
        "UPDATE focus_tasks SET isCompleted = CASE WHEN isCompleted = 0 THEN 1 ELSE 0 END WHERE id = :taskId"
    )
    suspend fun toggleCompleted(taskId: Long)

    @Query("UPDATE focus_tasks SET isCompleted = 1 WHERE id = :taskId")
    suspend fun markCompleted(taskId: Long)

    @Query("DELETE FROM focus_tasks WHERE id = :taskId")
    suspend fun deleteById(taskId: Long)

    @Query("DELETE FROM focus_tasks WHERE isCompleted = 1")
    suspend fun deleteCompletedTasks(): Int

    @Query("DELETE FROM focus_tasks")
    suspend fun deleteAllTasks()
}