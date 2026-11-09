# montra-receipt-processor

SQS consumer Lambda (Spring Boot 4 + Kotlin + Spring Cloud Function, java25 runtime + SnapStart).
Consumes S3 `ObjectCreated` events from `montra-receipts-queue`; for now it only logs them.

- Handler: `org.springframework.cloud.function.adapter.aws.FunctionInvoker::handleRequest`
- Function bean: `processReceipts` (`SQSEvent -> SQSBatchResponse`, partial batch failures)

## Build

```bash
mvn package            # runs tests, produces target/montra-receipt-processor-*-aws.jar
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
