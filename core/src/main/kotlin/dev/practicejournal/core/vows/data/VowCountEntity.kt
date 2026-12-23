package dev.practicejournal.core.vows.data

import androidx.room.Entity
import androidx.room.ForeignKey
import java.time.LocalDate

/** How many were done for a vow on one day. A missing row means 0. */
@Entity(
    tableName = "vow_count",
    primaryKeys = ["vowId", "date"],
    foreignKeys = [ForeignKey(entity = VowEntity::class, parentColumns = ["id"], childColumns = ["vowId"])],
)
internal data class VowCountEntity(
    val vowId: Long,
    val date: LocalDate,
    val count: Int,
)
