package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface OrderDao {
    @Query("SELECT * FROM orders ORDER BY createdAt ASC, id ASC")
    fun observeAllOrders(): Flow<List<OrderEntity>>

    @Query("SELECT * FROM orders ORDER BY createdAt ASC, id ASC")
    suspend fun getAllOrdersSnapshot(): List<OrderEntity>

    @Query("SELECT id FROM orders")
    suspend fun getAllOrderIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertNewOrder(order: OrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrder(order: OrderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOrders(orders: List<OrderEntity>)

    @Query("UPDATE orders SET isPaid = :isPaid, paymentMethod = :method, paymentDate = :date WHERE id = :orderId")
    suspend fun updatePaymentStatus(orderId: String, isPaid: Boolean, method: String?, date: String?)

    @Query(
        """
        UPDATE orders
        SET isDelivered = CASE WHEN isDelivered = 0 THEN 1 ELSE 0 END,
            deliveredAt = CASE WHEN isDelivered = 0 THEN :today ELSE NULL END
        WHERE id = :orderId
        """
    )
    suspend fun toggleDeliveredAtomic(orderId: String, today: String)

    @Query("DELETE FROM orders WHERE id = :orderId")
    suspend fun deleteOrderById(orderId: String)

    @Query("DELETE FROM orders")
    suspend fun deleteAllOrders()

    @Query("DELETE FROM flavors")
    suspend fun deleteAllFlavorsInternal()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFlavorsInternal(flavors: List<FlavorEntity>)

    @Transaction
    suspend fun replaceAllOrdersAndFlavors(
        orders: List<OrderEntity>,
        flavors: List<FlavorEntity>
    ) {
        if (flavors.isNotEmpty()) {
            deleteAllFlavorsInternal()
            upsertFlavorsInternal(flavors)
        }
        deleteAllOrders()
        if (orders.isNotEmpty()) {
            upsertOrders(orders)
        }
    }

    @Transaction
    suspend fun mergeOrdersAndFlavors(
        orders: List<OrderEntity>,
        flavors: List<FlavorEntity>
    ) {
        if (flavors.isNotEmpty()) {
            upsertFlavorsInternal(flavors)
        }
        if (orders.isNotEmpty()) {
            upsertOrders(orders)
        }
    }
}
