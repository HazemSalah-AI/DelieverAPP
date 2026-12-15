from datetime import datetime, timezone
from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy import func, select
from sqlalchemy.orm import Session
from .database import get_db
from .models import *
from .schemas import *
from .security import current_user, passwords, roles, token_for

router = APIRouter()
def user_view(u): return {"id":u.id,"name":u.name,"email":u.email,"phone":u.phone,"role":u.role,"restaurantId":u.restaurant_id}
def address_view(a): return {"id":a.id,"label":a.label,"street":a.street,"city":a.city,"notes":a.notes,"isDefault":a.is_default}
def log_status(db, order, status, actor, note=""):
    db.add(OrderStatusLog(order_id=order.id,status=status,changed_by=actor.id if actor else None,note=note))
def cart_data(db, uid):
    c=db.scalar(select(Cart).where(Cart.user_id==uid))
    if not c: return {"items":[],"restaurantId":None,"restaurantName":None,"subtotal":0,"deliveryFee":0,"total":0}
    r=db.get(Restaurant,c.restaurant_id) if c.restaurant_id else None
    rows=db.execute(select(CartItem,MenuItem).join(MenuItem,MenuItem.id==CartItem.menu_item_id).where(CartItem.cart_id==c.id)).all()
    items=[{"id":m.id,"name":m.name,"description":m.description,"image":m.image,"price":m.price,"quantity":ci.quantity,"restaurant_id":m.restaurant_id} for ci,m in rows]
    subtotal=sum(i["price"]*i["quantity"] for i in items); fee=r.delivery_fee if items else 0
    return {"items":items,"restaurantId":c.restaurant_id,"restaurantName":r.name if r else None,"subtotal":subtotal,"deliveryFee":fee,"total":subtotal+fee}
