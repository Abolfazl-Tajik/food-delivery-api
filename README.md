# Food Delivery API

A local Java backend for a food ordering app. Buyers browse restaurants, order dishes and pay from a simulated wallet. Sellers manage menus, couriers handle deliveries, and admins review accounts.

**Java 21 · JDK HttpServer · Hibernate 6 · SQLite · Gson · JUnit 5**

## Follow one checkout

The [integration test](src/test/java/ApiTest.java) starts an HTTP server, registers a buyer and creates a test kitchen with two dishes. The buyer orders two portions of dish **#2** from restaurant **#1**.

```mermaid
sequenceDiagram
    actor B as Buyer
    participant A as Java API
    participant D as SQLite
    B->>A: POST /orders
    A->>D: Save 2 × 100 + 10 tax + 5 fee
    A-->>B: 215 due
    B->>A: POST /wallet/top-up
    A->>D: Credit 300
    B->>A: PUT /payment/online (wallet)
    A->>D: Debit 215 and record payment
    A-->>B: 200 OK
    B->>A: Repeat payment
    A-->>B: 409 Conflict
```

The test reads the final balance directly from SQLite. It must equal **85**, with exactly two transactions. The checkout uses simulated funds. No bank or payment gateway is connected.

## Run locally

Install **JDK 21 or 23** and **Maven 3.8+**. Check the Java version Maven uses with `mvn -v`. The first build downloads dependencies.

```sh
git clone https://github.com/Abolfazl-Tajik/food-delivery-api.git
cd food-delivery-api
mvn test
mvn compile exec:java
```

Open [the health endpoint](http://127.0.0.1:8080/health) and look for `{"status":"ok"}`. Stop the server with Ctrl+C. The first run creates an empty `data.db` in the working directory. Test fixtures use a separate in-memory database, so the demo restaurant only exists during tests.

### Try a buyer account

In a second terminal, use Bash or Git Bash. Choose an unused test phone number if you have run this example before.

```bash
api=http://127.0.0.1:8080
curl -H 'Content-Type: application/json' "$api/auth/register" \
  -d '{"full_name":"Demo Buyer","phone":"09000000000","password":"demo-local","role":"buyer","address":"Tehran"}'
```

Copy the returned token into the variable below. Keep the JSON header on authenticated GET requests too.

```bash
token='PASTE_TOKEN_HERE'
curl -H "Authorization: Bearer $token" -H 'Content-Type: application/json' "$api/auth/profile"
```

## API guide

| Area | Example requests | Source |
|---|---|---|
| Accounts | `POST /auth/login` · `GET /auth/profile` · `POST /auth/logout` | [UserHandler](src/main/java/HTTPhandler/UserHandler.java) |
| Discovery | `POST /vendors` · `GET /favorites` | [BuyerHandler](src/main/java/HTTPhandler/BuyerHandler.java) |
| Purchases | `POST /orders` · `GET /orders/history` · `GET /orders/{id}` | [BuyerHandler](src/main/java/HTTPhandler/BuyerHandler.java) |
| Wallet | `POST /wallet/top-up` · `PUT /payment/online` · `GET /transactions` | [OrderHandler](src/main/java/HTTPhandler/OrderHandler.java) |
| Restaurant catalog | Menu and item routes under `/restaurants/{id}` | [RestaurantDispatcher](src/main/java/HTTPhandler/RestaurantDispatcher.java) |
| Operations | `GET /admin/users` · `PATCH /admin/users/{id}/status` | [AdminHandler](src/main/java/HTTPhandler/AdminHandler.java) |

[Main.java](src/main/java/Main.java) registers route prefixes. Handlers parse JSON into [request objects](src/main/java/dto), use Hibernate sessions to read and update [entities](src/main/java/entity), and return [response objects](src/main/java/response).

## Local configuration

- **PORT** defaults to 8080. The server binds to 127.0.0.1.
- **ADMIN_PHONE** and **ADMIN_PASSWORD** optionally create the first admin on startup. Set both in your environment before starting the server. Remove them after setup. Public registration cannot create admins. Sellers and couriers need approval before login.
- Passwords are hashed with bcrypt. Use a fresh database and fictional data. Older plaintext databases are unsupported. Each restart generates a new JWT signing key, so sign in again.
- **FOOD_DB** overrides the default SQLite JDBC URL. Tests use `jdbc:sqlite::memory:`.

## Test coverage

`mvn test` exercises HTTP requests on a temporary port, including duplicate registration, invalid login, missing credentials, order lookup, wallet checkout, duplicate payment and token revocation. Seller, admin and courier workflows do not yet have end-to-end coverage. This is a local university project.

## Authors

Built together by [Abolfazl Tajik](https://github.com/Abolfazl-Tajik) and [Mohammad Hadi Abkar](https://github.com/MHadiab) for an Advanced Programming course at Amirkabir University of Technology.

Abolfazl contributed to menu and item handling, buyer workflows and admin endpoints. This portfolio edition starts from a clean source snapshot to exclude development databases, credentials and IDE files.
