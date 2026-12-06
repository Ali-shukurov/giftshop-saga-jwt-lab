# ANSWERS.md — Gift Card Shop: Saga and JWT

## Subtask 5.3 — Think about it

### 1. Why is the notification a step that can fail the saga here, but a retriable step in a laptop shop?

In this shop the **gift card code is the product**. The customer pays money and receives *only* a code
by e-mail. If the code cannot be delivered, the customer has paid and got nothing, and there is no
"later" in which we can ship something else. So a failed notification means the business goal of the
order was not reached, and the saga must be rolled back (refund the payment, cancel the order).
This step is the **pivot**: after it succeeds the order is really done; before it succeeds we may still compensate.

In a laptop shop the product is a physical item. After the payment succeeded the shop is committed to
deliver it. A failed "send confirmation e-mail" or a temporary problem with the courier does not make the
sale wrong: the e-mail or the shipment can be **retried** (minutes or days later) until it works, and the
customer still gets the laptop. The money was earned, so nobody needs to refund it. Such a step comes
*after* the pivot, is a retriable step, and is never compensated, only repeated.

### 2. Steps and compensations when payment-service is down

```
T1  order-service: save Order as PENDING                      -> OK  (local transaction, committed)
T2  order-service -> payment-service: POST /api/payments      -> FAILS (connection refused = ResourceAccessException)
    wait 1 second, retry the same charge (same order id)      -> FAILS again
T3  notification-service: send code                           -> NEVER STARTED

Compensations (reverse order, only for steps that were done):
C2  refund payment  -> best effort: POST /api/payments/by-order/{id}/refund.
                       It also fails because the service is down. We catch the error and only log it.
                       (nothing was charged, so there is nothing to lose; if the payment WAS created
                       before the crash, a reconciliation job must refund it later)
C1  order.cancel("Payment failed") -> Order = CANCELLED, failureReason = "Payment failed"
```

Result: the customer gets `CANCELLED` with a reason, no code is sent, no money is taken.

## Subtask 6.3 — Think about it

A timeout only tells us that **we did not receive the answer** — it does *not* tell us that the
payment-service did nothing. In the 777 AZN case the payment was already saved and charged; only
the response was too slow. Without the idempotency check of Subtask 1.3 (`findByOrderId`) the retry
would be treated as a brand-new request and a **second payment** would be created for the same order.
The customer would be charged twice. Because of the idempotency key (order id, with a unique
constraint on `order_id`) the second call simply returns the existing payment, so repeating the
request is safe. A retry is only safe when the operation is idempotent.

## Subtask 8.4 — Think about it

**Where and why the edited role is rejected.** A JWT has three parts: `header.payload.signature`.
The signature is an HMAC-SHA256 calculated from `header + "." + payload` with the secret key `JWT_SECRET`
that only the server knows. When Anna changes `ROLE_USER` to `ROLE_ADMIN` in the payload, the payload
bytes change, but she cannot compute a new valid signature because she does not know the secret.
The server rejects it in **`JwtAuthFilter`**, in the call `jwtService.parse(token)`
(`Jwts.parser().verifyWith(key)...parseSignedClaims(token)`): the server recalculates the HMAC from the
received header and payload, it does not match the signature in the token, and jjwt throws a
`SignatureException`. The filter catches it, does **not** put any authentication into the
`SecurityContext`, and the request ends with **401 Unauthorized** — the roles in the payload are never
read or trusted before the signature is verified. (If she kept the old valid token, the role would be
`ROLE_USER` and she would get 403 on `/api/admin/**`.)

**Why the phone number must not be in the payload.** The payload is only **Base64URL-encoded, not
encrypted**. Anyone who holds the token can read it (paste it into jwt.io): the browser, proxies, logs,
browser extensions, anyone who steals the token. The signature protects *integrity* (nobody can change
it), not *confidentiality*. A token is also sent with every request and often ends up in logs, and it
cannot be taken back before it expires, so personal or secret data (phone number, e-mail, password,
card data) must never be put into it. Keep only what is needed: `sub`, `roles`, `iss`, `iat`, `exp`, `jti`.

## Task 10 — Bonus: orchestration vs choreography

In the orchestrated version `PlaceOrderSaga` contains the whole flow in one method, so it is easy to
read, to debug and to see in the log in which order the steps and compensations happen. In the
choreographed version every listener knows only its own step and the events it reacts to
(`OrderCreated → PaymentCompleted/PaymentFailed → CodeSent/CodeFailed`), so the services are less
coupled and new steps can be added without changing a central class. The price is that the flow is
spread over many classes and is hard to follow, and a failure path such as "refund, then cancel" has
to be rebuilt from events, so orchestration is easier to control and choreography is more flexible.
