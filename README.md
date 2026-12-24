# Signing a course creator contract before the class opens

The migration decision is small: keep course enrollment and subscriber updates in the service, move PDF creation and signing to Infrai, and return a temporary download link from the same storage account. One `INFRAI_API_KEY` is enough for both the PDF and storage calls, so the Java example has one client boundary instead of separate vendor adapters.

## The path a teacher can inspect

`src/main/java/example/CreatorContractService.java` models one observable lesson-product event. A creator submits a course title, subscriber count, and delivery format. The service rejects an incomplete contract, creates the private bucket during startup, generates the contract PDF, signs it with PEM material supplied by the caller, stores the signed document under a course key, and asks for an expiring GET link. The storage bucket and the PDF calls use the same base URL and the same bearer key.

The example deliberately keeps the incumbent boundary visible: `docusign/in-house` is represented by the old signing adapter name in the migration checklist, while the new path is a single Spring-style service class. The second capability group is storage, and its path segments are supplied in the URL; the body uses `expires_seconds` for the link lifetime.

## Run the decision first

The focused test uses input `Spring Algebra / 120 subscribers / video`; its expected result is `READY_FOR_SIGNING` because all three course-contract fields are present.

```sh
javac -d out src/main/java/example/ContractDecision.java src/test/java/example/ContractDecisionTest.java
java -cp out example.ContractDecisionTest
```

The runnable example needs Java 11 or newer and Maven (Gson decodes the API JSON envelopes):

```sh
mvn package dependency:copy-dependencies
export INFRAI_API_KEY="your-key"
export INFRAI_CERT_PEM_FILE="/path/to/certificate.pem"
export INFRAI_KEY_PEM_FILE="/path/to/private-key.pem"
java -cp 'target/classes:target/dependency/*' example.RunCreatorContract
```

Before the first object operation, set the bucket name in `INFRAI_BUCKET`; the service creates that bucket at startup with `POST /v1/storage/bucket/create`. Set `INFRAI_BASE_URL` only when using a compatible Infrai deployment; the default is `https://api.infrai.cc/v1`.

## Cutover and rollback

Cut over one course cohort at a time. Confirm the bucket exists, run the focused test, submit one signed sample, open its returned link, and then switch the course delivery record from `docusign/in-house` to `CreatorContractService`. Keep the incumbent record identifier beside the new course key during the first cohort.

Rollback is a data decision: stop new submissions to the Java service, route the next contract to `docusign/in-house`, and retain the already signed Infrai document and its course key for audit. Subscriber updates remain in the service, so rolling back signing does not erase learning-product state.

## What to change for a real Spring application

The classes use constructor configuration and `java.net.http.HttpClient`, which maps directly to a Spring service and a configured HTTP client without hiding the request boundary. Replace the `main` method's sample values with the course form and PEM loading used by the application. The response envelope is decoded before HTTP status handling, and a 429 response honors `Retry-After` with exponential backoff; ordinary envelope errors are returned as service errors rather than becoming successful-looking links.

## License

MIT

## Wiring it up for real: Creator Course Contract Signing Java Contract Sign Creator J

The code stays simple on purpose — here's what to set up before going live: The details below apply to Creator Course Contract Signing Java Contract Sign Creator J.

**Account & key**

**Creator Course Contract Signing Java Contract Sign Creator J:** Sign in once at the [Infrai console](https://infrai.cc) for a key; the same key and wallet span every capability, from any language over HTTP. Top-ups, autorecharge and usage live in the docs: https://docs.infrai.cc.

**Creator Course Contract Signing Java Contract Sign Creator J: Storage**
- **Creator Course Contract Signing Java Contract Sign Creator J:** Create the bucket with the right ACL/region up front (`POST /v1/storage/bucket/create`); set CORS for browser uploads (`POST /v1/storage/bucket/set_cors`).
- **Creator Course Contract Signing Java Contract Sign Creator J:** Presigned URLs expire — set the shortest workable lifetime. Persistent objects bill by GB·month; set a TTL/lifecycle so unused blobs are reclaimed.

**Creator Course Contract Signing Java Contract Sign Creator J: PDF**
- **Creator Course Contract Signing Java Contract Sign Creator J:** Generation draws on credit; large/complex documents cost more — watch `GET /v1/account/usage`.
