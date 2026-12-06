# Gift Card Shop — Saga + JWT (Spring Boot 3.3, Java 17)

Three services, each with its own port and its own H2 database:

| Service | Port | H2 console |
|---|---|---|
| order-service (orchestrator, JWT login) | 8081 | http://localhost:8081/h2-console  (`jdbc:h2:mem:orders`) |
| payment-service (idempotent charge/refund, validates JWT) | 8082 | http://localhost:8082/h2-console  (`jdbc:h2:mem:payments`) |
| notification-service (gift card code) | 8083 | http://localhost:8083/h2-console  (`jdbc:h2:mem:notifications`) |

## Run

```bash
# 1. one secret, shared by order-service and payment-service (NEVER commit it)
export JWT_SECRET=$(openssl rand -base64 32)

# 2. start each service in its own terminal (or in IntelliJ: add JWT_SECRET to the run configuration)
cd notification-service && mvn spring-boot:run
cd payment-service      && mvn spring-boot:run      # needs JWT_SECRET
cd order-service        && mvn spring-boot:run      # needs JWT_SECRET
```
Without `JWT_SECRET` order-service and payment-service refuse to start.

## Users (order-service)

| user | password | role |
|---|---|---|
| anna | anna123 | USER |
| bob | bob123 | USER |
| admin | admin123 | ADMIN |

## Quick test with curl

```bash
# login
TOKEN=$(curl -s -X POST localhost:8081/api/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"anna","password":"anna123"}' | sed 's/.*"accessToken":"\([^"]*\)".*/\1/')

# happy path -> COMPLETED
curl -s -X POST localhost:8081/api/orders -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"customerEmail":"anna@mail.az","amount":50}'

# payment failure -> CANCELLED (5000 > 1000)
curl -s -X POST localhost:8081/api/orders -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"customerEmail":"anna@mail.az","amount":5000}'

# notification failure -> payment REFUNDED + order CANCELLED
curl -s -X POST localhost:8081/api/orders -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"customerEmail":"bob@fail.test","amount":50}'

# slow payment (timeout + retry) -> COMPLETED with exactly one payment
curl -s -X POST localhost:8081/api/orders -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"customerEmail":"anna@mail.az","amount":777}'

# no token -> 401
curl -i localhost:8081/api/orders/1
# direct call to payment-service without token -> 401
curl -i -X POST localhost:8082/api/payments -H 'Content-Type: application/json' -d '{"orderId":99,"amount":10}'
# admin only (anna -> 403)
curl -i -H "Authorization: Bearer $TOKEN" localhost:8081/api/admin/orders
```

Direct payment / notification checks (Tasks 1, 2) — payment-service needs a token now, so use Anna's:
```bash
curl -i -X POST localhost:8082/api/payments -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' -d '{"orderId":1001,"amount":50}'
curl -i -X POST localhost:8083/api/notifications -H 'Content-Type: application/json' -d '{"orderId":1,"email":"anna@mail.az"}'
curl -i -X POST localhost:8083/api/notifications -H 'Content-Type: application/json' -d '{"orderId":2,"email":"bob@fail.test"}'
```

## Bonus (Task 10)
Run order-service with `--app.saga.mode=choreography` (or set `app.saga.mode=choreography`) to use the event-based version.

## Before you submit
- Take the screenshots of every "Check" and put them into `screenshots/`.
- Check `git grep JWT_SECRET` shows only `${JWT_SECRET}` placeholders, no real value.
