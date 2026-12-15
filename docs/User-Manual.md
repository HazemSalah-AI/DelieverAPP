# FoodGo demonstration manual

## Start the application

1. Start PostgreSQL and the API with Docker Compose from the repository root.
2. Start the Android app in Android Studio using an emulator, or configure API_BASE_URL for a physical device.
3. Sign in using one of the demo accounts in README.md, or register a customer account.

## Customer

1. Search or filter the restaurant list by cuisine.
2. Open a restaurant, browse its menu, and tap the plus button to add items.
3. Open Cart, change quantities, optionally apply WELCOME10 or FREEDELIVERY, then save/select a delivery address.
4. Choose Cash on Delivery or Simulated card and place the order. The API creates the confirmation and clears the cart.
5. Open Orders to see the status history. Once delivered, use the star controls to submit a restaurant rating.

## Restaurant administrator

Sign in as admin@foodgo.app. The Orders tab lists incoming orders. Accept moves a placed order to Preparing; Ready for pickup moves it to On the way. Menu categories and item management are available through the API at /docs.

## Delivery driver

Sign in as driver@foodgo.app. Assigned active orders appear in Orders. Mark delivered becomes available for an order in the On the way state.

## API documentation

Visit /docs on the API host to inspect request schemas, role-protected routes, and responses. Monetary amounts in raw API responses are integer minor units; the Android app formats them as EGP.
