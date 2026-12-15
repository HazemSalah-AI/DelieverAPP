from datetime import datetime, timedelta, timezone
import jwt
from fastapi import Depends, HTTPException
from fastapi.security import OAuth2PasswordBearer
from pwdlib import PasswordHash
from sqlalchemy.orm import Session
from .config import settings
from .database import get_db
from .models import User

passwords = PasswordHash.recommended()
bearer = OAuth2PasswordBearer(tokenUrl="/auth/login")
def token_for(user: User):
    now = datetime.now(timezone.utc)
    return jwt.encode({"sub": str(user.id), "role": user.role, "iat": now, "exp": now + timedelta(minutes=settings.access_token_minutes)}, settings.jwt_secret, algorithm="HS256")
def current_user(token: str = Depends(bearer), db: Session = Depends(get_db)):
    try:
        claims = jwt.decode(token, settings.jwt_secret, algorithms=["HS256"])
        user = db.get(User, int(claims["sub"]))
        if user is None: raise ValueError()
        return user
    except Exception:
        raise HTTPException(401, "Your session expired. Please sign in again.", headers={"WWW-Authenticate":"Bearer"})
def roles(*allowed):
    def dependency(user: User = Depends(current_user)):
        if user.role not in allowed: raise HTTPException(403, "You do not have permission to do that.")
        return user
    return dependency
