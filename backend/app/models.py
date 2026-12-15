from datetime import datetime
from sqlalchemy import Boolean, CheckConstraint, DateTime, ForeignKey, Index, Integer, String, Text, UniqueConstraint, func
from sqlalchemy.orm import Mapped, mapped_column
from .database import Base

class User(Base):
    __tablename__ = "users"
    id: Mapped[int] = mapped_column(primary_key=True); name: Mapped[str] = mapped_column(String(80)); email: Mapped[str] = mapped_column(String(254), unique=True, index=True)
    password_hash: Mapped[str] = mapped_column(String(255)); phone: Mapped[str] = mapped_column(String(30), default=""); role: Mapped[str] = mapped_column(String(24), default="customer", index=True)
    restaurant_id: Mapped[int | None] = mapped_column(ForeignKey("restaurants.id"), nullable=True); created_at: Mapped[datetime] = mapped_column(DateTime, server_default=func.now())
    __table_args__ = (CheckConstraint("role in ('customer','restaurant_admin','driver')"),)
class Address(Base):
    __tablename__ = "addresses"
    id: Mapped[int] = mapped_column(primary_key=True); user_id: Mapped[int] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), index=True)
    label: Mapped[str] = mapped_column(String(120)); street: Mapped[str] = mapped_column(String(240)); city: Mapped[str] = mapped_column(String(120))
    notes: Mapped[str] = mapped_column(String(240), default=""); is_default: Mapped[bool] = mapped_column(Boolean, default=False)
class Restaurant(Base):
    __tablename__ = "restaurants"
    id: Mapped[int] = mapped_column(primary_key=True); name: Mapped[str] = mapped_column(String(120)); cuisine: Mapped[str] = mapped_column(String(80), index=True)
    description: Mapped[str] = mapped_column(Text, default=""); image: Mapped[str] = mapped_column(Text, default=""); rating: Mapped[float] = mapped_column(default=0)
    delivery_minutes: Mapped[int] = mapped_column(default=30); delivery_fee: Mapped[int] = mapped_column(Integer, default=2500); is_open: Mapped[bool] = mapped_column(Boolean, default=True)
class MenuCategory(Base):
    __tablename__ = "menu_categories"
    id: Mapped[int] = mapped_column(primary_key=True); restaurant_id: Mapped[int] = mapped_column(ForeignKey("restaurants.id", ondelete="CASCADE"), index=True)
    name: Mapped[str] = mapped_column(String(60)); sort_order: Mapped[int] = mapped_column(default=0)
    __table_args__ = (UniqueConstraint("restaurant_id", "name"),)
class MenuItem(Base):
    __tablename__ = "menu_items"
    id: Mapped[int] = mapped_column(primary_key=True); restaurant_id: Mapped[int] = mapped_column(ForeignKey("restaurants.id", ondelete="CASCADE"), index=True)
    category_id: Mapped[int] = mapped_column(ForeignKey("menu_categories.id")); name: Mapped[str] = mapped_column(String(100)); description: Mapped[str] = mapped_column(String(500), default="")
    image: Mapped[str] = mapped_column(Text, default=""); price: Mapped[int] = mapped_column(Integer); available: Mapped[bool] = mapped_column(Boolean, default=True)
    __table_args__ = (CheckConstraint("price >= 0"),)
class Cart(Base):
    __tablename__ = "carts"
    id: Mapped[int] = mapped_column(primary_key=True); user_id: Mapped[int] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), unique=True)
    restaurant_id: Mapped[int | None] = mapped_column(ForeignKey("restaurants.id"), nullable=True)
class CartItem(Base):
    __tablename__ = "cart_items"
    id: Mapped[int] = mapped_column(primary_key=True); cart_id: Mapped[int] = mapped_column(ForeignKey("carts.id", ondelete="CASCADE"), index=True)
    menu_item_id: Mapped[int] = mapped_column(ForeignKey("menu_items.id")); quantity: Mapped[int] = mapped_column(Integer)
    __table_args__ = (UniqueConstraint("cart_id", "menu_item_id"), CheckConstraint("quantity between 1 and 50"))
