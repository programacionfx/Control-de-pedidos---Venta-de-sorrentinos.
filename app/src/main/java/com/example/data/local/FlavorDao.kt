package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FlavorDao {
    @Query("SELECT * FROM flavors ORDER BY sortOrder ASC, displayName ASC")
    fun observeAllFlavors(): Flow<List<FlavorEntity>>

    @Query("SELECT * FROM flavors ORDER BY sortOrder ASC, displayName ASC")
    suspend fun getAllFlavorsSnapshot(): List<FlavorEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlavor(flavor: FlavorEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlavors(flavors: List<FlavorEntity>)

    @Query("UPDATE flavors SET isArchived = 1, isActive = 0 WHERE id = :flavorId")
    suspend fun archiveFlavorById(flavorId: String)

    @Query("DELETE FROM flavors WHERE id = :flavorId")
    suspend fun deleteFlavorById(flavorId: String)

    @Query("SELECT COUNT(*) FROM flavors")
    suspend fun countFlavors(): Int
}
