from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from .api import router
from .config import settings
from .seed import seed

seed()
app=FastAPI(title="FoodGo API",version="1.0.0",description="REST API for the FoodGo ordering and delivery application")
origins=[o.strip() for o in settings.cors_origins.split(",") if o.strip()]
app.add_middleware(CORSMiddleware,allow_origins=origins if origins!=["*"] else ["*"],allow_credentials=origins!=["*"],allow_methods=["*"],allow_headers=["*"])
app.include_router(router)
