# FoodGo

FoodGo is a native Kotlin Android food ordering app backed by FastAPI and PostgreSQL. It uses Jetpack Compose/Material 3, MVVM, Retrofit/OkHttp, Coroutines/Flow, Room, Hilt and Navigation Compose. Prices are integer minor units (1 EGP = 100 units) and the backend recalculates cart, promo and checkout totals.

## Modules

| Module | Frontend | Backend/API | Database |
| --- | --- | --- | --- |
| Authentication & Addresses | Compose auth/profile/address flows | /auth/*, /users/me, /addresses | users, addresses |
| Restaurants & Menu | Compose browse, filter and menu | /restaurants, /restaurants/{id}/menu | restaurants, menu_categories, menu_items; Room cache |
| Cart & Checkout | Compose cart, promo and payment selection | /cart, /promo/validate, /orders | carts, cart_items, promo_codes |
| Orders & Tracking | Compose order history and status timeline | /orders, /orders/{id}, /orders/{id}/status, /driver/* | orders, order_items, order_status_logs |
| Admin, Ratings & Docs | Compose admin/driver views and rating controls | /admin/*, /ratings | ratings and shared order/menu data |

## Start API and PostgreSQL

Install Docker Desktop, then run from the project root:

    docker compose up --build

The API runs at http://localhost:8000 and interactive docs at http://localhost:8000/docs. The first run creates the schema and demo data. For deployment, set a long random JWT_SECRET, restrict CORS_ORIGINS, and use managed PostgreSQL credentials.

Demo accounts all use password FoodGo123!:

| Role | Email |
| --- | --- |
| Customer | customer@foodgo.app |
| Restaurant admin | admin@foodgo.app |
| Delivery driver | driver@foodgo.app |

## Android

Open the root folder in Android Studio (JDK 17 and Android SDK 35 required), sync Gradle, and run the app on an emulator. The base URL uses 10.0.2.2 for emulator access to the host API. For a physical device, replace API_BASE_URL in android/app/build.gradle.kts with the development machine's LAN address. Local demonstration uses cleartext HTTP; production requires HTTPS.

## API and data notes

- Authentication uses bearer JWTs and Argon2 password hashes; registration only creates customers. Admin and driver accounts are provisioned by an administrator.
- Money values are integer minor units (EGP × 100).
- Checkout requires an address owned by the customer and supports Cash on Delivery and simulated card payment.
- Order status progression is checked server-side. Restaurant admins update preparation status; assigned drivers complete delivery; customers can rate their delivered orders.
- PostgreSQL constraints, foreign keys, uniqueness rules and indexes are declared in backend/app/models.py.
- Logout removes the token from the Android client. The API uses stateless JWTs.

## Validate

    python -m pip install -r backend/requirements.txt
    python -m pytest backend/tests -q

Tests use an isolated SQLite database. Runtime and deployment use PostgreSQL through docker-compose.yml.