def promo_for(db, code, subtotal):
    if not code: return None,0
    p=db.scalar(select(PromoCode).where(func.upper(PromoCode.code)==code.strip().upper(),PromoCode.active.is_(True)))
    if not p or (p.expires_at and p.expires_at.replace(tzinfo=timezone.utc)<datetime.now(timezone.utc)): raise HTTPException(400,"That promo code is invalid or has expired.")
    if subtotal<p.min_subtotal: raise HTTPException(400,"Your cart does not meet the promo minimum.")
    d=(subtotal*p.discount_value//100 if p.discount_type=="percent" else p.discount_value)
    if p.max_discount: d=min(d,p.max_discount)
    return p,min(d,subtotal)
def order_view(db,o):
    items=db.scalars(select(OrderItem).where(OrderItem.order_id==o.id)).all()
    logs=db.scalars(select(OrderStatusLog).where(OrderStatusLog.order_id==o.id).order_by(OrderStatusLog.id)).all()
    return {"id":o.id,"restaurantId":o.restaurant_id,"restaurantName":db.get(Restaurant,o.restaurant_id).name,"status":o.status,"paymentMethod":o.payment_method,"paymentStatus":o.payment_status,"subtotal":o.subtotal,"deliveryFee":o.delivery_fee,"discount":o.discount,"total":o.total,"promoCode":o.promo_code,"customerName":o.customer_name,"deliveryAddress":o.delivery_address,"createdAt":o.created_at.isoformat() if o.created_at else None,"items":[{"menuItemId":i.menu_item_id,"name":i.item_name,"price":i.unit_price,"quantity":i.quantity} for i in items],"statusHistory":[{"status":l.status,"note":l.note,"createdAt":l.created_at.isoformat() if l.created_at else None} for l in logs]}
def scoped_order(db, oid, u):
    o=db.get(Order,oid)
    if not o or (u.role=="customer" and o.user_id!=u.id) or (u.role=="restaurant_admin" and o.restaurant_id!=u.restaurant_id) or (u.role=="driver" and o.driver_id!=u.id): raise HTTPException(404,"Order not found.")
    return o

@router.get("/health")
def health(): return {"status":"ok","service":"FoodGo API"}
@router.post("/auth/register",status_code=201)
def register(body:Register,db:Session=Depends(get_db)):
    email=body.email.strip().lower()
    if db.scalar(select(User).where(User.email==email)): raise HTTPException(409,"An account with this email already exists.")
    u=User(name=body.name.strip(),email=email,password_hash=passwords.hash(body.password),phone=body.phone.strip(),role="customer")
    db.add(u); db.commit(); db.refresh(u)
    return {"token":token_for(u),"user":user_view(u)}
@router.post("/auth/login")
def login(body:Login,db:Session=Depends(get_db)):
    u=db.scalar(select(User).where(User.email==body.email.strip().lower()))
    if not u or not passwords.verify(body.password,u.password_hash): raise HTTPException(401,"Email or password is incorrect.")
    return {"token":token_for(u),"user":user_view(u)}
@router.post("/auth/logout")
def logout(_=Depends(current_user)): return {"ok":True}
@router.get("/users/me")
def me(u=Depends(current_user)): return {"user":user_view(u)}
@router.patch("/users/me")
def edit_me(body:ProfilePatch,u=Depends(current_user),db:Session=Depends(get_db)):
    for k,v in body.model_dump(exclude_unset=True).items(): setattr(u,k,v.strip() if v else v)
    db.commit();db.refresh(u);return {"user":user_view(u)}

@router.get("/addresses")
def addresses(u=Depends(current_user),db:Session=Depends(get_db)): return {"addresses":[address_view(a) for a in db.scalars(select(Address).where(Address.user_id==u.id).order_by(Address.is_default.desc(),Address.id))]}
@router.post("/addresses",status_code=201)
def add_address(b:AddressIn,u=Depends(current_user),db:Session=Depends(get_db)):
    if b.isDefault:
        for a in db.scalars(select(Address).where(Address.user_id==u.id)): a.is_default=False
    a=Address(user_id=u.id,label=b.label.strip(),street=b.street.strip(),city=b.city.strip(),notes=b.notes,is_default=b.isDefault);db.add(a);db.commit();db.refresh(a);return {"address":address_view(a)}
@router.patch("/addresses/{aid}")
def edit_address(aid:int,b:AddressIn,u=Depends(current_user),db:Session=Depends(get_db)):
    a=db.scalar(select(Address).where(Address.id==aid,Address.user_id==u.id))
    if not a: raise HTTPException(404,"Address not found.")
    if b.isDefault:
        for other in db.scalars(select(Address).where(Address.user_id==u.id)): other.is_default=False
    for k,v in b.model_dump().items(): setattr(a,{"isDefault":"is_default"}.get(k,k),v)
    db.commit();return {"address":address_view(a)}
@router.delete("/addresses/{aid}")
def delete_address(aid:int,u=Depends(current_user),db:Session=Depends(get_db)):
    a=db.scalar(select(Address).where(Address.id==aid,Address.user_id==u.id))
    if not a: raise HTTPException(404,"Address not found.")
    db.delete(a);db.commit();return {"ok":True}

@router.get("/restaurants")
def restaurants(q:str="",cuisine:str="",db:Session=Depends(get_db)):
    stmt=select(Restaurant)
    if q: stmt=stmt.where((Restaurant.name.ilike(f"%{q}%"))|(Restaurant.description.ilike(f"%{q}%"))|(Restaurant.cuisine.ilike(f"%{q}%")))
    if cuisine: stmt=stmt.where(func.lower(Restaurant.cuisine)==cuisine.lower())
    rows=db.scalars(stmt.order_by(Restaurant.rating.desc())).all()
    return {"restaurants":[{"id":r.id,"name":r.name,"cuisine":r.cuisine,"description":r.description,"image":r.image,"rating":r.rating,"deliveryMinutes":r.delivery_minutes,"deliveryFee":r.delivery_fee,"isOpen":r.is_open} for r in rows],"cuisines":db.scalars(select(Restaurant.cuisine).distinct().order_by(Restaurant.cuisine)).all()}
@router.get("/restaurants/{rid}/menu")
def menu(rid:int,db:Session=Depends(get_db)):
    r=db.get(Restaurant,rid)
    if not r: raise HTTPException(404,"Restaurant not found.")
    cats=db.scalars(select(MenuCategory).where(MenuCategory.restaurant_id==rid).order_by(MenuCategory.sort_order)).all()
    return {"restaurant":{"id":r.id,"name":r.name,"cuisine":r.cuisine,"description":r.description,"image":r.image,"rating":r.rating,"deliveryMinutes":r.delivery_minutes,"deliveryFee":r.delivery_fee},"categories":[{"id":c.id,"name":c.name,"items":[{"id":i.id,"name":i.name,"description":i.description,"image":i.image,"price":i.price,"available":i.available,"categoryId":i.category_id} for i in db.scalars(select(MenuItem).where(MenuItem.category_id==c.id,MenuItem.available.is_(True))) ]} for c in cats]}

@router.get("/cart")
def get_cart(u=Depends(roles("customer")),db:Session=Depends(get_db)):return {"cart":cart_data(db,u.id)}
@router.post("/cart/items")
def add_cart(b:CartAdd,u=Depends(roles("customer")),db:Session=Depends(get_db)):
    item=db.get(MenuItem,b.menuItemId)
    if not item or not item.available: raise HTTPException(404,"This menu item is unavailable.")
    c=db.scalar(select(Cart).where(Cart.user_id==u.id))
    if c and c.restaurant_id and c.restaurant_id!=item.restaurant_id and db.scalar(select(func.count()).select_from(CartItem).where(CartItem.cart_id==c.id)): raise HTTPException(409,"Clear your cart before switching restaurants.")
    if not c: c=Cart(user_id=u.id,restaurant_id=item.restaurant_id);db.add(c);db.flush()
    c.restaurant_id=item.restaurant_id
    ci=db.scalar(select(CartItem).where(CartItem.cart_id==c.id,CartItem.menu_item_id==item.id))
    if ci: ci.quantity=min(50,ci.quantity+b.quantity)
    else: db.add(CartItem(cart_id=c.id,menu_item_id=item.id,quantity=b.quantity))
    db.commit();return {"cart":cart_data(db,u.id)}
@router.patch("/cart/items/{iid}")
def update_cart(iid:int,b:Quantity,u=Depends(roles("customer")),db:Session=Depends(get_db)):
    c=db.scalar(select(Cart).where(Cart.user_id==u.id));ci=db.scalar(select(CartItem).where(CartItem.menu_item_id==iid,CartItem.cart_id==c.id)) if c else None
    if not ci: raise HTTPException(404,"Cart item not found.")
    if b.quantity==0: db.delete(ci)
    else: ci.quantity=b.quantity
    db.flush()
    if c and not db.scalar(select(func.count()).select_from(CartItem).where(CartItem.cart_id==c.id)): c.restaurant_id=None
    db.commit();return {"cart":cart_data(db,u.id)}
@router.delete("/cart")
def clear_cart(u=Depends(roles("customer")),db:Session=Depends(get_db)):
    c=db.scalar(select(Cart).where(Cart.user_id==u.id))
    if c: db.delete(c);db.commit()
    return {"cart":cart_data(db,u.id)}
@router.post("/promo/validate")
def validate_promo(b:PromoIn,u=Depends(roles("customer")),db:Session=Depends(get_db)):
    c=cart_data(db,u.id)
    if not c["items"]: raise HTTPException(400,"Add something to your cart first.")
    p,d=promo_for(db,b.code,c["subtotal"]);return {"valid":True,"code":p.code,"discount":d,"total":c["total"]-d}

@router.post("/orders",status_code=201)
def place_order(b:Checkout,u=Depends(roles("customer")),db:Session=Depends(get_db)):
    if b.idempotencyKey:
        old=db.scalar(select(Order).where(Order.idempotency_key==b.idempotencyKey))
        if old:
            if old.user_id!=u.id: raise HTTPException(409,"That checkout key is already in use.")
            return {"order":order_view(db,old)}
    c=cart_data(db,u.id)
    if not c["items"]: raise HTTPException(400,"Your cart is empty.")
    a=db.scalar(select(Address).where(Address.id==b.addressId,Address.user_id==u.id))
    if not a: raise HTTPException(400,"Choose one of your saved delivery addresses.")
    if b.paymentMethod not in ("Cash on Delivery","Simulated card"): raise HTTPException(400,"Choose a supported payment method.")
    p,d=promo_for(db,b.promoCode,c["subtotal"])
    driver=db.scalar(select(User).where(User.role=="driver").order_by(User.id))
    o=Order(user_id=u.id,restaurant_id=c["restaurantId"],address_id=a.id,driver_id=driver.id if driver else None,status="Placed",payment_method=b.paymentMethod,payment_status="Paid" if b.paymentMethod=="Simulated card" else "Pending",promo_code=p.code if p else None,subtotal=c["subtotal"],delivery_fee=c["deliveryFee"],discount=d,total=max(0,c["total"]-d),customer_name=u.name,delivery_address=f"{a.street}, {a.city}",idempotency_key=b.idempotencyKey)
    db.add(o);db.flush()
    cart=db.scalar(select(Cart).where(Cart.user_id==u.id))
    for ci,m in db.execute(select(CartItem,MenuItem).join(MenuItem).where(CartItem.cart_id==cart.id)):
        db.add(OrderItem(order_id=o.id,menu_item_id=m.id,item_name=m.name,unit_price=m.price,quantity=ci.quantity))
    log_status(db,o,"Placed",u,"Order received.");db.delete(cart);db.commit();db.refresh(o);return {"order":order_view(db,o)}
@router.get("/orders")
def order_history(u=Depends(roles("customer")),db:Session=Depends(get_db)):
    return {"orders":[order_view(db,o) for o in db.scalars(select(Order).where(Order.user_id==u.id).order_by(Order.created_at.desc()))]}
@router.get("/orders/{oid}")
def get_order(oid:int,u=Depends(current_user),db:Session=Depends(get_db)):return {"order":order_view(db,scoped_order(db,oid,u))}
@router.patch("/orders/{oid}/status")
def update_status(oid:int,b:StatusIn,u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    o=scoped_order(db,oid,u); transitions={"Placed":["Preparing","Cancelled"],"Preparing":["On the way","Cancelled"],"On the way":[],"Delivered":[],"Cancelled":[]}
    if b.status not in transitions.get(o.status,[]): raise HTTPException(409,f"Cannot move an order from {o.status} to {b.status}.")
    o.status=b.status;log_status(db,o,b.status,u,b.note);db.commit();return {"order":order_view(db,o)}

@router.get("/admin/menu")
def admin_menu(u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    cats=db.scalars(select(MenuCategory).where(MenuCategory.restaurant_id==u.restaurant_id).order_by(MenuCategory.sort_order)).all()
    return {"categories":[{"id":c.id,"name":c.name,"sortOrder":c.sort_order,"items":[{"id":i.id,"name":i.name,"description":i.description,"image":i.image,"price":i.price,"categoryId":i.category_id,"available":i.available} for i in db.scalars(select(MenuItem).where(MenuItem.category_id==c.id))]} for c in cats]}
@router.post("/admin/menu/categories",status_code=201)
def add_category(b:CategoryIn,u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    c=MenuCategory(restaurant_id=u.restaurant_id,name=b.name.strip(),sort_order=b.sortOrder);db.add(c);db.commit();db.refresh(c);return {"category":{"id":c.id,"name":c.name,"sortOrder":c.sort_order}}
@router.patch("/admin/menu/categories/{cid}")
def edit_category(cid:int,b:CategoryIn,u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    c=db.scalar(select(MenuCategory).where(MenuCategory.id==cid,MenuCategory.restaurant_id==u.restaurant_id))
    if not c: raise HTTPException(404,"Category not found.")
    c.name=b.name.strip();c.sort_order=b.sortOrder;db.commit();return {"category":{"id":c.id,"name":c.name,"sortOrder":c.sort_order}}
@router.delete("/admin/menu/categories/{cid}")
def delete_category(cid:int,u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    c=db.scalar(select(MenuCategory).where(MenuCategory.id==cid,MenuCategory.restaurant_id==u.restaurant_id))
    if not c: raise HTTPException(404,"Category not found.")
    if db.scalar(select(func.count()).select_from(MenuItem).where(MenuItem.category_id==cid)): raise HTTPException(409,"Move or remove menu items before deleting this category.")
    db.delete(c);db.commit();return {"ok":True}
@router.post("/admin/menu",status_code=201)
def add_menu_item(b:MenuIn,u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    c=db.scalar(select(MenuCategory).where(MenuCategory.id==b.categoryId,MenuCategory.restaurant_id==u.restaurant_id))
    if not c: raise HTTPException(400,"Choose a category from your restaurant.")
    i=MenuItem(restaurant_id=u.restaurant_id,category_id=c.id,name=b.name.strip(),description=b.description,image=b.image,price=b.price,available=b.available);db.add(i);db.commit();db.refresh(i);return {"item":{"id":i.id,"name":i.name,"price":i.price}}
@router.patch("/admin/menu/{iid}")
def edit_menu_item(iid:int,b:MenuIn,u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    i=db.scalar(select(MenuItem).where(MenuItem.id==iid,MenuItem.restaurant_id==u.restaurant_id));c=db.scalar(select(MenuCategory).where(MenuCategory.id==b.categoryId,MenuCategory.restaurant_id==u.restaurant_id))
    if not i or not c: raise HTTPException(404,"Menu item or category not found.")
    for k,v in b.model_dump().items(): setattr(i,{"categoryId":"category_id"}.get(k,k),v)
    db.commit();return {"item":{"id":i.id,"name":i.name,"price":i.price}}
@router.delete("/admin/menu/{iid}")
def delete_menu_item(iid:int,u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    i=db.scalar(select(MenuItem).where(MenuItem.id==iid,MenuItem.restaurant_id==u.restaurant_id))
    if not i: raise HTTPException(404,"Menu item not found.")
    i.available=False;db.commit();return {"ok":True}
@router.get("/admin/orders")
def admin_orders(u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    return {"orders":[order_view(db,o) for o in db.scalars(select(Order).where(Order.restaurant_id==u.restaurant_id).order_by(Order.created_at.desc()).limit(100))]}
@router.get("/admin/stats")
def stats(u=Depends(roles("restaurant_admin")),db:Session=Depends(get_db)):
    count,revenue,delivered=db.execute(select(func.count(Order.id),func.coalesce(func.sum(Order.total).filter(Order.status!="Cancelled"),0),func.count(Order.id).filter(Order.status=="Delivered")).where(Order.restaurant_id==u.restaurant_id)).one()
    return {"stats":{"order_count":count,"revenue":revenue,"delivered":delivered}}
@router.get("/driver/orders")
def driver_orders(u=Depends(roles("driver")),db:Session=Depends(get_db)):
    return {"orders":[order_view(db,o) for o in db.scalars(select(Order).where(Order.driver_id==u.id,Order.status.in_(["Placed","Preparing","On the way"])).order_by(Order.created_at))]}
@router.post("/driver/orders/{oid}/delivered")
def mark_delivered(oid:int,u=Depends(roles("driver")),db:Session=Depends(get_db)):
    o=db.scalar(select(Order).where(Order.id==oid,Order.driver_id==u.id))
    if not o: raise HTTPException(404,"Assigned order not found.")
    if o.status!="On the way": raise HTTPException(409,"Only an order on the way can be marked delivered.")
    o.status="Delivered";log_status(db,o,"Delivered",u,"Delivery completed.");db.commit();return {"order":order_view(db,o)}
@router.get("/ratings")
def list_ratings(restaurantId:int|None=None,db:Session=Depends(get_db)):
    stmt=select(Rating,User,Restaurant).join(User,User.id==Rating.user_id).join(Restaurant,Restaurant.id==Rating.restaurant_id)
    if restaurantId: stmt=stmt.where(Rating.restaurant_id==restaurantId)
    return {"ratings":[{"id":r.id,"score":r.score,"comment":r.comment,"customer":usr.name,"restaurant":rest.name,"createdAt":r.created_at.isoformat() if r.created_at else None} for r,usr,rest in db.execute(stmt.order_by(Rating.created_at.desc()).limit(50))]}
@router.post("/ratings",status_code=201)
def add_rating(b:RatingIn,u=Depends(roles("customer")),db:Session=Depends(get_db)):
    o=db.scalar(select(Order).where(Order.id==b.orderId,Order.user_id==u.id,Order.status=="Delivered"))
    if not o: raise HTTPException(400,"You can rate an order after it is delivered.")
    if db.scalar(select(Rating).where(Rating.order_id==o.id)): raise HTTPException(409,"This order already has a rating.")
    r=Rating(user_id=u.id,order_id=o.id,restaurant_id=o.restaurant_id,score=b.score,comment=b.comment);db.add(r);db.flush()
    rest=db.get(Restaurant,o.restaurant_id);rest.rating=db.scalar(select(func.avg(Rating.score)).where(Rating.restaurant_id==rest.id));db.commit()
    return {"rating":{"id":r.id,"score":r.score,"comment":r.comment}}
