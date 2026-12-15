package com.foodgo.app.data.remote

import com.google.gson.annotations.SerializedName
import retrofit2.http.*

data class UserDto(val id:Int,val name:String,val email:String,val phone:String="",val role:String="customer",val restaurantId:Int?=null)
data class AuthDto(val token:String,val user:UserDto)
data class AuthBody(val email:String,val password:String)
data class RegisterBody(val name:String,val email:String,val password:String,val phone:String="")
data class RestaurantDto(val id:Int,val name:String,val cuisine:String,val description:String="",val image:String="",val rating:Double=0.0,val deliveryMinutes:Int=30,val deliveryFee:Int=0,val isOpen:Boolean=true)
data class MenuItemDto(val id:Int,val name:String,val description:String="",val image:String="",val price:Int,val available:Boolean=true,val categoryId:Int=0,val quantity:Int=1)
data class CategoryDto(val id:Int,val name:String,val items:List<MenuItemDto> = emptyList())
data class MenuResponse(val restaurant:RestaurantDto,val categories:List<CategoryDto>)
data class RestaurantsResponse(val restaurants:List<RestaurantDto>,val cuisines:List<String>)
data class CartDto(val items:List<MenuItemDto> = emptyList(),val restaurantId:Int?=null,val restaurantName:String?=null,val subtotal:Int=0,val deliveryFee:Int=0,val total:Int=0)
data class CartResponse(val cart:CartDto)
data class AddressDto(val id:Int,val label:String,val street:String,val city:String,val notes:String="",val isDefault:Boolean=false)
data class AddressesResponse(val addresses:List<AddressDto>)
data class OrderDto(val id:Int,val restaurantId:Int,val restaurantName:String,val status:String,val paymentMethod:String,val paymentStatus:String,val subtotal:Int,val deliveryFee:Int,val discount:Int,val total:Int,val deliveryAddress:String,val items:List<OrderItemDto> = emptyList(),val statusHistory:List<StatusDto> = emptyList())
data class OrderItemDto(val menuItemId:Int?,val name:String,val price:Int,val quantity:Int)
data class StatusDto(val status:String,val note:String="",val createdAt:String?=null)
data class OrdersResponse(val orders:List<OrderDto>)
data class OrderResponse(val order:OrderDto)
data class Envelope<T>(val user:T?=null,val token:String?=null)

interface FoodGoApi {
    @POST("auth/login") suspend fun login(@Body body:AuthBody):AuthDto
    @POST("auth/register") suspend fun register(@Body body:RegisterBody):AuthDto
    @POST("auth/logout") suspend fun logout():Map<String,Boolean>
    @GET("users/me") suspend fun me():Envelope<UserDto>
    @PATCH("users/me") suspend fun updateProfile(@Body body:Map<String,String>):Envelope<UserDto>
    @GET("restaurants") suspend fun restaurants(@Query("q") q:String="",@Query("cuisine") cuisine:String=""):RestaurantsResponse
    @GET("restaurants/{id}/menu") suspend fun menu(@Path("id") id:Int):MenuResponse
    @GET("cart") suspend fun cart():CartResponse
    @POST("cart/items") suspend fun addItem(@Body body:Map<String,Int>):CartResponse
    @PATCH("cart/items/{id}") suspend fun updateItem(@Path("id") id:Int,@Body body:Map<String,Int>):CartResponse
    @DELETE("cart") suspend fun clearCart():CartResponse
    @GET("addresses") suspend fun addresses():AddressesResponse
    @POST("addresses") suspend fun addAddress(@Body body:Map<String,@JvmSuppressWildcards Any>):Map<String,AddressDto>
    @PATCH("addresses/{id}") suspend fun updateAddress(@Path("id") id:Int,@Body body:Map<String,@JvmSuppressWildcards Any>):Map<String,AddressDto>
    @DELETE("addresses/{id}") suspend fun deleteAddress(@Path("id") id:Int):Map<String,Boolean>
    @POST("promo/validate") suspend fun validatePromo(@Body body:Map<String,String>):Map<String,Any>
    @POST("orders") suspend fun checkout(@Header("Idempotency-Key") key:String,@Body body:Map<String,@JvmSuppressWildcards Any?>):OrderResponse
    @GET("orders") suspend fun orders():OrdersResponse
    @GET("orders/{id}") suspend fun order(@Path("id") id:Int):OrderResponse
    @POST("ratings") suspend fun rate(@Body body:Map<String,@JvmSuppressWildcards Any>):Map<String,Any>
    @GET("admin/menu") suspend fun adminMenu():Map<String,List<CategoryDto>>
    @POST("admin/menu/categories") suspend fun addCategory(@Body body:Map<String,@JvmSuppressWildcards Any>):Map<String,Any>
    @PATCH("admin/menu/categories/{id}") suspend fun updateCategory(@Path("id") id:Int,@Body body:Map<String,@JvmSuppressWildcards Any>):Map<String,Any>
    @DELETE("admin/menu/categories/{id}") suspend fun deleteCategory(@Path("id") id:Int):Map<String,Boolean>
    @POST("admin/menu") suspend fun addMenuItem(@Body body:Map<String,@JvmSuppressWildcards Any>):Map<String,Any>
    @PATCH("admin/menu/{id}") suspend fun updateMenuItem(@Path("id") id:Int,@Body body:Map<String,@JvmSuppressWildcards Any>):Map<String,Any>
    @DELETE("admin/menu/{id}") suspend fun deleteMenuItem(@Path("id") id:Int):Map<String,Boolean>
    @GET("admin/orders") suspend fun adminOrders():OrdersResponse
    @GET("admin/stats") suspend fun adminStats():Map<String,Any>
    @PATCH("orders/{id}/status") suspend fun setStatus(@Path("id") id:Int,@Body body:Map<String,String>):OrderResponse
    @GET("driver/orders") suspend fun driverOrders():OrdersResponse
    @POST("driver/orders/{id}/delivered") suspend fun delivered(@Path("id") id:Int):OrderResponse
}
