package com.example.data

import kotlinx.coroutines.flow.Flow

class SvgRepository(private val svgDraftDao: SvgDraftDao) {
    val allDrafts: Flow<List<SvgDraft>> = svgDraftDao.getAllDrafts()

    suspend fun insertDraft(draft: SvgDraft) {
        svgDraftDao.insertDraft(draft)
    }

    suspend fun deleteDraft(draft: SvgDraft) {
        svgDraftDao.deleteDraft(draft)
    }

    suspend fun deleteById(id: Int) {
        svgDraftDao.deleteById(id)
    }
}
