package dev.practicejournal.core.vows.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import dev.practicejournal.core.vows.model.Anchor
import java.time.LocalDate

/**
 * One version of a vow's total, what was already done when it was recorded here, and its deadline; see VowTerms for what the dates mean. A vow has
 * one per periodsFrom. Two can share an effectiveFrom, when a change in the first period
 * applies to that period but builds new periods only after it.
 */
@Entity(
    tableName = "vow_terms",
    primaryKeys = ["vowId", "periodsFrom"],
    foreignKeys = [ForeignKey(entity = VowEntity::class, parentColumns = ["id"], childColumns = ["vowId"])],
)
internal data class VowTermsEntity(
    val vowId: Long,
    val effectiveFrom: LocalDate,
    val periodsFrom: LocalDate,
    val total: Int,
    val endDate: LocalDate?, // null: a vow with no end date
    val anchor: Anchor,
    @ColumnInfo(defaultValue = "0") val carriedOver: Int = 0,
    val periodAmount: Int? = null, // a vow with no end date: its fixed amount per period, or null to just record
)
