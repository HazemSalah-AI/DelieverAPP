package com.foodgo.app.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName="restaurants")
data class CachedRestaurant(@PrimaryKey val id:Int,val name:String,val cuisine:String,val description:String,val image:String,val rating:Double,val deliveryMinutes:Int,val deliveryFee:Int,val isOpen:Boolean)
@Entity(tableName="menu_items")
data class CachedMenuItem(@PrimaryKey val id:Int,val restaurantId:Int,val categoryId:Int,val categoryName:String,val name:String,val description:String,val image:String,val price:Int)
@Dao interface FoodGoDao {
    @Query("SELECT * FROM restaurants ORDER BY rating DESC") fun restaurants():Flow<List<CachedRestaurant>>
    @Query("SELECT * FROM menu_items WHERE restaurantId=:restaurantId ORDER BY categoryId") fun menu(restaurantId:Int):Flow<List<CachedMenuItem>>
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveRestaurants(items:List<CachedRestaurant>)
    @Insert(onConflict=OnConflictStrategy.REPLACE) suspend fun saveMenu(items:List<CachedMenuItem>)
}
@Database(entities=[CachedRestaurant::class,CachedMenuItem::class],version=1,exportSchema=true)
abstract class FoodGoDatabase:RoomDatabase(){abstract fun foodGoDao():FoodGoDao}
