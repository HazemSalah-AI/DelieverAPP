from sqlalchemy import select
from .database import SessionLocal, Base, engine
from .models import User, Restaurant, MenuCategory, MenuItem, Address, PromoCode
from .security import passwords

def seed():
    Base.metadata.create_all(bind=engine)
    with SessionLocal() as db:
        if db.scalar(select(Restaurant.id).limit(1)): return
        restaurants=[
            ("Saffron & Smoke","Middle Eastern","Charcoal-grilled favorites, fresh wraps, and house-made sauces.","https://images.unsplash.com/photo-1544025162-d76694265947?w=900",4.8,25,2000),
            ("Little Napoli","Italian","Hand-stretched pizza and comforting classics from our wood-fired oven.","https://images.unsplash.com/photo-1513104890138-7c749659a591?w=900",4.7,30,2500),
            ("Green Bowl Co.","Healthy","Colorful grain bowls, crisp greens, and seasonal flavors.","https://images.unsplash.com/photo-1512621776951-a57141f2eefd?w=900",4.9,20,1800),
            ("Wok This Way","Asian","Quick, bold wok-fired noodles and rice made to order.","https://images.unsplash.com/photo-1569718212165-3a8278d5f624?w=900",4.6,35,2200)]
        items=[
            [("From the grill",[("Smoky chicken plate","Flame-grilled chicken, saffron rice, crisp salad.",18900),("Beef kofta wrap","Spiced kofta, pickled onion, tahini.",12900)]),("On the side",[("Crispy potatoes","Za’atar fries with garlic dip.",4900)])],
            [("Pizza",[("Margherita","Tomato, mozzarella, basil.",17900),("Pepperoni classica","Pepperoni, mozzarella, tomato.",21900)]),("Pasta",[("Creamy mushroom rigatoni","Roasted mushroom, parmesan cream.",18900)])],
            [("Signature bowls",[("Harvest bowl","Quinoa, avocado, roasted vegetables.",16900),("Green goddess","Crisp greens, chicken, citrus dressing.",19900)])],
            [("Wok favorites",[("Chili chicken noodles","Wok-tossed noodles, chicken, chili.",16900),("Beef black pepper rice","Tender beef, peppers, jasmine rice.",18900)])]]
        for idx,data in enumerate(restaurants):
            r=Restaurant(name=data[0],cuisine=data[1],description=data[2],image=data[3],rating=data[4],delivery_minutes=data[5],delivery_fee=data[6]);db.add(r);db.flush()
            for sort,(name,foods) in enumerate(items[idx]):
                c=MenuCategory(restaurant_id=r.id,name=name,sort_order=sort);db.add(c);db.flush()
                db.add_all([MenuItem(restaurant_id=r.id,category_id=c.id,name=title,description=desc,image=data[3],price=price) for title,desc,price in foods])
        secret=passwords.hash("FoodGo123!")
        customer=User(name="Alex Morgan",email="customer@foodgo.app",password_hash=secret,phone="01012345678",role="customer")
        manager=User(name="Saffron Manager",email="admin@foodgo.app",password_hash=secret,phone="01055550001",role="restaurant_admin",restaurant_id=1)
        driver=User(name="Sam Driver",email="driver@foodgo.app",password_hash=secret,phone="01055550002",role="driver")
        db.add_all([customer,manager,driver]);db.flush()
        db.add(Address(user_id=customer.id,label="Home",street="14 Garden Street",city="Cairo",notes="Ring the bell",is_default=True))
        db.add_all([PromoCode(code="WELCOME10",discount_type="percent",discount_value=10,min_subtotal=10000,max_discount=5000),PromoCode(code="FREEDELIVERY",discount_type="fixed",discount_value=2000,min_subtotal=0)])
        db.commit()
