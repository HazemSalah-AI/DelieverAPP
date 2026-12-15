package com.foodgo.app.data.repository

import com.foodgo.app.data.local.*
import com.foodgo.app.data.remote.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton class FoodGoRepository @Inject constructor(private val api:FoodGoApi,private val dao:FoodGoDao,private val token:TokenStore) {
    val cachedRestaurants:Flow<List<CachedRestaurant>> = dao.restaurants()
    fun restaurants(q:String="",cuisine:String=""):Flow<Result<RestaurantsResponse>> = flow {
        emit(runCatching {
            try {
                val response=api.restaurants(q,cuisine)
                dao.saveRestaurants(response.restaurants.map{CachedRestaurant(it.id,it.name,it.cuisine,it.description,it.image,it.rating,it.deliveryMinutes,it.deliveryFee,it.isOpen)})
                response
            } catch(error:Exception) {
                val cached=dao.restaurants().first()
                if(cached.isEmpty()) throw error
                val filtered=cached.filter{(q.isBlank()||it.name.contains(q,true)||it.cuisine.contains(q,true))&&(cuisine.isBlank()||it.cuisine.equals(cuisine,true))}
                    .map{RestaurantDto(it.id,it.name,it.cuisine,it.description,it.image,it.rating,it.deliveryMinutes,it.deliveryFee,it.isOpen)}
                RestaurantsResponse(filtered,filtered.map{it.cuisine}.distinct())
            }
        })
    }
    suspend fun menu(id:Int):MenuResponse {
        try {
            val response=api.menu(id)
            dao.saveMenu(response.categories.flatMap{c->c.items.map{i->CachedMenuItem(i.id,id,c.id,c.name,i.name,i.description,i.image,i.price)}})
            return response
        } catch(error:Exception) {
            val restaurant=dao.restaurants().first().firstOrNull{it.id==id}?:throw error
            val cached=dao.menu(id).first()
            if(cached.isEmpty())throw error
            val groups=cached.groupBy{it.categoryId}
            return MenuResponse(RestaurantDto(restaurant.id,restaurant.name,restaurant.cuisine,restaurant.description,restaurant.image,restaurant.rating,restaurant.deliveryMinutes,restaurant.deliveryFee,restaurant.isOpen),groups.values.map{items->val first=items.first();CategoryDto(first.categoryId,first.categoryName,items.map{MenuItemDto(it.id,it.name,it.description,it.image,it.price,categoryId=it.categoryId)})})
        }
    }
    suspend fun login(email:String,password:String)=api.login(AuthBody(email,password)).also{token.token=it.token;token.role=it.user.role}
    suspend fun register(name:String,email:String,password:String,phone:String)=api.register(RegisterBody(name,email,password,phone)).also{token.token=it.token;token.role=it.user.role}
    suspend fun logout(){runCatching{api.logout()};token.clear()}
    suspend fun cart()=api.cart().cart
    suspend fun addItem(id:Int,quantity:Int=1)=api.addItem(mapOf("menuItemId" to id,"quantity" to quantity)).cart
    suspend fun updateItem(id:Int,quantity:Int)=api.updateItem(id,mapOf("quantity" to quantity)).cart
    suspend fun addresses()=api.addresses().addresses
    suspend fun me()=api.me().user
    suspend fun orders()=api.orders().orders
    suspend fun order(id:Int)=api.order(id).order
}
