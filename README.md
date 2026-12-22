# Cloud Box

A Java and Spring Boot project for practicing backend engineering through a simulated cloud infrastructure management API.

## Technology Stack

- Java 27
- Spring Boot 4.1.2 (Web, Data JPA, Validation)
- Maven
- MySQL with Flyway Migrations
- Lombok
- JUnit 5, Mockito and Testcontainers for tests

## Prerequisites
- JDK 27
- Mysql instance (the config default expects localhost:3306)
- Docker, to run the integrations tests or the Testcontainers dev app

Maven does not need to be installed. Use the bundled wrapper (./mvnw or mvnw.cmd)

## Getting started

### Build
`./mvn clean package`

### Run against a local Mysql
`.mvnw spring-boot:run`

The service starts on [http://localhost:8888/api](http://localhost:8888/api).

The schema `cloud_box_service` is created automatically if it does not exist.

### Run with Testcontainers (no local database needed)
Run CloudBoxApplicationTests from your IDE (under `src/test/java`). It starts the application with MySQL 8.4 and RabbitMQ containers wired in automatically.

### Testing
`./mvnw test`

Surefire runs classes ending in `Test` or `Tests`. 

Unit tests cover the service, the mappers, the repository, and the controllers, using object mothers in `src/test/.../objectmother` for test data.

Test that load the full Spring context need Docker running for Testcontainers

Controller tests (`@WebMvcTest`) cover the permission rules by sending the `X-Test-User` header. They need `AuthenticationFilter`, `TestUserRegistry` and `PrincipalResolverConfig` imported, because the web slice does not register `@AuthenticationPrincipal` support on its own. The controller does not filter data itself, so which VMs come back for a customer is covered by the service and repository tests, not the controller tests.

These are the rules and errors:

| User | Requested customer ID | Result |
| --- | --- | --- |
| Customer 100 | `null` | `100` |
| Customer 100 | `100` | `100` |
| Customer 100 | `200` | `403` |
| Admin | `null` | `null` (no filter) |
| Admin | `200` | `200` |
| Unauthenticated | Any | `403` |

## Configuration
All settings live in `src/main/resources/application.yaml`.

## Project Scope

Cloud Box provides a REST API to manage virtual machines, including:

- VM creation, retrieval, update and deletion
- VM provisioning
- VM start and stop operations
- Lifecycle state validation

## VM Lifecycle

Supported statuses:

- `PROVISIONING`
- `RUNNING`
- `STOPPED`

### Lifecycle Rules

| Current status | Operation | Expected result |
|---|---|---|
| STOPPED | Start | RUNNING |
| RUNNING | Start | RUNNING |
| RUNNING | Stop | STOPPED |
| STOPPED | Stop | STOPPED |
| STOPPED | Provision | PROVISIONING |
| PROVISIONING | Start | HTTP 409 |
| PROVISIONING | Stop | HTTP 409 |

Repeated start and stop requests are treated as successful when the VM is already in the requested state.

## API Endpoints

Document the CRUD and lifecycle endpoints here, including example request and response bodies.

| Method | Path | Description |
| --- | --- | --- |
| `POST` | `/api/vms` | Create one virtual machine (body is a JSON). Returns `201`. |
| `GET` | `/api/vms` | List virtual machines for the authenticated customer. Requires the `X-Test-User` header and a matching `customerId` query param. Returns paginated response|
| `GET` | `/api/vms/{id}` | Get one virtual machine. |
| `PUT` | `/api/vms/{id}` | Update a virtual machine. |
| `DELETE` | `/api/vms/{id}` | Delete a virtual machine. |
| `POST` | `/api/vms/{id}/start` | Start a virtual machine. |
| `POST` | `/api/vms/{id}/stop` | Stop a virtual machine. |
| `POST` | `/api/vms/{id}/provisioned` | Provision a virtual machine (change its status from PROVISIONING to STOPPED). |
| `GET` | `/api/customers/customerId/vms` | List all virtual machines from the customer. Returns paginated response |

## Example: Create a virtual machine
```
curl -X POST [http://localhost:3437/api/vms](http://localhost:8888/api/vms) -H "Content-Type: application/json" 
-d '{"name": "vm-5", "customerId": "5", "cpuCores": "8", "memoryGb": "1000"}'
```
Required fields on create: `name`, `customerId`, `cpuCores`, `memoryGb`

## Authentication and Permissions

Access to virtual machines is scoped per customer. A caller can only list the VMs that belong to their own customer id.

## Vm Lifecycle event
We will persist any event related to transition of a virtual machine. This event will be saved in the table `vm_audit_event` with the performed action, the date and time, and the old and new value. The data can be grouped by the correlation id if multiple evets happens.

## Asynchronous VM Provisioning (Transactional Outbox)

Creating a VM saves it as `PROVISIONING`. Provisioning then happens asynchronously through RabbitMQ, and the VM moves to `STOPPED` when it completes.

### Flow

1. `POST /api/vms` saves the VM and an `outbox_event` row in one database transaction.
2. `OutboxPublisher` reads pending events and publishes them to RabbitMQ.
3. After the broker confirms a message, the publisher sets `published_at`.
4. `VmProvisioningListener` consumes the message and simulates provisioning (5 seconds).
5. `VmService.markProvisioned` records the event in `processed_event`, updates the VM and writes an audit event.

### Tables

| Table | Purpose |
|---|---|
| `outbox_event` | Messages to publish, with `retry_count`, `created_at` and `published_at` |
| `processed_event` | Events already handled by the consumer (`event_id` is unique) |

### Publishing and retries

- The publisher runs 5 seconds after its previous run finishes, taking up to 50 events, oldest first.
- A publication fails if sending throws, the broker does not confirm within 5 seconds, rejects the message, or returns it as unroutable.
- Each failure increments `retry_count`. After 10 failures the event is no longer picked up.

Required configuration (plus `@EnableScheduling` on the application class):

### Delivery guarantees

The outbox does **not** provide exactly-once delivery, because MySQL and RabbitMQ cannot commit together. For example, the application can crash after the broker accepts a message but before `published_at` is saved, so the message is sent again.

The consumer is therefore idempotent: the unique `event_id` in `processed_event` is inserted in the same transaction as the VM update. This prevents applying the database change twice, but two concurrent consumers can both run the provisioning step.

### Monitoring

`GET /api/outbox/metrics` (admin role required) returns:

```json
{
  "pendingEvents": 2,
  "failedAttempts": 7,
  "oldestPendingAgeSeconds": 45
}
```

| Field | Meaning |
|---|---|
| `pendingEvents` | Unpublished events, including exhausted ones |
| `failedAttempts` | Sum of `retry_count` across all rows |
| `oldestPendingAgeSeconds` | Age of the oldest unpublished event, or 0 if there is none |

The same values are logged every 60 seconds.

### Known limitations

- The publisher assumes a single application instance.
- Retries use no backoff, and exhausted events need manual action.
- No dead-letter queue is described for messages the consumer repeatedly fails to process.
- The listener treats every `DataIntegrityViolationException` as a duplicate, which can hide other errors.

### Test authentication (temporary)

Real authentication is not implemented yet. For development and tests, the caller is identified by the `X-Test-User` request header, which `AuthenticationFilter` resolves through `TestUserRegistry`:

| `X-Test-User` | Customer id | Role |
| --- | --- | --- |
| `customer100` | 100 | `ROLE_CUSTOMER` |
| `customer200` | 200 | `ROLE_CUSTOMER` |
 | `admin`      | null| `ROLE_ADMIN` | 

> **Warning:** this header-based login is a stand-in and must be replaced (for example with JWT or OAuth2) and removed before any real deployment. Anyone who can send the header can impersonate a customer.

The resolved user is injected into controllers with `@AuthenticationPrincipal AuthenticatedCustomer`.

### Permission rules for `GET /api/vms`

| Request | Result |
| --- | --- |
| `customerId` matches the authenticated customer | `200`, VMs for that customer only |
| `customerId` belongs to another customer | `403` |
| `customerId` missing | `403` |
| No `X-Test-User` header, or unknown user | `403`|

The controller checks permissions before calling the service, so a rejected request never reaches the service layer.

Example to get vms with authorization:
```
curl "http://localhost:8888/api/vms?customerId=100" -H "X-Test-User: customer100"
```

#### Sql Indexes
Added indexes for customer_id and created_at, status and created_at, and created_at this improved the cost from 10.7 to 4.4

## Error Responses

| Status | When | Body |
| --- | --- | --- |
| `400` | Validation failure | `{ "message": "...", "errors": { "field": "reason" } }` |
| `404` | Server not found | `{ "errorCode": 404, "error": "NOT_FOUND", "message": "..." }` |
| `409` | Duplicate server name | `{ "errorCode": 409, "error": "CONFLICT", "message": "..." }` |
| `500` | Anything unexpected | `{ "errorCode": 500, "error": "Internal Error", "message": "..." }` |
| `409` | Invalid Status Transition Exception | `{"detail": "VM 653811686066: cannot change status from PROVISIONING to RUNNING", "instance": "/api/vms/653811686066/start", "status": 409, "title": "Conflict", "vmId": 653811686066, "from": "PROVISIONING", "to": "RUNNING"}` |
| `403` | Customer is not allowed to access the requested resource | `{ "errorCode": 403, "error": "FORBIDDEN", "message": "You are not authorized to access this virtual machine." }` |

## Project Structure
```
src/mainjava/com/dgb/cloudbox/
├── CloudBoxApplication.java
├── controller/
│   ├── CustomerVmController.java
│   └── VmController.java
├── dto/
│   ├── ErrorResponse.java
│   ├── VirtualMachineMapper.java
│   ├── VmRequest.java
│   └── VmResponse.java
├── entity/
│   ├── VirtualMachine.java
│   └── VmStatus.java
├── exception/
│   ├── GlobalExceptionHandler.java
│   ├── InvalidStatusTransitionException.java
│   └── ResourceNotFoundException.java
├── repository/
│   └── VmRepository.java
├── service/
│   └── VmService.java
└── util/
    └── VmPageRequests.java

```

## Future Improvements

- Authentication and authorization
- Concurrent lifecycle operation handling
- Asynchronous provisioning
- Replace header-based test authentication with real authentication (JWT / OAuth2)
- Apply the same customer permission checks to the other `/api/vms/{id}` endpoints
- Add actor to VmAuditEvent creation when implement Authorization

## Project status
Work in progress