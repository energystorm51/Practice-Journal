package dev.practicejournal.core.vows.data

import androidx.room.Entity
import androidx.room.ForeignKey
import dev.practicejournal.core.vows.model.Anchor
import java.time.LocalDate

/** One version of a vow's total and deadline; see VowTerms for what the dates mean. */
@Entity(
    tableName = "vow_terms",
    primaryKeys = ["vowId", "effectiveFrom"],
    foreignKeys = [ForeignKey(entity = VowEntity::class, parentColumns = ["id"], childColumns = ["vowId"])],
)
internal data class VowTermsEntity(
    val vowId: Long,
    val effectiveFrom: LocalDate,
    val periodsFrom: LocalDate,
    val total: Int,
    val endDate: LocalDate,
    val anchor: Anchor,
)
