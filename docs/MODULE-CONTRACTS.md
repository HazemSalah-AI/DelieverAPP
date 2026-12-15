# FoodGo module ownership and contracts

Each feature boundary owns its Android screen/view-model actions, API routes and tables. Shared identity, restaurant and order IDs are the contracts between modules; monetary fields are integer minor units.

| Team module | Android entry points | Backend endpoints | Tables owned |
| --- | --- | --- | --- |
| Authentication & Addresses | Sign in/register, profile, saved-address forms | /auth/*, /users/me, /addresses | users, addresses |
| Restaurants & Menu | Restaurant search/filter and restaurant menu screens; Room fallback | /restaurants, /restaurants/{id}/menu | restaurants, menu_categories, menu_items |
| Cart & Checkout | Cart, quantity changes, promo and payment selection | /cart, /promo/validate, POST /orders | carts, cart_items, promo_codes |
| Orders & Tracking | Order history, item snapshot, status timeline, reorder | /orders, /orders/{id}, /orders/{id}/status, /driver/* | orders, order_items, order_status_logs |
| Restaurant Admin & Ratings, Testing & Documentation | Admin menu/order/statistics and driver actions; order-rating controls | /admin/*, /ratings | ratings; admin operations update menu and orders |

## Shared contracts

- Login and registration return a token and user. Subsequent protected calls use a bearer JWT. Registration can create customer accounts only; provision privileged accounts outside public registration.
- Restaurant/menu, cart and order identifiers are database IDs. A cart belongs to one restaurant; switching requires clearing it.
- POST /orders accepts addressId, paymentMethod, promoCode and idempotencyKey. It does not accept prices or totals.
- Order status values: Placed, Preparing, On the way, Delivered, Cancelled. Restaurant admins can transition placed/preparing orders; assigned drivers can mark an On the way order delivered.
- Room holds the restaurant/menu snapshot for browsing when the API is offline. Cart, payment and order writes require an API connection.

The full request/response surface is also published automatically by FastAPI at /docs.
