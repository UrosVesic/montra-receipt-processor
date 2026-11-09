# montra-receipt-processor

SQS consumer Lambda (Spring Boot 4 + Kotlin + Spring Cloud Function, java25 runtime + SnapStart).
Consumes S3 `ObjectCreated` events from `montra-receipts-queue`; for now it only logs them.

- Handler: `org.springframework.cloud.function.adapter.aws.FunctionInvoker::handleRequest`
- Function bean: `processReceipts` (`SQSEvent -> SQSBatchResponse`, partial batch failures)

## Build

```bash
mvn clean package            # runs tests, produces target/montra-receipt-processor-*-aws.jar
```

## Deploy (manual)

```bash
VERSION=$(aws lambda update-function-code \
  --function-name montra-receipt-processor \
  --zip-file fileb://$(ls target/*-aws.jar) \
  --publish --query Version --output text)
aws lambda wait function-updated --function-name montra-receipt-processor
aws lambda update-alias --function-name montra-receipt-processor --name live --function-version "$VERSION"
```

## Database migrations (Flyway CLI)

SQL migrations live in `db/migration` (`V<n>__<description>.sql`), config in `flyway.toml`
(schema `montra`). Connection comes from `FLYWAY_URL` / `FLYWAY_USER` / `FLYWAY_PASSWORD`;
use the Supabase **session** pooler (port 5432), not the transaction pooler.

```bash
flyway info
flyway migrate
```