class PromoCode(Base):
    __tablename__ = "promo_codes"
    id: Mapped[int] = mapped_column(primary_key=True); code: Mapped[str] = mapped_column(String(40), unique=True, index=True)
    discount_type: Mapped[str] = mapped_column(String(12)); discount_value: Mapped[int] = mapped_column(Integer); min_subtotal: Mapped[int] = mapped_column(Integer, default=0)
    max_discount: Mapped[int | None] = mapped_column(Integer, nullable=True); active: Mapped[bool] = mapped_column(Boolean, default=True); expires_at: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)
    __table_args__ = (CheckConstraint("discount_type in ('percent','fixed')"), CheckConstraint("discount_value > 0"))
class Order(Base):
    __tablename__ = "orders"
    id: Mapped[int] = mapped_column(primary_key=True); user_id: Mapped[int] = mapped_column(ForeignKey("users.id"), index=True); restaurant_id: Mapped[int] = mapped_column(ForeignKey("restaurants.id"), index=True)
    address_id: Mapped[int | None] = mapped_column(ForeignKey("addresses.id", ondelete="SET NULL"), nullable=True); driver_id: Mapped[int | None] = mapped_column(ForeignKey("users.id"), nullable=True, index=True)
    status: Mapped[str] = mapped_column(String(20), default="Placed", index=True); payment_method: Mapped[str] = mapped_column(String(30)); payment_status: Mapped[str] = mapped_column(String(20), default="Pending")
    promo_code: Mapped[str | None] = mapped_column(String(40), nullable=True); subtotal: Mapped[int] = mapped_column(Integer); delivery_fee: Mapped[int] = mapped_column(Integer); discount: Mapped[int] = mapped_column(Integer, default=0); total: Mapped[int] = mapped_column(Integer)
    customer_name: Mapped[str] = mapped_column(String(80)); delivery_address: Mapped[str] = mapped_column(String(500)); idempotency_key: Mapped[str | None] = mapped_column(String(100), unique=True, nullable=True)
    created_at: Mapped[datetime] = mapped_column(DateTime, server_default=func.now())
    __table_args__ = (CheckConstraint("status in ('Placed','Preparing','On the way','Delivered','Cancelled')"), CheckConstraint("payment_method in ('Cash on Delivery','Simulated card')"), CheckConstraint("subtotal >= 0 and delivery_fee >= 0 and discount >= 0 and total >= 0"), Index("ix_orders_rest_status_created", "restaurant_id", "status", "created_at"))
class OrderItem(Base):
    __tablename__ = "order_items"
    id: Mapped[int] = mapped_column(primary_key=True); order_id: Mapped[int] = mapped_column(ForeignKey("orders.id", ondelete="CASCADE"), index=True)
    menu_item_id: Mapped[int | None] = mapped_column(ForeignKey("menu_items.id", ondelete="SET NULL"), nullable=True); item_name: Mapped[str] = mapped_column(String(100)); unit_price: Mapped[int] = mapped_column(Integer); quantity: Mapped[int] = mapped_column(Integer)
    __table_args__ = (CheckConstraint("unit_price >= 0 and quantity > 0"),)
class OrderStatusLog(Base):
    __tablename__ = "order_status_logs"
    id: Mapped[int] = mapped_column(primary_key=True); order_id: Mapped[int] = mapped_column(ForeignKey("orders.id", ondelete="CASCADE"), index=True); status: Mapped[str] = mapped_column(String(20)); note: Mapped[str] = mapped_column(String(300), default="")
    changed_by: Mapped[int | None] = mapped_column(ForeignKey("users.id"), nullable=True); created_at: Mapped[datetime] = mapped_column(DateTime, server_default=func.now())
class Rating(Base):
    __tablename__ = "ratings"
    id: Mapped[int] = mapped_column(primary_key=True); user_id: Mapped[int] = mapped_column(ForeignKey("users.id"), index=True); order_id: Mapped[int] = mapped_column(ForeignKey("orders.id", ondelete="CASCADE"), unique=True)
    restaurant_id: Mapped[int] = mapped_column(ForeignKey("restaurants.id"), index=True); score: Mapped[int] = mapped_column(Integer); comment: Mapped[str] = mapped_column(String(500), default=""); created_at: Mapped[datetime] = mapped_column(DateTime, server_default=func.now())
    __table_args__ = (CheckConstraint("score between 1 and 5"),)
