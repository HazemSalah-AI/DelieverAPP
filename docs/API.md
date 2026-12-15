# FoodGo REST API

Base URL: http://localhost:8000. Protected routes require Authorization: Bearer <token>. Monetary values are integer minor units (EGP × 100).

| Method and path | Access | Purpose |
| --- | --- | --- |
| POST /auth/register, POST /auth/login, POST /auth/logout | Public / signed-in | Register customer, obtain JWT, clear client session |
| GET/PATCH /users/me | Signed-in | View/update profile |
| GET/POST /addresses, PATCH/DELETE /addresses/{id} | Signed-in | Manage caller-owned addresses |
| GET /restaurants?q=&cuisine= | Public | Search restaurants and cuisine filters |
| GET /restaurants/{id}/menu | Public | Menu grouped by categories |
| GET /cart, POST /cart/items, PATCH /cart/items/{menuItemId}, DELETE /cart | Customer | View/modify single-restaurant cart; quantity zero removes |
| POST /promo/validate | Customer | Validate promo against server cart |
| POST /orders | Customer | Checkout with addressId, paymentMethod, promoCode, idempotencyKey |
| GET /orders, GET /orders/{id} | Customer / authorized role | Order history and scoped details |
| PATCH /orders/{id}/status | Restaurant admin | Transition own restaurant order |
| GET/POST /admin/menu, PATCH/DELETE /admin/menu/{id} | Restaurant admin | Manage own restaurant menu items |
| POST /admin/menu/categories, PATCH/DELETE /admin/menu/categories/{id} | Restaurant admin | Manage categories |
| GET /admin/orders, GET /admin/stats | Restaurant admin | Orders and sales statistics |
| GET /driver/orders, POST /driver/orders/{id}/delivered | Driver | Assigned orders and delivery completion |
| GET/POST /ratings | Public read / customer write | List ratings and rate own delivered order |

Valid statuses are Placed, Preparing, On the way, Delivered and Cancelled. Checkout recalculates prices, delivery fee, discounts and totals on the server. Order status transitions and role access are validated server-side.
