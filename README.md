<p align="center"><a href="https://lunixi.com"><img src="https://raw.githubusercontent.com/Lunixi-Payment/lunixi-java/main/.github/assets/lunixi-logo.svg" alt="Lunixi" height="64"></a></p>

# Lunixi Java SDK

**Version 1.0.1 uses canonical minor-unit strings for money.** This is a breaking change from 0.x; update request and response handling together. See [migration](MIGRATION-1.0.md).

[![CI](https://github.com/Lunixi-Payment/lunixi-java/actions/workflows/ci.yml/badge.svg)](https://github.com/Lunixi-Payment/lunixi-java/actions/workflows/ci.yml) · [Türkçe](README.tr.md) · [Documentation](https://docs.lunixi.com/sdks/java) · [Changelog](CHANGELOG.md) · [Security](SECURITY.md)

**1.0.1** adds payment intents, capture/refund/void, split payment reads/refunds and durable checkout reconciliation to the existing fraud SDK. Requires **JDK 17+**; **zero external runtime dependencies**. MIT license.

| Surface | Included |
|---|---|
| Authentication/transport | Ed25519 PKCS#8/seed keys, canonical JSON signing, cached bearer tokens, bounded HTTPS transport, no redirects, typed errors |
| Payments | `client.payments().createIntent/get/list/capture/refund/refundToWallet/refundToWalletEligibility/voidPayment/getSplit/refundSplit`; payment methods (`listPaymentMethods`, `directMethodPayment`, `confirmPaymentAction`/`resendPaymentAction`), promissory notes, Para Transferi exceptions, `createSplitPayment`/`listSplitPayments`; `binInfo`, `installmentOptions`, `cardTaxonomy`, stored cards, `createMarketplaceIntent`, analytics; `client.reference()` address dictionary |
| Payment links | `client.paymentLinks()`: create, list, read, update, pause/resume/deactivate, send, QR code, attempts, payments, three-step image upload |
| Wallet | `client.wallet()`: programs, end users, wallets, deposits, corporate accounts, fees, transfers, withdrawals, operations, top-ups, payments, QR codes, bulk payouts |
| Bank accounts | `client.bankConnect()`: banks, connections, accounts, balances, transactions, sync; `transfers()`, `transferRecipients()`, `fx()` and `posAccounts()` |
| Sanctions | `client.sanction()`: name, wallet, account, transaction, procurement-ban and adverse-media screening, monitoring, entity intelligence, deny list |
| Insurance | `client.insurance()`: products, reference codes, quotes, orders, premium collection and refunds, policy files, reconciliation, leads |
| Subscriptions | `client.subscriptions()`: subscriptions, `plans()`, `customers()`, `cards()`, `invoices()`, `portal()`, `products()`, `features()`, `addons()`, `usage()` |
| KYC | `client.kyc()`: KYC / KYB / evidence sessions, document upload, manual review, merchant policy, KYC webhook outbox, erasure requests |
| Identity | `client.identity()`: live-session analysis, linked accounts on a device, sessions, timelines, risky sources |
| Marketplace | `client.marketplace()`: split checkout and card charges across sub-dealers, dealer lifecycle, commissions, payouts, audit log |
| Durable checkout | `CommerceService`, native `LedgerStore` SPI, exact `Money`, immutable `OrderSnapshot`, authenticated `PaymentEvidence`, AES-GCM `SecretBox` |
| Fraud | Typed evaluation, decision records/cursor paging, event recording/batches |
| Webhooks | v2 HMAC, freshness, signed envelope binding; `verifyMerchant` for payment reconciliation |

This SDK is a server package; it does not collect PAN/CVV or implement a storefront/admin application.



Historical release record: **Java SDK 0.2.1 is published on [Maven Central](https://repo.maven.apache.org/maven2/com/lunixi/lunixi-java-sdk/0.2.1/lunixi-java-sdk-0.2.1.pom).** Its release files were verified byte-for-byte against the signed bundle on 2026-10-31.

## Installation

Use JDK 17+ and install [version 1.0.1 from Maven Central](https://central.sonatype.com/artifact/com.lunixi/lunixi-java-sdk/1.0.1):

```groovy
// build.gradle
repositories { mavenCentral() }
dependencies { implementation 'com.lunixi:lunixi-java-sdk:1.0.1' }
```

For Maven, use `<groupId>com.lunixi</groupId>`, `<artifactId>lunixi-java-sdk</artifactId>` and `<version>1.0.1</version>`. Source development can use the matching `v1.0.1` Git tag; normal application installation needs no local composite build.

## Configure the server

```java
import com.lunixi.sdk.LunixiClient;
import com.lunixi.sdk.LunixiConfig;

LunixiClient client = LunixiClient.create(LunixiConfig.builder()
        .baseUrl("https://api-gateway.lunixi.com")
        .keyId(System.getenv("LUNIXI_KEY_ID"))
        .privateKey(System.getenv("LUNIXI_PRIVATE_KEY"))
        .environment(LunixiConfig.Environment.TEST)
        .maxRetries(0)
        .build());
```

Keep the private key, webhook secret and separate 32-byte storage key in protected server configuration. Register only the public Ed25519 key in Lunixi. Use one reusable client per merchant/environment; retain its token cache. Changing the gateway origin or environment cannot reuse an existing commerce attempt.

## Payments and native framework integration

Read the [English payment/commerce guide](docs/commerce.en.md) for exact money, stable operation keys, strict webhook verification, persistent inbox/atomic native writes, lost-response recovery and financial holds. [Türkçe rehber](docs/commerce.tr.md).

For a native JDBC ledger, auto-configuration and a runnable MVC application use [Lunixi Spring Boot Starter](https://github.com/Lunixi-Payment/lunixi-spring-boot-starter) and its [checkout sample](https://github.com/Lunixi-Payment/lunixi-spring-boot-starter/tree/main/samples/spring-boot). [Spring guide](https://docs.lunixi.com/sdks/spring-boot). Do not use the SDK's test file ledger as production storage.

Merchant-site embedding is the default and uses the original `checkout.token()` with the official browser bundle. Optional `checkout.hostedUrl()` returns the exact validated backend `paymentPageUrl`, never a URL rebuilt from the embedded token. Enabled methods, meal cards, shopping credit, installments, insurance and multi-card options remain configured in the Lunixi merchant panel/form. Browser tokens are disclosed only after native session/customer/order ownership and CSRF checks. Provider browser POST returns are informational 303 hops into an owned GET; browser fields never mark paid.

`createIntent` takes the gateway body as a map. The optional `enabledInstallments` list narrows the installment counts the form offers for one payment; the form shows only the counts your panel settings, the card and the platform maximum also allow. Leave it out for no restriction; `List.of(1)` allows a single payment only. Send distinct integers 1–36 that include 1, in ascending order; the gateway rejects any other list (an empty list included) with 400. Each `basketItems` entry may carry the optional `productCategory`: the Lunixi product category code (for example `"MOBILE_PHONE"`), used by payment methods with legal installment limits (e.g. shopping loan) and other platform features. Leaving it out keeps today's behaviour; the gateway rejects an unknown code with 400. The codes are available as `ProductCategory` constants (`com.lunixi.sdk.payment.ProductCategory.MOBILE_PHONE`, all 40 in `ProductCategory.ALL`); the list only grows by appending, so the value stays a plain string and the SDK does not check it before sending.

```java
Map<String, Object> request = new LinkedHashMap<>();
request.put("amount", "10050");
request.put("currency", "TRY");
request.put("orderId", order.number());
request.put("callbackUrl", "https://merchant.example/payments/return");
request.put("enabledInstallments", List.of(1, 2, 3)); // optional: at most 3 installments
// Order details every payment requires (take them from your checkout, never a placeholder).
request.put("buyer", Map.of("name", "Ada", "surname", "Yilmaz", "identityNumber", "11111111111",
        "email", "ada@example.com", "gsmNumber", "+905350000000",
        "city", "Istanbul", "country", "Turkey", "zipCode", "34000"));
request.put("billingAddress", Map.of("contactName", "Ada Yilmaz", "address", "Example Street 1",
        "city", "Istanbul", "country", "Turkey", "zipCode", "34000"));
request.put("basketItems", List.of(Map.of("id", "SKU-1", "name", "Gift card", "category1", "Digital",
        "itemType", "VIRTUAL", "price", "10050")));
CheckoutSession checkout = client.payments().createIntent(request, persistedAttemptKey);
```

Every payment body carries the order details (`com.lunixi.sdk.payment.OrderDetails`): `buyer` (`name`, `surname`, `identityNumber` — Turkish ID or passport number, `email` — ASCII, `gsmNumber`, `city`, `country`, `zipCode`, `ip` — the buyer's browser IP), `billingAddress` (`contactName`, `address`, `city`, `country`, `zipCode`) and at least one `basketItems` entry (`id`, `name`, `category1`, `itemType`, `price`; the prices add up to the amount); a `PHYSICAL` item also needs `shippingAddress`. On `createIntent` and the marketplace intents (`createMarketplaceIntent`, `marketplace().createCheckoutIntent`) `ip` may be left out: the Lunixi form takes it from the buyer's browser. `createIntent`, `createMarketplaceIntent`, `directMethodPayment`, `createSplitPayment`, the marketplace card charges and `storeCard` (buyer and billing address only, `StoreCardRequest.withBuyer` / `withBillingAddress`) throw `ConfigurationException` naming the missing paths before sending (`OrderDetails.missing(body, withBasket, checkoutIntent)` returns the same list). The gateway answers a missing field with 400 `payment.order.field_required` and an invalid one with `payment.order.field_invalid` (`OrderDetails.FIELD_REQUIRED`, `FIELD_INVALID`).

## Payment methods

`client.payments().listPaymentMethods()` lists the methods open for your account (signed): per method its `blockName`, `providerSelection` (`ProviderSelection`), `providerSelectionMode` (`ProviderSelectionMode`), `preauth` support, limits and providers with the `inputFields` to send. `listPaymentMethods(PaymentMethod.MOBILE_BILLING)` returns one method (`QR` is sent as `QR_CODE`). Always read `providerCode` from this list; never fix it in code.

`directMethodPayment(request, idempotencyKey)` starts a payment with any method from your server (`POST /api/v1/payments/direct/payment`, signed, persisted 16–128 ASCII-character key required). Build the body with `DirectMethodPaymentRequest`; a raw body map is checked with the same rules. The answer is the gateway envelope: `data.status`, and `data.action` when the buyer must act (`PaymentActionType`: `OTP`, `REDIRECT`, `DISPLAY`, `APP_APPROVAL`, `INPUT`). Complete an `OTP` or `INPUT` action with `confirmPaymentAction(paymentId, actionId, Map.of("otp", "123456"))` (only `otp`, `consentAccepted`, `fields`); `resendPaymentAction(paymentId, actionId)` sends a new code. Decide on the order from the webhook.

```java
Map<String, Object> methods = client.payments().listPaymentMethods(PaymentMethod.MOBILE_BILLING);
String providerCode = chooseProvider(methods); // from data.methods[].providers[].providerCode
Map<String, Object> response = client.payments().directMethodPayment(
        DirectMethodPaymentRequest.create("10000", "TRY", order.number())
                .withMethodFields(PaymentMethod.MOBILE_BILLING, providerCode, Map.of("gsmNumber", "+905321234567"))
                .withBuyer(buyer).withBillingAddress(billingAddress).withBasketItems(basketItems), // order details
        persistedAttemptKey);
```

The builder and the raw check refuse, before sending: `price` / `paidPrice`, unknown fields, a block of another method, card fields (`card`, `installment`, `installmentQuoteToken`, `force3D`) without `CARD`, a missing block, a malformed block (at most 32 fields; string values up to 1024 characters; `ADDRESS` objects of up to 16 fields; `GROUP` lists of up to 10 objects), an invalid `providerCode`, and a shopping-loan payment without 1 to 100 basket items. Rule violations throw `ConfigurationException`.

### Para Transferi (bank transfer)

The buyer sends the money from their own bank to your bank account; Lunixi does not hold it. Send the buyer's bank from the method row's `bankCode` options (`PaymentMethod.BANK_TRANSFER_OTHER_BANKS_CODE`, `"9999"`, is "Other banks"); the block takes no `providerCode`. The answer is HTTP 202 with a `DISPLAY` action holding the transfer instruction:

```java
Map<String, Object> response = client.payments().directMethodPayment(
        DirectMethodPaymentRequest.create("10000", "TRY", order.number())
                .withMethodFields(PaymentMethod.BANK_TRANSFER, null, Map.of("bankCode", selectedBankCode)),
        persistedAttemptKey);
PaymentBankTransferInstruction.fromResponse(response).ifPresent(instruction -> show(
        instruction.bankName(), instruction.holderName(), instruction.iban(), instruction.amountMinor(),
        instruction.paymentCode(), instruction.expiresAt()));
```

The buyer writes `paymentCode` in the transfer description. Late, short and excess transfers are listed with `listBankTransferExceptions(environment, status, limit)` (`TEST` / `LIVE`, `PaymentBankTransferExceptionStatus`, 1–200) and decided with `acceptBankTransferException(id)` or `markBankTransferExceptionRefunded(id)` after you refunded from your own bank. Webhooks: `PaymentBankTransferEvents` (`payment.bank_transfer.*`); the outcome is still `payment.captured` / `payment.failed`.

### Senetle Ödeme (promissory notes)

Give the plan as a schedule or a note count, never both:

```java
DirectMethodPaymentRequest.create("10000", "TRY", order.number())
        .withMethodFields(PaymentMethod.PROMISSORY_NOTE, providerCode, debtorFields)
        .withPromissoryNoteSchedule(List.of(
                Map.of("amount", "5000", "dueDate", "2027-01-15"),
                Map.of("amount", "5000", "dueDate", "2027-02-15")));
```

A schedule has 1–24 rows of positive minor-unit strings adding up to `amount`, with `YYYY-MM-DD` calendar days in order; `withPromissoryNoteCount(3)` lets your connection settings split the amount. `getPromissoryNotes(paymentId)` returns the notes (`PromissoryNoteValues.Status`), `cancelPromissoryNotes(paymentId, serialNumbers)` cancels them (`null` = every open note; `PromissoryNoteValues.CancelResult` / `CancelErrorCode` per note) and `downloadPromissoryNoteDocument(paymentId, PromissoryNoteValues.DocumentLocale.TR)` returns the printable PDF as `PromissoryNoteDocument.bytes()`. Webhooks: `PromissoryNoteEvents`. Address fields (`ADDRESS`) take codes from `client.reference().listProvinces()`, `listDistricts(provinceCode)` and `listNeighborhoods(districtCode)`; an empty list means the level is not published yet.

A custom `HttpTransport` downloads documents only when it implements `sendBinary(...)`; `JdkHttpTransport` does (up to 16 MiB).

### Split payments

`refundToWallet(id, Map.of("amount", "1500", "customerId", "cust_10241"), key)` refunds a captured LIVE payment to the buyer's wallet in your wallet program instead of the card (`POST /api/v1/payments/{id}/refund-to-wallet`, permission `payment:refund-to-wallet`, signed, persisted key as `refund`). Leave `amount` out to refund the remaining amount; `customerId` (your own id of the buyer) is a STRONG match, without it only the order's phone is tried (WEAK); `programId` when you run several programs. No wallet user found → the refund goes to the card; marketplace / split payments are refused. `refundToWalletEligibility(id, Map.of("customerId", …))` (`…/eligibility`, read-only, no key) answers `eligible`, `matchedBy`, `matchStrength`, `maskedTarget`, `defaultDestination` (`CARD`) and `reason` so you can offer the option. Other fields are refused before sending (`RefundToWallet.FIELDS`, `ELIGIBILITY_FIELDS`). A payment paid with the wallet is refunded with `refund` and only in full (`RefundToWallet.WALLET_PARTIAL_REFUND_UNSUPPORTED`).

`createSplitPayment(body, idempotencyKey)` starts a split payment and continues it after a step: send the same body with the same key. The body carries the order details (`buyer`, `billingAddress`, `basketItems`; `shippingAddress` for a `PHYSICAL` item; `SplitPaymentValues.SPLIT_PAYMENT_FIELDS`). While it is running the answer (HTTP 400 with the status as `code` and `data.splitPaymentId`) is returned, not thrown. A non-card leg carries exactly one of `mobileBilling`, `wallet` or `promissoryNote` with its `providerCode`; meal card, open banking, shopping loan and bank transfer cannot be legs. `listSplitPayments(filters)` lists them (`status`, `currency`, `createdFrom`, `createdTo`, `orderId`, `ownerRef`, `limit`, `after`); `getSplit` / `refundSplit` read and refund one. Webhooks: `SplitPaymentEvents`; add `SplitPaymentEvents.LEG_EVENTS_SUBSCRIPTION` to an endpoint to also receive leg events.

### Cards, installments and marketplace intents

`binInfo(binOrPan)` returns the card, bank and installment eligibility of a 6- or 8-digit BIN (`POST /api/v1/bin/info`), `cardTaxonomy()` the brand, family and bank lists. `installmentOptions(InstallmentOptionsRequest.create(amount, currency))` returns the installment table; with `withBinOrPan(...)` and `withInstallment(n)` (n > 1) the answer carries the `quoteToken` for `DirectMethodPaymentRequest.withInstallment(n, quoteToken)`. `withEnabledInstallments(List.of(1, 2, 3))` follows the `enabledInstallments` rule of `createIntent` (distinct integers 1–36 that include 1); the list is checked before sending and sent in ascending order (`EnabledInstallments.require`).

Stored cards: `storeCard(StoreCardRequest.create(card, cardUserKey, callbackUrl).withBuyer(buyer).withBillingAddress(billingAddress), idempotencyKey)` (the buyer and billing address are required, no basket) and `deactivateStoredCard(storedCardToken, idempotencyKey)` are signed and need a persisted 16–128 ASCII-character key; `listStoredCards(cardUserKey)` and `getStoredCard(storedCardToken)` read them. The card fields are sent as you pass them and never appear in an SDK error message or `toString()`.

`createMarketplaceIntent(body[, idempotencyKey])` (`POST /api/v1/payments/marketplace/intents`, signed) takes the intent body plus `sellers[]` (`{subDealerId, amountMinor, scenario?}`) and `multiSellerPolicy`. The sellers' `amountMinor` strings must add up to `amount`; a different total is refused before sending.

`list(filters)` lists payments (`page`, `limit`, `status`, `customerId`, boolean `includeLegs`). `failoverRecoveryAnalytics(filters)` and `providerCredentialAnalytics(credentialId, filters)` read the analytics reports.

## Payment links

`client.paymentLinks()` manages payment links (`/api/v1/payments/links`). Every gateway call is signed; the signing key decides the merchant and the environment. Build the body with `CreatePaymentLinkRequest.fixed(...)`, `.open(...)` or `.itemized(...)` (lines: `PaymentLinkItem`, questions: `PaymentLinkCustomField`); a raw body map is checked against `PaymentLinkValues.PAYMENT_LINK_SPEC_FIELDS`. Amounts are canonical minor-unit strings.

```java
Map<String, Object> link = client.paymentLinks().create(
        CreatePaymentLinkRequest.fixed(PaymentLinkValues.Usage.SINGLE_USE, "150000", "TRY", "Invoice 2026-001")
                .withRecipient(Map.of("email", "buyer@example.com"))
                .withExpiresAt(Instant.now().plus(Duration.ofDays(7))),
        persistedOperationKey);
client.paymentLinks().send((String) link.get("id"), PaymentLinkValues.DeliveryChannel.EMAIL, persistedSendKey);
```

`create` and `send` require an `Idempotency-Key` (8–200 printable ASCII characters); `update(linkId, expectedRowVersion, changes[, key])`, `pause`, `resume`, `deactivate` and `action` take an optional one. `usage`, `amountMode` and `currency` cannot be updated. `list`, `listAttempts` and `listPayments` return a `PaymentLinkPage` (`items`, `hasMore`, `nextCursor`, `totalCount`); `iterate`, `iterateAttempts` and `iteratePayments` follow the cursors. `qr(linkId, format, size)` returns the image bytes (`svg` or `png`, 128–2048 px).

Link images take three steps: `createImageUpload(fileName, contentType, sizeBytes)` (PNG, JPEG or WebP), a PUT of the bytes to the returned `uploadUrl`, then `confirmImageUpload(assetId)`; `uploadImage(fileName, contentType, bytes)` runs all three and returns the published `PaymentLinkImage`. The PUT goes to the storage host, not the gateway: it carries only the returned `uploadHeaders`, never the access token or the request signature. It is sent through `HttpTransport.sendBytes(...)`; `JdkHttpTransport` implements it, and a custom transport must override it to upload images.

## Wallet

`client.wallet()` covers the wallet API (`/api/v1/wallet/*`) through sub-clients: `programs()`, `endUsers()`, `wallets()`, `deposits()`, `corporate()`, `fees()`, `transfers()`, `withdrawals()`, `operations()`, `topups()`, `payments()`, `qr()` and `bulkPayouts()`, plus `ping()`. Every call is signed, reads included. Each call is checked against `WalletRoutes` (one row per route: method, path, `Idempotency-Key` rule, body and query fields) before anything is sent: an unknown field or filter, a missing required field, an `amount` that is not a minor-unit digit string or a missing key throws `ConfigurationException`.

```java
Map<String, Object> started = client.wallet().transfers().initiateW2W(Map.of(
        "endUserId", endUserId, "sourceWalletAccountId", accountId,
        "amount", "12550", "currency", "TRY", "destinationPhone", "+905551112233"), persistedKey);
client.wallet().transfers().completeW2W((String) started.get("operationId"), Map.of(
        "endUserId", endUserId, "integrityHash", started.get("integrityHash"), "nonce", started.get("nonce")),
        persistedCompleteKey);
```

Money moves in two steps: `initiate…` reserves the limit, `complete…` commits it with the returned `integrityHash` and `nonce` (and the OTP when asked); the complete calls put `operationId` into the body themselves. Lists return a `WalletPage`; `iterate(filters)` follows the cursors. `qr().image(qrId, format, scale)` returns the SVG or PNG bytes. Bulk payouts follow maker-checker: the approving key must differ from the creating key.

### Basket

`payments().request(...)` and `payments().collect(...)` require `basketItems`: what the buyer pays for, line by line. `qr().create(...)` requires it on a `MERCHANT_DYNAMIC` QR (kept with the QR and copied to the payment) and refuses it on the other QR types. An item carries the card basket item fields (`WalletValues.BasketItemFields.REQUIRED`: `id`, `name`, `price`, `category1`, `itemType`) and the optional ones (`BasketItemFields.OPTIONAL`: `category2`, `productCategory`, `quantity`, `unit` (`WalletValues.BasketUnit`), `unitPrice`, `discountAmount`, `vatRate`, `vatAmount`, `sku`, `barcode`, `description`, `imageUrl`, `productUrl`). `price` is the line total in minor units, and the prices add up to `amount`; shipping is an item too. With `unitPrice`, `price` = `unitPrice` × `quantity` − `discountAmount`. At most 200 items. `orderDescription` (at most 140 characters) is the order title the buyer sees.

```java
client.wallet().payments().request(Map.of(
        "buyerWalletNo", buyerWalletNo, "amount", "9900", "currency", "TRY", "paymentPurpose", "ORDER",
        "orderRef", orderRef, "orderDescription", "2 items — Coffee, Shipping",
        "basketItems", List.of(
                Map.of("id", "COFFEE-250", "name", "Filter Coffee 250 g", "price", "8900", "category1", "Food",
                        "itemType", "PHYSICAL", "quantity", "2", "unitPrice", "4450"),
                Map.of("id", "SHIPPING", "name", "Shipping", "price", "1000", "category1", "Shipping",
                        "itemType", "VIRTUAL", "unit", WalletValues.BasketUnit.SERVICE))),
        "wallet-pay-" + orderRef);
```

The gateway answers a basket error with 400 and books nothing (`WalletValues.BasketErrorCode`: `REQUIRED`, `INVALID`, `TOTAL_MISMATCH`, `TOO_LARGE`). `payments().get(...)` and `operations().get(...)` return the basket on `operation`: `basketItems` (each with `lineNo`), `orderDescription`, `basketItemCount`, `basketDigest` (all null without a basket); lists carry `orderDescription` and `basketItemCount`. The `wallet.payment.*` webhooks carry the basket; above 32 KB only the summary with `basketTruncated: true`.

### Fee rules

Fee rules: quote with the customer (`endUserId`, and `rail` / `recipientType` / `merchantEndUserId` when the rule depends on them) and show the fee with its reason: `appliedRuleName` (the name you gave the rule in the panel, customer-facing), `resultKind` and the remaining free allowance (`allowance`: `unit`, `period`, `limit`, `remaining`). Send the quote's `feeQuoteToken` back when starting the operation: if the fee changed before the customer confirmed (a rule or schedule changed, the allowance was used, or the token is older than 10 minutes), the gateway refuses the start (400 `WALLET_VALIDATION` "… re-quote required", or `WALLET_INTEGRITY_INVALID` for an altered token) and no money moves. Quote again, show the new fee and ask the customer to confirm again with a new key; never retry silently. Operations carry `initiationChannel`, `feeRuleName` and `feeResultKind`.

Card spending quote (`operationType` `CARD_AUTH`): send the optional `merchantCode` (the merchant's 4-digit category code), `spendRegion` (`DOMESTIC`, `INTERNATIONAL`) and `cardEntryMode` (`CONTACTLESS`, `CHIP`, `ECOMMERCE`, `OTHER`) to get the fee a real card spend would be charged. A field you leave out counts as not provided with the spend: a fee rule that looks at it does not apply. With any other `operationType` the gateway refuses these fields (400 `WALLET_VALIDATION`). Values: `WalletValues.FeeSpendRegion`, `WalletValues.FeeCardEntryMode`.

Card top-up quote (`operationType` `TOPUP_CARD`): the card is charged the amount, and the fee and its tax come out of the money added to the wallet. When fee + tax is not less than the amount the quote carries `amountTooLow: true`, and starting that top-up is refused before the card is charged (422 `WALLET_TOPUP_AMOUNT_TOO_LOW`, `WalletValues.FeeErrorCode.TOPUP_AMOUNT_TOO_LOW`): ask the customer for a higher amount. `amountTooLow` is `false` for every other movement; a gateway that does not send it yet means `false`.

```java
Map<String, Object> quote = client.wallet().fees().quote(Map.of(
        "programId", programId, "operationType", WalletValues.FeeOperationType.W2IBAN_WITHDRAW,
        "currency", "TRY", "amount", "50000", "endUserId", endUserId, "rail", WalletValues.FeeRail.FAST));
// show feeAmount + taxTotal, appliedRuleName, allowance
Map<String, Object> request = new HashMap<>(ibanTransfer);
request.put("feeQuoteToken", quote.get("feeQuoteToken"));
try {
    client.wallet().transfers().initiateW2Iban(request, initKey);
} catch (LunixiApiException e) {
    if (!WalletValues.FeeErrorCode.isRequoteRequired(e.code().orElse(null), e.getMessage())) {
        throw e;
    }
    // the fee changed: quote again, show the new fee, ask again (new key)
}

// what a card spend would cost (card spending only)
Map<String, Object> cardQuote = client.wallet().fees().quote(Map.of(
        "programId", programId, "operationType", WalletValues.FeeOperationType.CARD_AUTH,
        "currency", "TRY", "amount", "50000", "endUserId", endUserId, "merchantCode", "5411",
        "spendRegion", WalletValues.FeeSpendRegion.INTERNATIONAL,
        "cardEntryMode", WalletValues.FeeCardEntryMode.CONTACTLESS));
```


### Customer session on your site (merchant-vouched)

Your customers can use their wallet on your site without a separate wallet login. Your signature stands in for the password on first activation, never for the code: the session opens only when the customer types the code sent to the e-mail address you pinned when you created them. The key needs `wallet:program:read`, `wallet:enduser:read`, `wallet:enduser:manage` and `wallet:customer-session:create`; a missing one is always 403 `auth.permission.forbidden`. Do not give this key money permissions.

1. Create the end user with `customerContact: {email}` (requires `externalCustomerId` and `accountType` `PERSONAL`). The address is pinned: another one later is 409 `WALLET_CUSTOMER_CONTACT_PINNED`. When `enrollment.status` is `LINKED_EXISTING`, codes go to the existing identity's own address and `start` needs the customer's wallet `password`.
2. `start` sends the code (the platform picks EMAIL or SMS); an ACTIVE customer also sends `password`.
3. `complete` with the code (and `newPassword` when `passwordSetupRequired`) returns the tokens; store them.
4. Call the customer's portal routes through `wallet().portal(...)`.

```java
Map<String, Object> target = Map.of("programId", programId, "externalCustomerId", customerId,
        "clientInstanceId", installationId);               // stable per installation: [A-Za-z0-9._:-], 8-128
WalletCustomerSessions sessions = client.wallet().customerSessions();
Map<String, Object> startRequest = new HashMap<>(target);
startRequest.putAll(Map.of("clientLabel", "Mağaza: example.com", "locale", "tr"));
Map<String, Object> challenge = sessions.start(startRequest, "ms-start-" + customerId + "-" + attemptId, requestIp);

Map<String, Object> completeRequest = new HashMap<>(target);
completeRequest.putAll(Map.of("challengeId", challenge.get("challengeId"), "code", code));
// add "newPassword" when challenge.get("passwordSetupRequired") is true
Map<String, Object> tokens = sessions.complete(completeRequest);

WalletPortalClient portal = client.wallet().portal(programId + ":" + customerId, tokenStore);
portal.saveSession(tokens);
Map<String, Object> balances = portal.getBalances();
```

Every portal call carries `Authorization: Bearer <accessToken>` and your Ed25519 signature; a token copied out of your database is useless without your private key. The access token is refreshed before it expires (and once after a 401 `AUTH_CUSTOMER_SESSION_INVALID`), one refresh at a time per customer: a refresh token sent twice revokes the whole session (`AUTH_REFRESH_REUSED`). `WalletCustomerTokenStore` keeps one `WalletCustomerSessionRecord` per customer key (encrypt it at rest); override `withLock(customerKey, work)` when several processes share the store. `InMemoryWalletCustomerTokenStore` is for tests and single-process servers.

When an operation asks for a step-up, the customer confirms it with the wallet password and a code bound to that operation: `startOperationStepUp(operationId, Map.of("password", password), key)` then `verifyOperationStepUp(operationId, Map.of("challengeId", …, "code", code))` returns the single-use `trustedActionToken` for `completeW2W` / `completeQrPay`.

Errors: `WalletCustomerSessionExpiredException` and `WalletCustomerRefreshReusedException` have `sessionEnded()` true (the stored tokens are deleted; start a new session); `WalletCustomerSessionBindingException` means the call was signed by another key; `WalletCustomerSessionNotIssuedException` (503 on `complete`) means the code was consumed without a session; `WalletCustomerUpstreamException` (502 `AUTH_UPSTREAM_ERROR`) is a service error the SDK does not retry — repeat the same call later. A password policy refusal of `newPassword` (422, `WalletValues.CUSTOMER_PASSWORD_POLICY_CODES`) does not consume the code. Revoke an installation's access with `sessions.revoke(target with reason)` when the user is deleted, the wallet is detached or the credentials change — not on logout (`portal.forgetSession()` only deletes your stored tokens); on `WalletCustomerRevokeIncompleteException` send the same call again. Before the platform sends codes by SMS, verify the phone with `portal.startPhoneVerification(Map.of("locale", "tr"), null)` and `portal.completePhoneVerification(Map.of("challengeId", …, "code", …))`.

The customer can change the wallet's e-mail address (where the codes go) with the wallet password and a code to each address; completion ends the customer's sessions (the stored tokens are deleted, the customer signs in again). Pass the customer's IP when you create the portal client for a request: it is sent on every portal call as `X-Lunixi-End-User-Ip` (a signal for 3-D Secure and fraud checks, not signed).

```java
WalletPortalClient portal = client.wallet().portal(customerKey, tokenStore).withEndUserIp(request.getRemoteAddr());
Map<String, Object> change = portal.startEmailChange(
        Map.of("newEmail", newEmail, "password", password, "locale", "tr"),
        "email-change-" + userId + "-" + attempt);          // required, 16-64 of [A-Za-z0-9_-]
String changeId = (String) change.get("changeId");
portal.verifyCurrentEmailChange(changeId, Map.of("code", currentCode));   // code sent to the current address
Map<String, Object> done = portal.completeEmailChange(changeId, Map.of("code", newCode)); // to the new address
// done.get("reauthRequired") == TRUE -> portal.hasSession() is false; start a new session
```

`resendEmailChange(changeId, null)` sends the current phase's code again and `getEmailChange(changeId)` reads the request. Only the session that started the change can continue it.

## Bank accounts

`client.bankConnect()` reads your connected bank accounts (`/api/v1/bank-connect`): `listBanks`, `listConnections` / `getConnection`, `listAccounts` / `getAccount`, `listBalances`, `listTransactions` / `getTransaction` (each list with `iterate…`) and `requestSync(accountId)`. Every call is signed. Filters are checked before sending against `BankConnectValues.FILTERS`: the value sets, `limit` 1–100, at most 100 account ids, minor-unit amount strings with `minAmountMinor <= maxAmountMinor`, `bookedTo` only with `bookedFrom`, and a window of at most 92 days. Connecting a bank happens in the Lunixi dashboard only.

`transfers()` sends outgoing transfers (`listPurposes`, `preview`, `create`, `list` / `iterate`, `get`), `transferRecipients()` keeps your saved recipients (`list` / `iterate`, `create`, `update`, `delete`) and `fx()` exchanges currency between two accounts of one connection (`listRates`, `createQuote`, `createOrder`, `listOrders` / `iterateOrders`, `getOrder`). Both need the `bank-connect:transfer` scope and a key with an IP allowlist. `create` and `createOrder` check the `Idempotency-Key` you pass (8–200 printable ASCII characters) or generate a UUID v4, and a network error or a 5xx is retried with the same key; keep your own key to retry safely across processes. Bodies are checked against `BankTransferRoutes`: a transfer or a preview takes exactly one receiver (`receiverIban`, `recipientId` or `receiverAccountId` for your own account), `receiverName` only required with `receiverIban`. Webhooks: `BankConnectEvents` (`bank_account.*`, read with `BankAccountTransactionReceived.fromEvent`) and `BankTransferEvents` (`bank_transfer.*`, read with `BankTransferWebhookData.fromEvent`); these are not the payment method's `payment.bank_transfer.*` events.

`posAccounts()` reads the bank's merchant (POS) records on connections with `POS_ACQUIRING` (`listAccounts` / `getAccount`, `listTerminals`, `listTransactions`, `listStatement`, each list with `iterate…`, `getDaySummary(posAccountId, businessDate)` and `requestSync(posAccountId)`). Transaction filters `from` / `to` are at most 92 days apart; statement `from` / `to` and `businessDate` are `YYYY-MM-DD` (`BankConnectValues.POS_FILTERS`). Webhook: `BankPosEvents` (`bank_pos.*`, read with `BankPosDayClosed.fromEvent`).

## Sanction screening

`client.sanction()` screens names, crypto wallets, bank accounts, transactions, public procurement bans and adverse media, runs ongoing monitoring and reads entity intelligence and your deny list (`/api/v1/sanction/*`). These calls carry the access token only (no request signature). Bodies and filters are checked against `SanctionRoutes` (fields, nested lists, at least one of `parties` / `accounts` for a transaction, the risk domain and mode sets) before sending.

Screening returns matches, not verdicts. Read a result with `SanctionClient.isClearScreening(result)`: it is clear only when nothing matched and, where coverage is reported, `coverageStatus` is `COMPLETE`. A screening that cannot run is a 503 (`ServiceUnavailableException`), and a 2xx answer whose `status` is not `success` throws; neither comes back as an empty result.

Country risk: name screening also takes `nationality`, `residenceCountry` (a person) and `registrationCountry` (an organization), ISO 3166-1 alpha-2, compared only with the country risk lists and never read by name matching. The answer's `jurisdictionRisk` holds `ruleVersion`, `status` (`ASSESSED`, `NO_COUNTRY`, `UNAVAILABLE`), `subjectCountries`, `matches`, `lists`, `effect` (`REVIEW`, `INFO`, `NONE`) and `decisionRaised`. A country on the FATF call-for-action list (`FATF_CALL_FOR_ACTION`) turns an `allow` into a `review` (`REVIEW_HIGH_RISK_JURISDICTION`); the FATF increased-monitoring list (`FATF_INCREASED_MONITORING`) and the EU high-risk third countries (`EU_HIGH_RISK_THIRD_COUNTRIES`) are information only; a country never blocks. A field that does not apply to the subject type, or an invalid code, is refused with 400 `sanction.screen_name.failed` (`details.issues[].code`: `FIELD_NOT_APPLICABLE_FOR_SUBJECT_TYPE`, `NATIONALITY_INVALID`, `RESIDENCE_COUNTRY_INVALID`, `REGISTRATION_COUNTRY_INVALID`). Bulk rows and column mapping take the same three fields.

```java
Map<String, Object> result = client.sanction().screenName(Map.of("name", "Customer Name", "subjectType", "person", "nationality", "TR"));
// result.get("jurisdictionRisk"): null on older screenings; effect SanctionValues.JurisdictionRiskEffect.*
Map<String, Object> site = client.sanction().screenWebsite(Map.of("website", "https://www.example.com/path"), "site-check-cust-42");
// site.get("domain"), site.get("hits") (matchType: SanctionValues.WebsiteMatchType.*), site.get("decision")
```

Website screening compares the host in canonical form with the websites on the lists: the listed host itself (`EXACT_HOST`) or a subdomain of it (`PARENT_DOMAIN`). The decision is `review` or `allow`, never a block. Webhook `sanction.monitoring.jurisdiction_risk_found`: a monitored subject's country entered the FATF call-for-action list.

The name, wallet, website, account, transaction and public procurement ban screenings take an optional idempotency key, sent as the `Idempotency-Key` header (8–120 printable ASCII characters without spaces; otherwise 400 `sanction.idempotency_key.invalid`); without one no header is sent. A bulk result row read one by one may carry `jurisdictionRisk[]` (`field`, `country`, `listCode`, `listName`, `effect`, `listDate`); the row list does not.

## Insurance

`client.insurance()` offers, sells and services insurance for basket items (`/api/v1/insurance`): `listProducts`, `searchProducts`, `listReferenceValues`, `createQuote` / `getQuote`, `createOrder` / `listOrders` / `getOrder`, `bindPayment`, `confirmPayment`, `issuePolicy`, `cancelOrder`, `refundPremium`, `getPolicyDocument`, `getPolicyReceipt`, `getPolicyCertificate`, `getReconciliationSummary` / `listReconciliationOrders` / `exportReconciliation`, and `createLead` / `listLeads` / `getLead` (each list with `iterate…`). Every call is signed.

`createOrder`, `confirmPayment`, `issuePolicy`, `cancelOrder`, `refundPremium` and `createLead` require an `Idempotency-Key` (8–200 printable ASCII characters); `createQuote` and `bindPayment` take one optionally. A quote's basket is either `paymentIntentId` or `context.items`, never both. The field rules of an insurance type's own object are not repeated in the SDK: the gateway answers 422 `insurance.validation.invalid` with every error at once. `InsuranceClient.consentFromQuote(option, acceptedAt)` builds the order's `consent`, and `InsuranceClient.premiumBasketItem(order, name, category1)` the premium item of a payment that collects the premium. Policy files return `InsuranceDocument` (PDF bytes) and the export returns `InsuranceReconciliationExport` (CSV bytes with `truncated`, `nextCursor` and `aborted`). Webhooks: `InsuranceEvents`, read with `InsuranceWebhookData.fromEvent` (orders) and `InsuranceLeadWebhookData.fromEvent` (leads).

## Subscriptions

`client.subscriptions()` covers `/api/v1/subscriptions/*` (and the portal-link routes under `/api/panel/v1/subscriptions/portal`): `create`, `get`, `list`, `cancel`, `pause`, `resume`, `changePlan` and `auditLogs`, plus the sub-clients `plans()`, `customers()`, `cards()`, `invoices()` (`voidInvoice` for the catalog's `invoices.void`), `portal()`, `products()`, `features()`, `addons()` and `usage()`. Calls carry the access token only (no request signature). `create` requires an `Idempotency-Key` (the argument or the request's `idempotencyKey`; it is also sent in the body); plan, customer, card, plan-change and charge-retry writes take one optionally.

```java
Map<String, Object> subscription = client.subscriptions().create(Map.of(
        "customerId", customerId, "planId", planId, "paymentCardId", cardId), persistedKey);
SubscriptionPage invoices = client.subscriptions().invoices().list(Map.of("subscriptionId", subscription.get("id")));
```

Every call is checked against `SubscriptionRoutes` before sending: unknown or missing body fields, unknown filters, a missing key and the value sets (`collectionMethod`, `billing.frequency`, `behavior`, `verificationMode`, `sdkMode`) throw `ConfigurationException`. Amounts are canonical minor-unit strings (`"9900"` = 99.00 TRY, `"0"` for a free plan), checked in bodies, filters and answers. Subscription, plan, customer, card, invoice and audit-log lists return a `SubscriptionPage` (send `nextPageToken()` back as `pageToken`); the catalog and portal-link lists return a `RoutePage`. `SubscriptionValues.isActive`, `isTerminal` and `portalUrl(link)` read a subscription and a hosted portal link; webhooks are `SubscriptionEvents`.

## KYC

`client.kyc()` creates and follows KYC, KYB and evidence sessions (`/api/v1/kyc/*`, access token only): `createSession`, `getSession`, `listSessions`, `setJurisdiction`, `setPrimaryDocument`, `uploadDocument`, `timeline`, `submit`, `manualReview`, `evidenceRequest`, and the admin calls `merchantPolicy`, `updateMerchantPolicy`, `rotateWebhookSecret`, `webhookOutbox`, `retryWebhookEvent` and `erasureRequests`. A `person` or `company` map is sent as `customer` with its `customerType`, and `metadata` as the JSON text `evidenceContextJson`. `listSessions` takes only `limit` and `cursor` (`pageSize` / `pageToken` are read as the same); any other filter is refused rather than dropped. The `kyc.*` webhook (`KycEvents`) is the authority for the result; `KycValues.isSessionTerminal` and `assuranceMeets` read a session. Error messages name fields, never values: a document image never appears in one.

## Identity

`client.identity()` reads device and account-linking signals (`/api/v1/identity/live-sessions`, access token only): `analyzeSync`, `analyze`, `accountLinks`, `getSession`, `relatedSessions`, `timeline`, `topSources` and `listSessions`. It returns risk flags, reason codes and the identity snapshot, not a verdict. `IdentityClient.isDeviceShared(accountLinks[, threshold])` and `linkReasons(accountLinks)` read an `accountLinks` answer.

`analyzeSync` / `analyze` send a replay-protection `requestNonce` (1-200 characters); the SDK generates one per call when you give none (the server refuses a synchronous analysis without it, `identity.analysis.nonce_required`). A repeated attempt of the same call carries the same nonce and gets the stored result; a nonce reused with a different body is refused (`identity.analysis.nonce_reuse`).

### Agents calling your API or MCP tools

When an AI agent calls your API or a tool of your own MCP server, there is no browser and no fingerprint. `client.identity().agents().verify(...)` checks the agent's HTTP message signature that reached your server and, optionally, an agent mandate: what the customer allowed the agent to do. The answer is evidence; Lunixi does not allow or deny anything, your rule decides.

```java
// Once: the customer allows an agent to pay up to TRY 500 per payment, TRY 2,000 in total.
Map<String, Object> mandate = client.identity().agentMandates().create(
        IdentityAgentMandateRequest.create("customer-42", "agent.example")   // your customer id, stored as a keyed hash
                .limits("50000", "200000", "TRY")
                .validUntil(Instant.now().plus(Duration.ofDays(30))));

// Per call: forward the signature headers exactly as received.
Map<String, Object> evidence = client.identity().agents().verify(
        IdentityAgentVerifyRequest.create("mcp", "order-42-attempt-1")
                .httpSignature(IdentityAgentHttpSignature.of("POST", "shop.example.com", "/mcp")
                        .signature(signature).signatureInput(signatureInput).signatureAgent(signatureAgent))
                .mandate((String) mandate.get("id"), "12500", "TRY")
                .subjectRef("customer-42")
                .consume(true));
// evidence.agent.classification: verified_agent, verification_failed, none, …
```

- Only an HTTP message signature is accepted as proof. An agent that cannot be verified is an answer (`verification_failed` or `none`), not an exception.
- The authority must be one of the allowed origins of your active publishable key for identity; otherwise the signature is reported as failed.
- `consume(true)` debits the mandate only for a verified agent, with `subjectRef`, and a signature with a nonce; otherwise `mandateConsumption.skippedReason` says why not. The same idempotency key (a body field, not a header) returns the first answer (`replayed: true`) and never debits twice; the same key with another request is 409 `identity.agent_verify.idempotency_conflict`.
- The signed evidence (`proof.token`) and the signed mandate (`documentJws`) come back only when signed with an asymmetric key (`proof.verifiable`, `documentVerifiable` true).
- Mandates: `get(id)`, `list(IdentityAgentMandateFilter.create().status("active").limit(50))`, `iterate(filter)`, `revoke(id, reason)`. A mandate that is not yours throws `LunixiApiException` with status 404 and code `identity.agent_mandate.not_found` (`IdentityAgentValues.ErrorCode`).
- Error messages name the field, never its value: signature headers and customer references stay out of them.

#### Action scope and two-step reservation

A mandate can list what the agent may do (`actions`, codes from `IdentityAgentValues.ACTIONS` such as `transfer.fast` or `account.transactions_read`, or your own `custom:<name>`), which tools it may call (`tools`), on which host (`audience`), how much per time window (`velocity`) and above which amount the user must confirm (`confirmationAbove`). Mandates without these fields behave as before.

```java
Map<String, Object> mandate = client.identity().agentMandates().create(
        IdentityAgentMandateRequest.create("customer-42", "agent.example")
                .limits("50000", "200000", "TRY")
                .actions(List.of(
                        IdentityAgentMandateAction.create("transfer.fast")
                                .perTransactionMax("25000").recipientRefs(List.of("payee-001")),
                        IdentityAgentMandateAction.create("account.transactions_read")
                                .accountRefs(List.of("account-001")).lookbackDays(90)))
                .tools(List.of("create_transfer", "read_transactions"))
                .velocity(List.of(IdentityAgentMandateVelocity.create(86_400).maxCount(5)))
                .confirmationAbove("20000")
                .validUntil(Instant.now().plus(Duration.ofDays(30))));
```

To debit only when your tool really ran, hold the amount first, then confirm or give it back:

```java
Map<String, Object> toolArguments = Map.of("amount", "12500", "currency", "TRY", "recipient", "payee-001");
String digest = IdentityAgentsClient.argumentsDigest(toolArguments);   // "sha256:…"

Map<String, Object> evidence = client.identity().agents().verify(
        IdentityAgentVerifyRequest.create("mcp", "order-42-attempt-1")
                .httpSignature(signature)
                .mandate((String) mandate.get("id"), "12500", "TRY")
                .subjectRef("customer-42")
                .toolName("create_transfer").recipientRef("payee-001")
                .action("transfer.fast")
                .argumentsDigest(digest)
                .reserve(true).reserveTtlSeconds(120));
Map<String, Object> hold = (Map<String, Object>) evidence.get("mandateReservation");
String reservationId = (String) hold.get("reservationId");   // only when hold.performed and outcome allowed

try {
    runYourTransferTool(toolArguments);
    client.identity().agents().commitReservation(reservationId,
            IdentityAgentReservationCommit.create("order-42-commit-1").amount("12500").argumentsDigest(digest));
} catch (RuntimeException toolFailed) {
    client.identity().agents().releaseReservation(reservationId, "order-42-release-1");
    throw toolFailed;
}
```

- `reserve(true)` and `consume(true)` cannot be combined; `reserveTtlSeconds` (10-900, default 300) needs `reserve(true)`. A hold that is neither committed nor released is given back when it expires.
- Commit and release answer `outcome` (`committed`, `released`, or why not: `reservation_expired`, `reservation_committed`, `reservation_released`, `amount_mismatch`, `arguments_mismatch`) with `applied`. A committed hold is never reversed. A reservation that is not found throws `LunixiApiException` with status 404 and code `identity.agent_mandate.reservation_not_found`.
- With `action`, `amount` is no longer required with a mandate: actions that move no money (`account.balance_read`) send none. The context may carry `accountRef`, `lookbackDays` (0-3660), `instrumentRef` and `institutionRef` for actions limited by data scope or by an allow-list.
- `argumentsDigest(value)` is `sha256:` and the hex SHA-256 of the canonical JSON (RFC 8785) of the value; members are sorted, so key order does not matter. Whole numbers only (decided by value: `1.0` is `1`; a fraction is refused): pass amounts and decimals as strings, or it throws `ConfigurationException`.
- The mandate is evidence: it does not start or stop a payment. Your own rule decides.
- Integrity: `.integrity(true)` on the mandate request makes the mandate refuse a call whose agent signature does not cover the request body (forward `contentDigest` and `bodyDigest`, see below): nothing is debited or held and the reason is `body_not_bound`. `IdentityAgentMandateAction.requireBodyBound(boolean)` overrides it for one action type. The mandate answer shows `integrity` and `actions[].requireBodyBound` when set.

#### User confirmation with a passkey

When a mandate asks for the user's confirmation (an action marked `requiresConfirmation`, or an amount above `confirmationAbove`), the user confirms with a passkey on your own domain. Register the passkey's public key once, get a single-use challenge, let your page run the passkey prompt, then send the assertion.

```java
// Once, after the user created a passkey on your page: register its public key (a JWK).
client.identity().agentConfirmationKeys().register(IdentityAgentConfirmationKeyRequest.create(
        "customer-42", credentialId, Map.of("kty", "EC", "crv", "P-256", "x", x, "y", y), "ES256",
        "shop.example.com"));

// A held amount, in three steps: reserve (verify with reserve(true)) → confirm → your tool → commit.
IdentityAgentsClient agents = client.identity().agents();
Map<String, Object> challenge = agents.createReservationConfirmationChallenge(reservationId,
        "TR** **** **** **** **** **26");   // the recipient masked by you: at most 6 digits, not stored
if (!IdentityAgentsClient.verifyConfirmationChallenge(challenge)) {
    agents.releaseReservation(reservationId, "order-42-release-1");   // not bound to its context: do not prompt
    return;
}
Map<String, Object> context = (Map<String, Object>) challenge.get("context");
if (!reservationId.equals(context.get("reservationId")) || !"12500".equals(context.get("amount"))) {
    agents.releaseReservation(reservationId, "order-42-release-1");   // not the transaction you are about to run
    return;
}
// Your page first shows challenge.statement exactly as returned (action, amount, currency, recipient,
// agentPublisher). Only when the user accepts it does it call navigator.credentials.get({ publicKey: {
// challenge: <challenge.challenge, base64url-decoded>, rpId: "shop.example.com", allowCredentials: [...] } })
// and post the result back to your server.
Map<String, Object> confirmed = agents.confirmReservation(reservationId, "order-42-confirm-1",
        IdentityAgentConfirmation.webauthn((String) challenge.get("challengeId"),
                credentialId, clientDataJSON, authenticatorData, signature));   // all base64url
if (!"confirmed".equals(confirmed.get("outcome"))) {
    // confirmation_invalid (see confirmationReason), reservation_expired, …: do not run the tool.
    agents.releaseReservation(reservationId, "order-42-release-1");
    return;
}
try {
    runYourTransferTool(toolArguments);
    // The hold is confirmed: the commit needs no assertion. The binding fields are optional; each is
    // compared with the confirmed hold only when given.
    agents.commitReservation(reservationId,
            IdentityAgentReservationCommit.create("order-42-commit-1").amount("12500").argumentsDigest(digest)
                    .currency("TRY").action("transfer.fast").recipientRef("payee-001")
                    .agentKeyId("agent-key-2026-01"));
} catch (RuntimeException toolFailed) {
    agents.releaseReservation(reservationId, "order-42-release-1");   // the amount comes back
    throw toolFailed;
}
Map<String, Object> receipt = agents.getReservationReceipt(reservationId);   // stored at commit
```

- The reservation challenge is derived: `challenge` = base64url(SHA-256(`serverNonce` bytes ‖ `contextDigest` bytes)) and `contextDigest` = SHA-256 of the canonical JSON of `context` (mandate, reservation, action, amount, currency, recipient hash when the hold has one, arguments digest, agent publisher, agent key, expiry). `IdentityAgentsClient.verifyConfirmationChallenge(answer)` recomputes both and compares them in constant time; a context whose `typ` is not `agent_confirmation_context`, whose `v` is not 1 or with a member that is not a string or null does not verify, and `contextDigest` may be left out. It does not check that the context is your transaction, so compare `context` with your own record. `IdentityAgentsClient.confirmationContextDigest(context)` and `IdentityAgentsClient.deriveConfirmationChallenge(serverNonce, contextDigest)` compute the two values on their own. Show `statement` (`action`, `amount`, `currency`, `recipient` when you sent one, `agentPublisher`) to the user before the passkey prompt, exactly as returned. A `recipientDisplay` is sent as given (the server trims it). One that is longer than 128 characters, blank, carries a control character or more than 6 digits throws `ConfigurationException` before sending (the message never carries the value).
- Commit binding: `currency`, `action`, `recipientRef` (hashed by the server, never stored) and `agentKeyId` (the `keyid` of the agent call that runs the tool) are checked only when given. A mismatch answers `outcome` `currency_mismatch`, `action_mismatch`, `recipient_mismatch` or `agent_key_mismatch` with `applied` false; the hold stays open.
- Receipt: `agents().getReservationReceipt(reservationId)` returns the receipt stored at commit: `receipt` (the agent verification with `verificationId`, `bodyBound` and the signature digest; the hold; the user's confirmation with the credential hash, challenge, context and statement digests; the commit time), `receiptDigest` (SHA-256 of its canonical JSON), `signingAlg`, `verifiable`, and `receiptJws` / `signingKid` only when `verifiable` (asymmetric signature). After the customer's data was erased `receipt` is null and `subjectErasedAt` is set. A hold without a receipt (not committed) throws `LunixiApiException` with status 404 and code `identity.agent_mandate.receipt_not_found`.

- `confirmReservation` verifies the assertion and records it on the hold; the hold stays `reserved` (same expiry) and can still be released. Its `outcome` is `confirmed` (already confirmed: `confirmed` with `applied` false), `confirmation_invalid` with `confirmationReason`, `reservation_expired`, `reservation_committed` or `reservation_released`. You can also send the assertion directly with the commit (`IdentityAgentReservationCommit.confirmation(...)`).
- Commit, confirm and release answers always carry `userConfirmed` (a verified confirmation is recorded on the hold). When the mandate itself was confirmed with a passkey, a verify that debits or holds reads `agent.mandate.userConfirmed: true`; that is not a confirmation of this use.

- A mandate itself can be confirmed: `agentMandates().createConfirmationChallenge(request)` with the exact request you will create, then `agentMandates().create(request.confirmation(...))`. The mandate then reads `userConfirmation` (`method` `passkey`, `confirmed`, `confirmedAt`, `credentialIdHash`). An assertion that does not verify is 400 `identity.agent_mandate.confirmation_invalid` with `details.reason` (`IdentityAgentValues.CONFIRMATION_REASON_CODES`).
- When a hold needs confirmation, a commit without it answers `confirmation_required` and the hold stays open; a one-step debit (`consume(true)`) is refused with `confirmation_required`, so use reserve → confirm → commit.
- `agentConfirmationKeys().list(IdentityAgentConfirmationKeyFilter.create("customer-42").status("active"))` (the customer id travels in the body), `revoke(keyId)`. The public key and the raw credential id are never returned.
- `agentMandates().listReservations(mandateId, IdentityAgentReservationFilter.create().status("reserved"))` lists a mandate's holds with their state.
- The SDK checks the shape and sizes of the assertion only; Lunixi verifies it against the registered key.

#### Body binding, policy recommendation and verification records

If the agent's signature covers the request body (`content-digest`), forward the `Content-Digest` header and the digest of the body you received; the raw body is never sent:

```java
byte[] body = request.getInputStream().readAllBytes();
IdentityAgentHttpSignature signature = IdentityAgentHttpSignature.of("POST", "shop.example.com", "/mcp")
        .signature(request.getHeader("Signature"))
        .signatureInput(request.getHeader("Signature-Input"))
        .signatureAgent(request.getHeader("Signature-Agent"))
        .contentDigest(request.getHeader("Content-Digest"))
        .bodyDigest(IdentityAgentsClient.contentDigest(body));   // "sha-256=:<base64>:"
```

- The answer carries `bodyBound` (and `bodyDigestAlgorithm` when bound). `contentDigest(body)` hashes bytes as they are and a string as UTF-8.
- When you chose an agent policy in the panel (`strict`, `balanced` or `observe`), verify answers carry `recommendation` (`decision` `allow`, `deny` or `require_confirmation`, `reasonCodes`, `policy`, `policyVersion`; with `observe` also `wouldDecide`). It is advice about the agent's call: it never starts or stops a payment and is not a fraud decision; your own rule still decides. A hold made by the call stays held until you release it. `agents().getPolicy()` reads the chosen policy (changed in the panel only).
- `agents().listVerifications(IdentityAgentVerificationFilter.create().recommendation("deny").createdFrom(from))` and `agents().getVerification(verificationId)` read the durable record of every verification; a record that is not found throws with status 404 and code `identity.agent_verification.not_found`.

#### Agent sessions

An agent can log in with the user's mandate instead of the user's password. `openSession` verifies the agent's signature, debits one `auth.login` from the mandate and opens a short-lived session bound to the mandate, the customer and the agent (publisher and signing key). On each later call, `introspectSession` (or `verify` with `sessionToken`) tells whether the session is still valid and whether the calling agent is the one that opened it. Lunixi only records the session and reports its state: whether to let the agent in is your decision, and your own site session is not touched.

```java
IdentityAgentsClient agents = client.identity().agents();

// Login: the agent signed its login request to your server.
Map<String, Object> login = agents.openSession(
        IdentityAgentSessionOpenRequest.create("mcp", mandateId, "customer-42", "login-42-0001")
                .httpSignature(loginSignature)
                .ttlSeconds(900).idleTimeoutSeconds(300)
                .toolName("login"));
Map<String, Object> session = (Map<String, Object>) login.get("session");
if (!Boolean.TRUE.equals(session.get("opened"))) {
    return refuseLogin((String) session.get("reason"));   // gate on session.opened, not on HTTP 200
}
if (Boolean.TRUE.equals(session.get("tokenReturned"))) {
    // The token is returned once. Keep it on your server (encrypted at rest), never in a URL or a log.
    sessionStore.save("customer-42", (String) session.get("id"), (String) session.get("token"));
}

// Each later agent call: the agent presents the token; check it with the signature of this call.
Map<String, Object> state = (Map<String, Object>) agents.introspectSession(presentedToken, callSignature)
        .get("session");
if (!"active".equals(state.get("status")) || !"matched".equals(state.get("binding"))) {
    return refuseCall();   // ended, expired, not_found, or another agent presented the token
}

// Logout.
agents.endSession((String) session.get("id"), "logout");
```

- The mandate must be created with action catalog version 2 or later and allow `auth.login` (`IdentityAgentValues.ACTIONS`: `auth.login`, `auth.token_refresh`, `auth.logout`, `auth.signup`, `auth.password_reset`, `auth.session_list`; nature `access`). A mandate created earlier answers `opened: false` with `catalog_version_unsupported`; a mandate with 10 open sessions, `session_limit`.
- A replay with the same idempotency key returns the same session id with `tokenReturned: false` and no `token` (`replayed: true`): use the token of the first answer. `ttlSeconds` is 60-86400 (default 900) and never past the mandate's `validUntil`; `idleTimeoutSeconds` is 60-3600 and is renewed on every valid use.
- `verify(... .sessionToken(token))` answers `session` (`status`, `binding`) and does not debit or hold when the session is not active (`session_not_active`) or the calling agent did not open it (`session_binding_mismatch`); with an agent policy these are also recommendation reason codes. `listVerifications(IdentityAgentVerificationFilter.create().sessionId(id))` filters the records, and each record carries `sessionId`.
- `introspectSession` answers `not_found` for an unknown token and for another merchant's token alike. `binding` (`IdentityAgentValues.SESSION_BINDINGS`) is present only when you sent a signature.
- `refreshSession(sessionId, idempotencyKey[, ttlSeconds])` extends an active session (the token does not change; the mandate must allow `auth.token_refresh`); `refreshed: false` is an answer with a `reason`. `endSession(sessionId[, endReason])` is idempotent (`ended: false` when already over); `endReason` is `logout` (default) or `ended_by_merchant`. Revoking the mandate or erasing the customer ends its sessions at once.
- `agentMandates().listSessions(mandateId, IdentityAgentSessionFilter.create().status("active"))` lists the sessions of a mandate (never the token).
- The token never appears in an exception message, a URL or the `toString()` of `IdentityAgentVerifyRequest`. The answer of `openSession` is a plain `Map` that holds the token: do not log it.

#### One customer's mandates

`agentMandates().search(request)` lists every mandate one customer granted (delegated mandates of the same customer included), newest first, as a `RoutePage` like `list`. The customer id travels in the request body, never in a URL, and Lunixi does not store it.

```java
IdentityAgentMandateSearchRequest request = IdentityAgentMandateSearchRequest.create("customer-42").status("active").limit(50);
RoutePage page = client.identity().agentMandates().search(request);
page.items().forEach(mandate -> show(mandate.get("id")));
// next page: the same request with .cursor(page.nextCursor().get()) while page.hasMore()
```

#### Emergency stop and bulk revoke

The emergency stop suspends every agent operation of your account at once; bulk revoke withdraws every mandate of one customer or of one agent publisher.

```java
IdentityAgentsClient agents = client.identity().agents();
IdentityAgentMandatesClient mandates = client.identity().agentMandates();

// Stop: no agent debit, hold, confirmation, commit, session opening or refresh until you resume.
agents.setEmergencyStop(true, "suspected agent abuse");

// Revoke every mandate of one customer (or .issuerId(...): every mandate granted to one publisher), 500 per call.
IdentityAgentMandateRevokeAllRequest revokeAll = IdentityAgentMandateRevokeAllRequest.create()
        .subjectRef("customer-42").reason("customer_request");
Map<String, Object> result;
do {
    result = mandates.revokeAll(revokeAll);   // the same request again while hasMore is true
} while (Boolean.TRUE.equals(result.get("hasMore")));

// Resume.
agents.setEmergencyStop(false, null);
```

- While the stop is on, a debit or hold answers `agent_operations_suspended` (mandate outcome, `mandateConsumption.skippedReason`), commit and confirm answer the outcome `agent_operations_suspended` with the hold left open, and opening or refreshing a session is refused with the same reason. `verify` still returns evidence about who the agent is; with an agent policy the recommendation is `deny` with `agent_operations_suspended`. Ending sessions, revoking mandates and releasing holds keep working.
- The reason is required when turning the stop on (at most 256 characters, not blank; refused before sending otherwise); a blank reason is not sent when turning it off. Setting the current state again changes nothing (`changed: false`). `getEmergencyStop()` answers who changed it, when and why, with recent changes; policy history entries written by the stop carry `change: "emergency_stop"`.
- `revokeAll` takes exactly one of `subjectRef` and `issuerId` (refused before sending otherwise). Each mandate is revoked like `revoke`: its open holds are released (`releaseReason` `mandate_revoked`), its sessions end and its delegated mandates are revoked too. At most `IdentityAgentValues.REVOKE_ALL_BATCH_LIMIT` (500) mandates per call.

#### Delegation chains

A mandate created with `.delegation(2)` (`delegation: {allowed: true, maxDepth: 2}`) lets its agent hand a narrower mandate to another publisher's agent. You create the delegated mandate on behalf of the delegating agent, forwarding that agent's signature:

```java
Map<String, Object> child = client.identity().agentMandates().createDelegation(parentMandateId,
        IdentityAgentMandateDelegationRequest.create(
                        IdentityAgentMandateRequest.create("customer-42", "partner-agent.example")   // the receiving publisher
                                .limits("10000", "50000", "TRY")
                                .validUntil(Instant.now().plus(Duration.ofDays(7))),
                        "delegation-42-0001")
                .httpSignature(delegatingAgentSignature));   // verified like verify, replay-protected
// child: parentMandateId, rootMandateId, depth, delegatedByIssuerId, replayed
```

- The delegated mandate must fit inside its parent: same customer and currency, scope a subset, every limit at most the parent's, validity inside the parent's, depth at most `delegation.maxDepth` (1-3; the root is depth 0). Constraints you leave out (count, lists, tools, actions, windows, confirmation threshold, body rule) are inherited from the parent by the server; the money limits follow the same rule as a create (left out only for catalog actions alone). Every use of the delegated mandate also counts against every ancestor; a refusal anywhere in the chain carries `refusedByMandateId` (and reasons `parent_not_active`, `issuer_inactive`).
- A refusal throws `LunixiApiException` with status 400 and `IdentityAgentValues.ErrorCode.MANDATE_DELEGATION_REFUSED`; `details.field` and `details.reason` (`IdentityAgentValues.DELEGATION_REFUSAL_REASONS`) say why. A delegated mandate takes no passkey confirmation.
- `getChain(mandateId)` answers the ancestors (root first) and the direct delegated mandates (ids, depth, status, publishers only). `list(IdentityAgentMandateFilter.create().parentMandateId(id))` pages through the direct delegated mandates. The receipt of a hold committed under a delegated mandate carries `chain`; an ancestor's reservation list shows the mirror of that hold with `delegatedFromMandateId`.

#### Mandates that move no money

When every action of a mandate moves no amount (data reads, access, settings), the limits may be left out:

```java
client.identity().agentMandates().create(IdentityAgentMandateRequest.create("customer-42", "agent.example")
        .actions(List.of(IdentityAgentMandateAction.create("account.balance_read"),
                IdentityAgentMandateAction.create("account.transactions_read")))
        .validUntil(Instant.now().plus(Duration.ofDays(30))));
```

- Leaving the money limits out needs `actions` made of catalog codes only (`IdentityAgentValues.ACTIONS`, no `custom:` or unknown code), and then `confirmationAbove` and `velocity[].maxAmount` are refused before sending; which catalog actions carry no amount is the server's decision. Such a mandate refuses any use with an amount (`amount_not_allowed`), and its answer has `limits.perTransactionMax`, `totalMax` and `currency` `null`: read them null-safely.

#### Trust layers and agent history

"Verified" is not the same as "trusted": a verified publisher signature says who the agent is, not that it behaves well. Ask `verify` to name the layers separately, and to add the facts your account has about the publisher:

```java
Map<String, Object> evidence = client.identity().agents().verify(IdentityAgentVerifyRequest.create("mcp", "order-42-verify")
        .httpSignature(signature)
        .include(List.of("trust", "agentHistory")));
// trust: publisher (verified | unverified | failed), session, bodyBound, userConfirmed, history
// agentHistory: issuerId, firstSeenAt, lastSeenAt, last24h / last30d counts, windowCapped
```

- History is facts, not a score: first and last seen, verifications and failed proofs for the last 24 hours and 30 days (this call excluded); no customer data. It does not change the recommendation. With more than 10,000 verifications in 30 days `windowCapped` is true and the 30-day counts are a lower bound.
- `agents().getIssuerHistory("agent.example", "agent-key-2026-01")` answers the full facts of one publisher registered for your account (also mandate refusals by reason, invalid confirmations, ended sessions by reason). The issuer id is percent-encoded in the path. A publisher that is not registered throws with status 404 and `IdentityAgentValues.ErrorCode.HISTORY_ISSUER_NOT_FOUND`.

#### Agent endpoint domains and the publisher directory

If your MCP or API server answers on a host that is not one of the origins of your identity publishable keys, register it as an agent endpoint domain; the agent signature's `@authority` may then be that host. Passkey origins are not affected.

```java
IdentityAgentsClient agents = client.identity().agents();
agents.addEndpointDomain("mcp.shop.example");
Map<String, Object> domains = agents.listEndpointDomains();   // items, maxItems
agents.removeEndpointDomain(domainId);

// Known agent publishers curated by Lunixi: enable one instead of registering it by hand.
Map<String, Object> directory = agents.listPublisherDirectory();   // items
agents.enablePublisherDirectoryEntry("example-agent");
agents.disablePublisherDirectoryEntry("example-agent");
```

- A domain is a host with an optional port (`api.shop.example:8443`): no scheme, path, wildcard, user info, whitespace or IP address, at least two labels. One the server would refuse throws `ConfigurationException` before sending (`IdentityAgentValues.ENDPOINT_DOMAIN_REJECTIONS` lists the reasons). Adding a registered domain again answers `added: false`. At most 50 per account: one more is 409 `ENDPOINT_DOMAIN_LIMIT_REACHED`.
- Enabling a directory entry is idempotent (`changed: false`). A suspended entry is 409 `PUBLISHER_DIRECTORY_ENTRY_SUSPENDED`; a publisher you registered by hand, 409 `PUBLISHER_DIRECTORY_ISSUER_CONFLICT`; an unknown entry, 404. When Lunixi suspends an entry, the publisher becomes inactive for every account that enabled it (no verification, mandate debits stop with `issuer_inactive`).

## Marketplace

`client.marketplace()` splits a payment across sub-dealers and manages them. The split charges (`createCheckoutIntent`, `chargeMarketplaceCard2d`, `chargeMarketplaceCard3d`, and the raw `chargeMarketplaceCard`) go to `/api/v1/payments/marketplace/*`, signed, with an optional `Idempotency-Key`. Pass one leg per sub-dealer, `{subDealerId, amountMinor, scenario?}`, and the `multiSellerPolicy` (`ALL_OR_NOTHING` by default); the legs must add up to `amount`, and a card charge needs `amount`, `currency`, `orderId`, `card` and the order details (`buyer`, `billingAddress`, at least one basket item; `shippingAddress` for a `PHYSICAL` item); a checkout intent needs the order details too, `buyer.ip` may be left out there. Card data is sent as given and never put in an error message. A checkout answer without a token or form throws `LunixiApiException`.

```java
client.marketplace().createCheckoutIntent(Map.of("amount", "100000", "currency", "TRY", "orderId", orderId),
        List.of(Map.of("subDealerId", "d_1", "amountMinor", "60000"),
                Map.of("subDealerId", "d_2", "amountMinor", "40000")),
        MarketplaceValues.MultiSellerPolicy.ALL_OR_NOTHING, persistedKey);
```

The dealer, commission, payout and audit routes (`/api/v1/marketplace/*`, access token only) are `createDealer`, `bulkCreateDealers`, `listDealers`, `getDealer`, `updateDealerStatus`, `onboardingToken` (`MarketplaceValues.onboardingUrl(link)`), `dealerApplication`, `submitDealerApplication`, `setDealerTerms`, `signDealerContract`, `activateDealer`, `recordDealerKycResult`, `payoutLedger`, `transactions`, `commissionRules`, `upsertCommissionRule`, `previewCommissionRule`, `resolveCommission`, `createPayout`, `markPayoutPaid`, `bulkMarkPayoutsPaid`, `auditLog` and `verifyAuditLog`. Lists return a `RoutePage`.

## Fraud and errors

Use `client.fraud().evaluate(EvaluateRequest.create()...)` to screen your own events; read `client.fraud().decisions().latestForPayment(paymentId)` for an existing Lunixi payment. `events().recordBatch(events)` accepts up to 500 events; inspect per-item failures even on HTTP 200. Cursors are opaque. See [Fraud documentation](https://docs.lunixi.com/fraud/overview).

Branch on typed errors and `code()`, never localized message text. Envelope `status` is `success`, `failure` or `partial`; a 2xx failure envelope still throws. Reads and writes carrying stable idempotency keys may retry within configuration. Financial mutations require a persisted 16–128 ASCII-character key; never create another key after an uncertain response. Retain exact request bytes and reconcile settlement first.

## Build, verify and distribute

```sh
gradle --no-daemon -I tools/verification.init.gradle clean test spotbugsMain resolvedAuditDependencies centralBundle -PlunixiUnsigned
python3 tools/check-artifacts.py
python3 tools/audit-dependencies.py
python3 tools/check-secrets.py
```

The current source suite has **109 passing tests** covering crypto/canonical ordering, strict webhook proof, exact money, persistent reservation/replay, rollback, 23-hour create fencing, context isolation, nested public immutability, malformed alias boundaries and six fresh-JVM byte-identical retries. Tests use synthetic external transport and do not charge a merchant. JDK 17 compatibility is checked by actual execution and class-file version61 inspection.

SpotBugs uses method-specific reviewed filters for read-only defensive-copy getters and the intentionally shared token-store SPI, with no blanket exclusions. OSV audits resolved test dependencies; runtime dependency/POM checks enforce the zero-dependency claim. The full clean source scan retains default Gitleaks rules, excludes only exact reviewed synthetic fixtures and proves an added credential is rejected. Inspect [verification notes](docs/verification.md).

Before upgrading from 0.x, follow [the money-string migration](MIGRATION-1.0.md).

### Card rewards

See [Card rewards](docs/card-rewards.md) for signed balance queries, approved reward selections on direct or split payments, and allocation reporting.
