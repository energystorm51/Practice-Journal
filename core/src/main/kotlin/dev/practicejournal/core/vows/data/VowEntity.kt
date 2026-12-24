package dev.practicejournal.core.vows.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import java.time.LocalDate

/**
 * A vow. Its total and deadline live in vow_terms and its counts in vow_count. Closing it sets
 * [closedDate], so past days keep it; only deleting it removes it, with its terms and counts. [expiryPromptedFor] is the end
 * date the user was last asked about once it had passed, so each end date asks only once.
 */
@Entity(tableName = "vow")
internal data class VowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "practiceType") val type: PracticeType,
    val name: String?,
    val startDate: LocalDate,
    val checkIn: CheckIn?, // null only for a vow with no end date that has no check-in period
    val sortOrder: Int,
    val closedDate: LocalDate? = null,
    val expiryPromptedFor: LocalDate? = null,
)
