package io.github.sureshkrishnab.focusshield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import io.github.sureshkrishnab.focusshield.models.FocusTask

@Entity(tableName = "focus_tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val title: String,
    val startTimeMillis: Long,
    val durationMinutes: Int,
    val leadMinutes: Int,
    val isFocusEnabled: Boolean,
    val isCompleted: Boolean
)

fun TaskEntity.toModel(): FocusTask {
    return FocusTask(
        id = id,
        title = title,
        startTimeMillis = startTimeMillis,
        durationMinutes = durationMinutes,
        leadMinutes = leadMinutes,
        isFocusEnabled = isFocusEnabled,
        isCompleted = isCompleted
    )
}

fun FocusTask.toEntity(): TaskEntity {
    return TaskEntity(
        id = id,
        title = title,
        startTimeMillis = startTimeMillis,
        durationMinutes = durationMinutes,
        leadMinutes = leadMinutes,
        isFocusEnabled = isFocusEnabled,
        isCompleted = isCompleted
    )
}