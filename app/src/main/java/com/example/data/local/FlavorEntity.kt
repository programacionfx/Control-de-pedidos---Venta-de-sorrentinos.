package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.FlavorItem

@Entity(tableName = "flavors")
data class FlavorEntity(
    @PrimaryKey
    val id: String,
    val displayName: String,
    val emoji: String,
    val tagline: String,
    val colorHex: Long,
    val isActive: Boolean,
    val sortOrder: Int,
    val isArchived: Boolean = false
) {
    fun toDomain(): FlavorItem = FlavorItem(
        id = id,
        displayName = displayName,
        emoji = emoji,
        tagline = tagline,
        colorHex = colorHex,
        isActive = isActive,
        sortOrder = sortOrder,
        isArchived = isArchived
    )

    companion object {
        fun fromDomain(item: FlavorItem): FlavorEntity = FlavorEntity(
            id = item.id,
            displayName = item.displayName.trim().take(40),
            emoji = item.emoji.ifBlank { "🥟" }.take(8),
            tagline = item.tagline.trim().take(120),
            colorHex = item.colorHex,
            isActive = if (item.isArchived) false else item.isActive,
            sortOrder = item.sortOrder,
            isArchived = item.isArchived
        )
    }
}
