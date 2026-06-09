package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.io.Serializable

@Entity(tableName = "svg_drafts")
data class SvgDraft(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val svgXml: String,
    val lastModified: Long = System.currentTimeMillis()
) : Serializable
