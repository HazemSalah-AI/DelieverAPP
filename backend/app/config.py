from pydantic_settings import BaseSettings, SettingsConfigDict
class Settings(BaseSettings):
    database_url: str = "postgresql+psycopg://foodgo:foodgo@localhost:5432/foodgo"
    jwt_secret: str = "development-only-change-me"
    access_token_minutes: int = 10080
    cors_origins: str = "*"
    model_config = SettingsConfigDict(env_file=".env", extra="ignore")
settings = Settings()
