package dev.practicejournal.core.vows.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import dev.practicejournal.core.goals.model.PracticeType
import dev.practicejournal.core.vows.model.CheckIn
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
internal abstract class VowDao {
    @Insert
    abstract suspend fun insertVow(vow: VowEntity): Long

    @Insert
    abstract suspend fun insertTerms(terms: List<VowTermsEntity>)

    /** A vow with its first terms. It goes after every other vow. */
    @Transaction
    open suspend fun insertVowWithTerms(vow: VowEntity, terms: VowTermsEntity): Long {
        val id = insertVow(vow.copy(id = 0, sortOrder = lastSortOrder() + 1))
        insertTerms(listOf(terms.copy(vowId = id)))
        return id
    }

    @Query("DELETE FROM vow_terms WHERE vowId = :vowId")
    abstract suspend fun deleteTerms(vowId: Long)

    /** Swaps a vow's terms for [terms], all or none. */
    @Transaction
    open suspend fun replaceTerms(vowId: Long, terms: List<VowTermsEntity>) {
        deleteTerms(vowId)
        insertTerms(terms)
    }

    @Upsert
    abstract suspend fun upsertCount(count: VowCountEntity)

    /** Several at once, in one transaction: all are saved or none. */
    @Upsert
    abstract suspend fun upsertCounts(counts: List<VowCountEntity>)

    @Query("DELETE FROM vow_count WHERE vowId = :vowId")
    abstract suspend fun deleteCounts(vowId: Long)

    @Query("DELETE FROM vow WHERE id = :id")
    abstract suspend fun deleteVowRow(id: Long)

    /** Removes a vow with its terms and counts, the rows pointing at it first. */
    @Transaction
    open suspend fun deleteVow(id: Long) {
        deleteCounts(id)
        deleteTerms(id)
        deleteVowRow(id)
    }

    @Query("UPDATE vow SET practiceType = :type WHERE id = :id")
    abstract suspend fun setType(id: Long, type: PracticeType)

    @Query("UPDATE vow SET checkIn = :checkIn WHERE id = :id")
    abstract suspend fun setCheckIn(id: Long, checkIn: CheckIn?)

    @Query("UPDATE vow SET startDate = :start WHERE id = :id")
    abstract suspend fun setStartDate(id: Long, start: LocalDate)

    @Query("UPDATE vow SET name = :name WHERE id = :id")
    abstract suspend fun setName(id: Long, name: String?)

    @Query("UPDATE vow SET sortOrder = :sortOrder WHERE id = :id")
    abstract suspend fun setSortOrder(id: Long, sortOrder: Int)

    /** Several vows' places at once, all or none. */
    @Transaction
    open suspend fun setSortOrders(places: Map<Long, Int>) {
        places.forEach { (id, place) -> setSortOrder(id, place) }
    }

    @Query("UPDATE vow SET closedDate = :date WHERE id = :id")
    abstract suspend fun setClosedDate(id: Long, date: LocalDate?)

    @Query("UPDATE vow SET expiryPromptedFor = :date WHERE id = :id")
    abstract suspend fun setExpiryPromptedFor(id: Long, date: LocalDate?)

    @Query("SELECT COALESCE(MAX(sortOrder), 0) FROM vow")
    abstract suspend fun lastSortOrder(): Int

    /** Every vow, closed ones included, because past days still show them. */
    @Query("SELECT * FROM vow ORDER BY id")
    abstract fun vows(): Flow<List<VowEntity>>

    @Query("SELECT * FROM vow_terms ORDER BY vowId, periodsFrom")
    abstract fun terms(): Flow<List<VowTermsEntity>>

    @Query("SELECT * FROM vow_count ORDER BY vowId, date")
    abstract fun counts(): Flow<List<VowCountEntity>>

    @Query("SELECT count FROM vow_count WHERE vowId = :vowId AND date = :date")
    abstract suspend fun count(vowId: Long, date: LocalDate): Int?
}
