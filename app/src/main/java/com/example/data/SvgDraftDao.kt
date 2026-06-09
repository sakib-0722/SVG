package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SvgDraftDao {
    @Query("SELECT * FROM svg_drafts ORDER BY lastModified DESC")
    fun getAllDrafts(): Flow<List<SvgDraft>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDraft(draft: SvgDraft)

    @Delete
    suspend fun deleteDraft(draft: SvgDraft)

    @Query("DELETE FROM svg_drafts WHERE id = :id")
    suspend fun deleteById(id: Int)
}
