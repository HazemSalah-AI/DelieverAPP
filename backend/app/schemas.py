from pydantic import BaseModel, Field, field_validator
import re
class Register(BaseModel):
    name: str = Field(min_length=2,max_length=80); email: str = Field(min_length=5,max_length=254); password: str = Field(min_length=8,max_length=128); phone: str = Field(default="",max_length=30)
    @field_validator("email")
    @classmethod
    def email_format(cls, value):
        if not re.fullmatch(r"[^\s@]+@[^\s@]+\.[^\s@]+", value.strip()): raise ValueError("Enter a valid email address.")
        return value
class Login(BaseModel):
    email: str; password: str
class ProfilePatch(BaseModel):
    name: str | None = Field(default=None,min_length=2,max_length=80); phone: str | None = Field(default=None,max_length=30)
class AddressIn(BaseModel):
    label: str = Field(min_length=1,max_length=120); street: str = Field(min_length=1,max_length=240); city: str = Field(min_length=1,max_length=120); notes: str = Field(default="",max_length=240); isDefault: bool = False
class CartAdd(BaseModel):
    menuItemId: int = Field(gt=0); quantity: int = Field(default=1,ge=1,le=50)
class Quantity(BaseModel):
    quantity: int = Field(ge=0,le=50)
class PromoIn(BaseModel):
    code: str = Field(min_length=1,max_length=40)
class Checkout(BaseModel):
    addressId: int = Field(gt=0); paymentMethod: str; promoCode: str | None = None; idempotencyKey: str | None = Field(default=None,max_length=100)
class StatusIn(BaseModel):
    status: str; note: str = Field(default="",max_length=300)
class CategoryIn(BaseModel):
    name: str = Field(min_length=2,max_length=60); sortOrder: int = 0
class MenuIn(BaseModel):
    name: str = Field(min_length=2,max_length=100); description: str = Field(default="",max_length=500); image: str = Field(default="",max_length=2000)
    price: int = Field(ge=0); categoryId: int = Field(gt=0); available: bool = True
class RatingIn(BaseModel):
    orderId: int = Field(gt=0); score: int = Field(ge=1,le=5); comment: str = Field(default="",max_length=500)
