package com.foodgo.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foodgo.app.data.remote.*
import com.foodgo.app.data.repository.FoodGoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UiState(val loading:Boolean=false,val message:String?=null,val user:UserDto?=null,val restaurants:List<RestaurantDto> = emptyList(),val cuisines:List<String> = emptyList(),val menu:MenuResponse?=null,val cart:CartDto?=null,val addresses:List<AddressDto> = emptyList(),val orders:List<OrderDto> = emptyList(),val adminCategories:List<CategoryDto> = emptyList(),val adminStats:Map<String,Any> = emptyMap(),val selectedOrder:OrderDto?=null)
@HiltViewModel class FoodGoViewModel @Inject constructor(private val repo:FoodGoRepository,private val api:FoodGoApi,private val session:TokenStore):ViewModel(){
    private val _state=MutableStateFlow(UiState(user=if(session.token!=null) UserDto(0,"FoodGo user","","",session.role?: "customer") else null))
    val state=_state.asStateFlow()
    private inline fun update(block:UiState.()->UiState){_state.value=_state.value.block()}
    private fun launch(block:suspend ()->Unit){viewModelScope.launch{update{copy(loading=true,message=null)};try{block()}catch(e:Exception){update{copy(message=e.message?: "Something went wrong.")}}finally{update{copy(loading=false)}}}}
    fun auth(name:String,email:String,password:String,phone:String,register:Boolean,done:()->Unit)=launch{
        val result=if(register)repo.register(name,email,password,phone) else repo.login(email,password)
        update{copy(user=result.user,message="Welcome, "+result.user.name)}
        if(result.user.role=="customer")loadRestaurants()
        done()
    }
    fun loadRestaurants(q:String="",cuisine:String="")=launch{
        val response=repo.restaurants(q,cuisine).first().getOrThrow()
        update{copy(restaurants=response.restaurants,cuisines=response.cuisines)}
    }
    fun loadMenu(id:Int)=launch{update{copy(menu=repo.menu(id))}}
    fun loadCart()=launch{update{copy(cart=repo.cart(),addresses=repo.addresses())}}
    fun loadProfile()=launch{update{copy(user=repo.me(),addresses=repo.addresses())}}
    fun updateProfile(name:String,phone:String)=launch{val u=api.updateProfile(mapOf("name" to name,"phone" to phone)).user;update{copy(user=u,message="Profile updated.")}}
    fun addItem(id:Int)=launch{update{copy(cart=repo.addItem(id))}}
    fun reorder(order:OrderDto)=launch{order.items.forEach{item->item.menuItemId?.let{repo.addItem(it,item.quantity)}};update{copy(cart=repo.cart(),message="Items added to your cart.")}}
    fun quantity(id:Int,count:Int)=launch{update{copy(cart=repo.updateItem(id,count))}}
    fun loadOrders()=launch{update{copy(orders=if(session.role=="restaurant_admin")api.adminOrders().orders else if(session.role=="driver")api.driverOrders().orders else repo.orders())}}
    fun checkout(addressId:Int,payment:String,promo:String,done:()->Unit)=launch{
        val key=java.util.UUID.randomUUID().toString()
        val body=mapOf<String,Any?>("addressId" to addressId,"paymentMethod" to payment,"promoCode" to promo.ifBlank{null},"idempotencyKey" to key)
        val order=api.checkout(key,body).order;update{copy(selectedOrder=order,message="Order #"+order.id+" placed successfully")};done()
    }
    fun addAddress(label:String,street:String,city:String)=launch{api.addAddress(mapOf("label" to label,"street" to street,"city" to city,"notes" to "","isDefault" to state.value.addresses.isEmpty()));update{copy(addresses=repo.addresses())}}
    fun deleteAddress(id:Int)=launch{api.deleteAddress(id);update{copy(addresses=repo.addresses())}}
    fun updateAddress(id:Int,label:String,street:String,city:String)=launch{api.updateAddress(id,mapOf("label" to label,"street" to street,"city" to city,"notes" to "","isDefault" to (state.value.addresses.firstOrNull{it.id==id}?.isDefault?:false)));update{copy(addresses=repo.addresses(),message="Address updated.")}}
    fun adminMenu()=launch{update{copy(adminCategories=api.adminMenu()["categories"].orEmpty(),adminStats=api.adminStats()["stats"] as? Map<String,Any>?:emptyMap())}}
    fun createCategory(name:String)=launch{api.addCategory(mapOf("name" to name,"sortOrder" to state.value.adminCategories.size));update{copy(adminCategories=api.adminMenu()["categories"].orEmpty(),message="Category added.")}}
    fun updateCategory(id:Int,name:String)=launch{api.updateCategory(id,mapOf("name" to name,"sortOrder" to state.value.adminCategories.indexOfFirst{it.id==id}));update{copy(adminCategories=api.adminMenu()["categories"].orEmpty(),message="Category updated.")}}
    fun deleteCategory(id:Int)=launch{api.deleteCategory(id);update{copy(adminCategories=api.adminMenu()["categories"].orEmpty(),message="Category deleted.")}}
    fun createMenuItem(name:String,description:String,price:Int,categoryId:Int,image:String,editId:Int?=null)=launch{
        val body=mapOf("name" to name,"description" to description,"price" to price,"categoryId" to categoryId,"image" to image,"available" to true)
        if(editId==null)api.addMenuItem(body) else api.updateMenuItem(editId,body)
        update{copy(adminCategories=api.adminMenu()["categories"].orEmpty(),message=if(editId==null)"Menu item added." else "Menu item updated.")}
    }
    fun removeMenuItem(id:Int)=launch{api.deleteMenuItem(id);update{copy(adminCategories=api.adminMenu()["categories"].orEmpty(),message="Menu item removed.")}}
    fun validatePromo(code:String)=launch{val result=api.validatePromo(mapOf("code" to code));update{copy(message="Promo applied. Discount EGP "+((result["discount"] as? Number)?.toInt()?.div(100.0)?:0.0))}}
    fun rate(orderId:Int,score:Int,comment:String)=launch{api.rate(mapOf("orderId" to orderId,"score" to score,"comment" to comment));update{copy(message="Thanks for rating your order.")}}
    fun status(orderId:Int,status:String)=launch{api.setStatus(orderId,mapOf("status" to status));loadOrders()}
    fun delivered(orderId:Int)=launch{api.delivered(orderId);loadOrders()}
    fun logout()=launch{repo.logout();update{UiState()}}
    fun clearMessage(){update{copy(message=null)}}
}
