import os
import sys
from pathlib import Path
os.environ["DATABASE_URL"] = "sqlite:///./test_foodgo.db"
os.environ["JWT_SECRET"] = "test-secret-key-with-enough-entropy"
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

from fastapi.testclient import TestClient
from app.main import app
from app.database import Base, engine
from app.seed import seed
import pytest

client = TestClient(app)

@pytest.fixture(autouse=True)
def clean_database():
    Base.metadata.drop_all(bind=engine)
    seed()
    yield

def login(email):
    result=client.post("/auth/login",json={"email":email,"password":"FoodGo123!"})
    assert result.status_code==200
    return {"Authorization":"Bearer "+result.json()["token"]}

def test_customer_checkout_and_order_isolation():
    auth=login("customer@foodgo.app")
    restaurants=client.get("/restaurants").json()["restaurants"]
    assert restaurants
    item=client.get("/restaurants/1/menu").json()["categories"][0]["items"][0]
    cart=client.post("/cart/items",headers=auth,json={"menuItemId":item["id"],"quantity":2})
    assert cart.status_code==200
    assert cart.json()["cart"]["subtotal"]==item["price"]*2
    address=client.get("/addresses",headers=auth).json()["addresses"][0]
    order=client.post("/orders",headers=auth,json={"addressId":address["id"],"paymentMethod":"Cash on Delivery","idempotencyKey":"test-order-1"})
    assert order.status_code==201
    assert order.json()["order"]["status"]=="Placed"
    repeated=client.post("/orders",headers=auth,json={"addressId":address["id"],"paymentMethod":"Cash on Delivery","idempotencyKey":"test-order-1"})
    assert repeated.json()["order"]["id"]==order.json()["order"]["id"]
    assert client.get("/admin/orders",headers=auth).status_code==403
    other=client.post("/auth/register",json={"name":"Other Customer","email":"other@example.com","password":"password123"})
    collision=client.post("/orders",headers={"Authorization":"Bearer "+other.json()["token"]},json={"addressId":address["id"],"paymentMethod":"Cash on Delivery","idempotencyKey":"test-order-1"})
    assert collision.status_code==409

def test_admin_and_driver_role_guards():
    customer=login("customer@foodgo.app")
    admin=login("admin@foodgo.app")
    driver=login("driver@foodgo.app")
    assert client.get("/admin/menu",headers=customer).status_code==403
    assert client.get("/driver/orders",headers=customer).status_code==403
    assert client.get("/admin/menu",headers=admin).status_code==200
    assert client.get("/driver/orders",headers=driver).status_code==200

def test_order_status_delivery_and_rating_journey():
    customer=login("customer@foodgo.app")
    admin=login("admin@foodgo.app")
    driver=login("driver@foodgo.app")
    item=client.get("/restaurants/1/menu").json()["categories"][0]["items"][0]
    client.post("/cart/items",headers=customer,json={"menuItemId":item["id"],"quantity":1})
    address=client.get("/addresses",headers=customer).json()["addresses"][0]
    order=client.post("/orders",headers=customer,json={"addressId":address["id"],"paymentMethod":"Simulated card"}).json()["order"]
    assert order["paymentStatus"]=="Paid"
    assert client.patch(f"/orders/{order['id']}/status",headers=admin,json={"status":"Preparing"}).status_code==200
    assert client.patch(f"/orders/{order['id']}/status",headers=admin,json={"status":"On the way"}).status_code==200
    delivered=client.post(f"/driver/orders/{order['id']}/delivered",headers=driver)
    assert delivered.status_code==200
    assert delivered.json()["order"]["status"]=="Delivered"
    rating=client.post("/ratings",headers=customer,json={"orderId":order["id"],"score":5,"comment":"Great"})
    assert rating.status_code==201
    assert client.post("/ratings",headers=customer,json={"orderId":order["id"],"score":4}).status_code==409

def test_registration_validation_and_duplicate_email():
    bad=client.post("/auth/register",json={"name":"A","email":"bad","password":"123"})
    assert bad.status_code==422
    duplicate=client.post("/auth/register",json={"name":"Test Customer","email":"customer@foodgo.app","password":"password123"})
    assert duplicate.status_code==409
