package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TranslationCacheDao {
    @Query("SELECT * FROM cached_translations WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByCacheKey(cacheKey: String): CachedTranslationEntity?

    @Query("SELECT * FROM cached_translations WHERE normalizedWord = :normalizedWord ORDER BY cachedAtMillis DESC LIMIT 1")
    suspend fun getLatestByWord(normalizedWord: String): CachedTranslationEntity?

    @Query("SELECT * FROM cached_translations ORDER BY cachedAtMillis DESC LIMIT 30")
    fun observeRecentCached(): Flow<List<CachedTranslationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedTranslationEntity)

    @Query("SELECT COUNT(*) FROM cached_translations")
    suspend fun countCached(): Int
}

@Dao
interface LocalBookDao {
    @Query("SELECT * FROM local_books ORDER BY addedAtMillis DESC")
    fun observeAllLocalBooks(): Flow<List<LocalBookEntity>>

    @Query("SELECT * FROM local_books WHERE id = :bookId LIMIT 1")
    suspend fun getById(bookId: String): LocalBookEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBook(book: LocalBookEntity)

    @Query("DELETE FROM local_books WHERE id = :bookId")
    suspend fun deleteBook(bookId: String)
}

@Dao
interface PendingVocabDao {
    @Query("SELECT * FROM pending_vocab_sync WHERE userId = :userId ORDER BY createdAtMillis ASC")
    suspend fun getPendingForUser(userId: String): List<PendingVocabEntity>

    @Query("SELECT * FROM pending_vocab_sync WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observePendingForUser(userId: String): Flow<List<PendingVocabEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(entity: PendingVocabEntity)

    @Query("DELETE FROM pending_vocab_sync WHERE docId = :docId")
    suspend fun remove(docId: String)
}

@Dao
interface DailyWordDao {
    @Query("SELECT * FROM daily_word_cache WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getByDate(dateKey: String): DailyWordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDailyWord(entity: DailyWordEntity)
}
