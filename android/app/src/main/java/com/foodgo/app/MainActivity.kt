package com.foodgo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import coil.compose.AsyncImage
import com.foodgo.app.data.remote.*
import com.foodgo.app.ui.FoodGoViewModel
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale

@AndroidEntryPoint class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);setContent {
        FoodGoTheme {
            FoodGoScreen()
        }
    }}
}
@Composable private fun FoodGoTheme(content:@Composable ()->Unit){
    MaterialTheme(colorScheme=lightColorScheme(primary=androidx.compose.ui.graphics.Color(0xFFE9603A),onPrimary=androidx.compose.ui.graphics.Color.White,secondary=androidx.compose.ui.graphics.Color(0xFF277C68),background=androidx.compose.ui.graphics.Color(0xFFFFF8F3),surface=androidx.compose.ui.graphics.Color.White),content=content)
}


@Composable
fun FoodGoScreen(vm: FoodGoViewModel = hiltViewModel()) {
    val state by vm.state.collectAsState()
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (state.user != null) {
                NavigationBar {
                    NavigationBarItem(
                        selected = false,
                        onClick = { nav.navigate("home") },
                        icon = { Icon(Icons.Default.Home, null) },
                        label = { Text("Home") }
                    )

                    NavigationBarItem(
                        selected = false,
                        onClick = {
                            if (state.user?.role == "customer") {
                                vm.loadCart()
                                nav.navigate("cart")
                            } else {
                                vm.loadOrders()
                                nav.navigate("orders")
                            }
                        },
                        icon = { Icon(Icons.Default.ShoppingCart, null) },
                        label = {
                            Text(
                                if (state.user?.role == "customer")
                                    "Cart" else "Orders"
                            )
                        }
                    )

                    NavigationBarItem(
                        selected = false,
                        onClick = {
                            vm.logout()
                            nav.navigate("login") {
                                popUpTo(0)
                            }
                        },
                        icon = { Icon(Icons.Default.ExitToApp, null) },
                        label = { Text("Sign out") }
                    )

                    NavigationBarItem(
                        selected = false,
                        onClick = {
                            vm.loadProfile()
                            nav.navigate("profile")
                        },
                        icon = { Icon(Icons.Default.Person, null) },
                        label = { Text("Profile") }
                    )
                }
            }
        }
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            NavHost(
                navController = nav,
                startDestination = if (state.user == null) "login" else "home"
            ) {
                composable("login") {
                    AuthScreen(false, state.loading) { n, e, p, ph ->
                        vm.auth(n, e, p, ph, false) {
                            nav.navigate("home") {
                                popUpTo("login") { inclusive = true }
                            }
                        }
                    }

                    TextButton(
                        onClick = { nav.navigate("register") },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        Text("Create an account")
                    }
                }

                composable("register") {
                    AuthScreen(true, state.loading) { n, e, p, ph ->
                        vm.auth(n, e, p, ph, true) {
                            nav.navigate("home") {
                                popUpTo("register") { inclusive = true }
                            }
                        }
                    }
                }

                composable("home") {
                    if (state.user?.role == "customer") {
                        RestaurantScreen(state, vm) {
                            nav.navigate("menu/$it")
                        }
                    } else if (state.user?.role == "restaurant_admin") {
                        AdminHome(state, vm)
                    } else {
                        RoleHome(state, vm)
                    }
                }

                composable(
                    "menu/{id}",
                    arguments = listOf(navArgument("id") {
                        type = NavType.IntType
                    })
                ) { entry ->
                    val id = entry.arguments?.getInt("id") ?: 1
                    LaunchedEffect(id) { vm.loadMenu(id) }
                    MenuScreen(state, vm) {
                        nav.navigate("cart")
                    }
                }

                composable("cart") {
                    CartScreen(state, vm)
                }

                composable("profile") {
                    ProfileScreen(state, vm)
                }

                composable("orders") {
                    LaunchedEffect(Unit) { vm.loadOrders() }
                    OrdersScreen(state, vm)
                }
            }

            if (state.loading) {
                LinearProgressIndicator(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                )
            }
        }
    }
}
@Composable private fun Page(title:String,content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxSize().padding(horizontal=20.dp,vertical=14.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){Text(title,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold);content()}
}
@Composable private fun AuthScreen(register:Boolean,loading:Boolean,onSubmit:(String,String,String,String)->Unit){
    var name by remember{mutableStateOf("")};var email by remember{mutableStateOf("")};var password by remember{mutableStateOf("")};var phone by remember{mutableStateOf("")}
    Column(Modifier.fillMaxSize().padding(28.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
        Text("FoodGo",style=MaterialTheme.typography.displaySmall,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.ExtraBold);Text(if(register)"Fresh food, delivered." else "Welcome back")
        Spacer(Modifier.height(20.dp))
        if(register)OutlinedTextField(name,{name=it},label={Text("Full name")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(email,{email=it},label={Text("Email")},singleLine=true,modifier=Modifier.fillMaxWidth())
        if(register)OutlinedTextField(phone,{phone=it},label={Text("Phone")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(password,{password=it},label={Text("Password (8+ characters)")},singleLine=true,visualTransformation=PasswordVisualTransformation(),modifier=Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp));Button(enabled=!loading&&email.contains("@")&&password.length>=8&&(!register||name.length>=2),onClick={onSubmit(name,email,password,phone)},modifier=Modifier.fillMaxWidth()){Text(if(register)"Create account" else "Sign in")}
    }
}
@Composable private fun RestaurantScreen(state:com.foodgo.app.ui.UiState,vm:FoodGoViewModel,onRestaurant:(Int)->Unit){
    var query by remember{mutableStateOf("")};var selected by remember{mutableStateOf("")}
    LaunchedEffect(Unit){if(state.restaurants.isEmpty())vm.loadRestaurants()}
    Page("Find your meal"){
        OutlinedTextField(query,{query=it;vm.loadRestaurants(it,selected)},Modifier.fillMaxWidth(),placeholder={Text("Search restaurants or cuisine")},leadingIcon={Icon(Icons.Default.Search,null)},singleLine=true)
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){item{FilterChip(selected.isEmpty(),{selected="";vm.loadRestaurants(query,"")},label={Text("All")})};items(state.cuisines){c->FilterChip(selected==c,{selected=if(selected==c)"" else c;vm.loadRestaurants(query,selected)},label={Text(c)})}}
        if(state.restaurants.isEmpty()&&!state.loading)Text("No restaurants found. Try another search.")
        LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){items(state.restaurants){r->RestaurantCard(r){onRestaurant(r.id)}}}
    }
}
@Composable private fun RestaurantCard(r:RestaurantDto,onClick:()->Unit){
    Card(Modifier.fillMaxWidth().clickable(onClick=onClick),shape=RoundedCornerShape(20.dp)){Column{
        AsyncImage(model=r.image,contentDescription=r.name,modifier=Modifier.fillMaxWidth().height(165.dp))
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){Text(r.name,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text(r.cuisine+" • ★ "+String.format(Locale.US,"%.1f",r.rating)+" • "+r.deliveryMinutes+" min");Text(r.description,maxLines=2,style=MaterialTheme.typography.bodySmall)}
    }}
}
@Composable private fun MenuScreen(state:com.foodgo.app.ui.UiState,vm:FoodGoViewModel,onCart:()->Unit){
    val menu=state.menu
    Page(menu?.restaurant?.name?:"Menu"){
        if(menu==null)Text("Loading menu…") else LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){
            item{Text(menu.restaurant.cuisine+" • "+menu.restaurant.deliveryMinutes+" min • Delivery EGP "+money(menu.restaurant.deliveryFee))}
            menu.categories.forEach{c->item{Text(c.name,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)};items(c.items){i->MenuItemCard(i){vm.addItem(i.id)}}}
            item{Button(onClick=onCart,Modifier.fillMaxWidth()){Text("View cart")}}
        }
    }
}
@Composable private fun MenuItemCard(i:MenuItemDto,onAdd:()->Unit){
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)){Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f)){Text(i.name,fontWeight=FontWeight.Bold);Text(i.description,style=MaterialTheme.typography.bodySmall);Text("EGP "+money(i.price),color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)}
        AsyncImage(model=i.image,contentDescription=i.name,Modifier.size(76.dp));IconButton(onClick=onAdd){Icon(Icons.Default.AddCircle,null,tint=MaterialTheme.colorScheme.primary)}
    }}
}
@Composable private fun CartScreen(state:com.foodgo.app.ui.UiState,vm:FoodGoViewModel){
    var addressId by remember{mutableIntStateOf(0)};var payment by remember{mutableStateOf("Cash on Delivery")};var promo by remember{mutableStateOf("")}
    LaunchedEffect(Unit){if(state.cart==null)vm.loadCart()}
    Page("Your cart"){
        val cart=state.cart
        if(cart==null)Text("Loading your cart…") else if(cart.items.isEmpty())Text("Your cart is empty. Explore restaurants to add something delicious.") else {
            LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)){items(cart.items){i->Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(i.name,fontWeight=FontWeight.Bold);Text("EGP "+money(i.price)+" × "+i.quantity)};IconButton(onClick={vm.quantity(i.id,i.quantity-1)}){Icon(Icons.Default.Remove,null)};IconButton(onClick={vm.quantity(i.id,i.quantity+1)}){Icon(Icons.Default.Add,null)}}}}
            Text("Subtotal  EGP "+money(cart.subtotal));Text("Delivery  EGP "+money(cart.deliveryFee))
            OutlinedTextField(promo,{promo=it},label={Text("Promo code")},singleLine=true,modifier=Modifier.fillMaxWidth());TextButton(onClick={vm.validatePromo(promo)}){Text("Apply promo")}
            if(state.addresses.isEmpty()){
                var street by remember{mutableStateOf("")};var city by remember{mutableStateOf("Cairo")}
                OutlinedTextField(street,{street=it},label={Text("Delivery street")},modifier=Modifier.fillMaxWidth());OutlinedTextField(city,{city=it},label={Text("City")},modifier=Modifier.fillMaxWidth())
                Button(onClick={if(street.isNotBlank())vm.addAddress("Home",street,city)}){Text("Save delivery address")}
            }else{Text("Deliver to");state.addresses.forEach{a->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected=addressId==a.id,onClick={addressId=a.id});Text(a.label+": "+a.street+", "+a.city,Modifier.weight(1f));TextButton(onClick={vm.deleteAddress(a.id)}){Text("Delete")}};if(addressId==0)addressId=state.addresses.first().id}}
            Text("Payment method");Row{FilterChip(payment=="Cash on Delivery",{payment="Cash on Delivery"},label={Text("Cash")});Spacer(Modifier.width(8.dp));FilterChip(payment=="Simulated card",{payment="Simulated card"},label={Text("Simulated card")})}
            Text("Total before promo  EGP "+money(cart.total),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
            Button(enabled=addressId>0,onClick={vm.checkout(addressId,payment,promo){vm.loadOrders()}},modifier=Modifier.fillMaxWidth()){Text("Place order")}
        }
    }
}
@Composable private fun OrdersScreen(state:com.foodgo.app.ui.UiState,vm:FoodGoViewModel){
    LaunchedEffect(Unit){while(true){kotlinx.coroutines.delay(15000);vm.loadOrders()}}
    Page(if(state.user?.role=="restaurant_admin")"Restaurant orders" else if(state.user?.role=="driver")"Assigned deliveries" else "Your orders"){
        if(state.orders.isEmpty()&&!state.loading)Text("No orders yet.")
        LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp)){items(state.orders){OrderCard(it,state.user?.role.orEmpty(),vm)}}
    }
}
@Composable private fun OrderCard(o:OrderDto,role:String,vm:FoodGoViewModel){
    Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
        Text("Order #"+o.id+" · "+o.restaurantName,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium);Text(o.status,color=MaterialTheme.colorScheme.primary,fontWeight=FontWeight.Bold)
        Text(o.deliveryAddress);Text("EGP "+money(o.total)+" · "+o.paymentMethod);o.items.forEach{Text(it.quantity.toString()+" × "+it.name)}
        Text("Tracking history",fontWeight=FontWeight.SemiBold);o.statusHistory.forEach{Text("• "+it.status+"  "+it.createdAt.orEmpty())}
        if(role=="restaurant_admin")Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){if(o.status=="Placed")Button(onClick={vm.status(o.id,"Preparing")}){Text("Accept")};if(o.status=="Preparing")Button(onClick={vm.status(o.id,"On the way")}){Text("Ready for pickup")}}
        if(role=="driver"&&o.status=="On the way")Button(onClick={vm.delivered(o.id)}){Text("Mark delivered")}
        if(role=="customer")TextButton(onClick={vm.reorder(o)}){Text("Order again")}
        if(role=="customer"&&o.status=="Delivered")Row{(1..5).forEach{score->TextButton(onClick={vm.rate(o.id,score,"")}){Text("★")}}}
    }}
}
@Composable private fun ProfileScreen(state:com.foodgo.app.ui.UiState,vm:FoodGoViewModel){
    var name by remember(state.user?.name){mutableStateOf(state.user?.name.orEmpty())};var phone by remember(state.user?.phone){mutableStateOf(state.user?.phone.orEmpty())}
    var selected by remember{mutableIntStateOf(0)};var street by remember{mutableStateOf("")};var city by remember{mutableStateOf("")}
    Page("Your profile"){
        OutlinedTextField(name,{name=it},label={Text("Name")},modifier=Modifier.fillMaxWidth())
        OutlinedTextField(state.user?.email.orEmpty(),{},label={Text("Email")},readOnly=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(phone,{phone=it},label={Text("Phone")},modifier=Modifier.fillMaxWidth())
        Button(onClick={vm.updateProfile(name,phone)}){Text("Save profile")}
        Text("Saved delivery addresses",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        state.addresses.forEach{a->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(selected==a.id,{selected=a.id;street=a.street;city=a.city});Text(a.label+" · "+a.street+", "+a.city,Modifier.weight(1f));TextButton(onClick={vm.deleteAddress(a.id)}){Text("Delete")}}}
        if(selected>0){OutlinedTextField(street,{street=it},label={Text("Street")},modifier=Modifier.fillMaxWidth());OutlinedTextField(city,{city=it},label={Text("City")},modifier=Modifier.fillMaxWidth());Button(onClick={state.addresses.firstOrNull{it.id==selected}?.let{vm.updateAddress(it.id,it.label,street,city)}}){Text("Update address")}}
    }
}
@Composable private fun RoleHome(state:com.foodgo.app.ui.UiState,vm:FoodGoViewModel){LaunchedEffect(Unit){vm.loadOrders()};OrdersScreen(state,vm)}
@Composable private fun AdminHome(state:com.foodgo.app.ui.UiState,vm:FoodGoViewModel){
    var category by remember{mutableStateOf("")};var categoryEditId by remember{mutableIntStateOf(0)};var itemName by remember{mutableStateOf("")};var itemDescription by remember{mutableStateOf("")};var itemImage by remember{mutableStateOf("")};var price by remember{mutableStateOf("")};var categoryId by remember{mutableIntStateOf(0)};var itemEditId by remember{mutableIntStateOf(0)}
    LaunchedEffect(Unit){vm.loadOrders();vm.adminMenu()}
    Page("Restaurant dashboard"){
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)){item{FilterChip(false,{vm.loadOrders()},label={Text("Orders")})};item{FilterChip(false,{vm.adminMenu()},label={Text("Menu")})}}
        OutlinedTextField(category,{category=it},label={Text("New category")},modifier=Modifier.fillMaxWidth())
        Button(enabled=category.length>=2,onClick={if(categoryEditId==0)vm.createCategory(category)else vm.updateCategory(categoryEditId,category);category="";categoryEditId=0}){Text(if(categoryEditId==0)"Add category" else "Save category")}
        if(state.adminCategories.isNotEmpty()){
            Text("Add menu item",fontWeight=FontWeight.Bold)
            OutlinedTextField(itemName,{itemName=it},label={Text("Item name")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(itemDescription,{itemDescription=it},label={Text("Description")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(itemImage,{itemImage=it},label={Text("Image URL")},modifier=Modifier.fillMaxWidth())
            OutlinedTextField(price,{price=it.filter(Char::isDigit)},label={Text("Price in minor units")},modifier=Modifier.fillMaxWidth())
            Row {state.adminCategories.forEach{c->FilterChip(categoryId==c.id,{categoryId=c.id},label={Text(c.name)})}}
            Button(enabled=itemName.length>=2&&price.isNotBlank()&&categoryId>0,onClick={vm.createMenuItem(itemName,itemDescription,price.toIntOrNull()?:0,categoryId,itemImage,itemEditId.takeIf{it>0});itemName="";itemDescription="";itemImage="";price="";itemEditId=0}){Text(if(itemEditId==0)"Save item" else "Update item")}
            Text("Sales: EGP "+money((state.adminStats["revenue"] as? Number)?.toInt()?:0)+" · "+(state.adminStats["order_count"]?.toString()?: "0")+" orders")
            state.adminCategories.forEach{c->Row(verticalAlignment=Alignment.CenterVertically){Text(c.name,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);TextButton(onClick={categoryEditId=c.id;category=c.name}){Text("Edit")};TextButton(onClick={vm.deleteCategory(c.id)}){Text("Delete")}}
                c.items.forEach{i->Row(verticalAlignment=Alignment.CenterVertically){Text(i.name+" · EGP "+money(i.price),Modifier.weight(1f));TextButton(onClick={itemName=i.name;itemDescription=i.description;itemImage=i.image;price=i.price.toString();categoryId=i.categoryId;itemEditId=i.id}){Text("Edit")};TextButton(onClick={vm.removeMenuItem(i.id)}){Text("Remove")}}}
            }
        }
        Text("Incoming orders",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
        LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)){items(state.orders){OrderCard(it,"restaurant_admin",vm)}}
    }
}
private fun money(cents:Int)=String.format(Locale.US,"%.2f",cents/100.0)
