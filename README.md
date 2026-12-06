    # Student-Hostel Microservices

A Java 21 / Spring Boot & Spring Cloud microservices application for managing **Students** and **Hostels**, using **Netflix Eureka** for service discovery, **Spring Cloud Gateway** as the API gateway, **PostgreSQL** for per-service persistence, **Bucket4j** for IP rate limiting, and **Apache Kafka** for bidirectional asynchronous event synchronization.

---

## Architecture

```text
                         ┌────────────────────────┐
                         │    Service-Registry    │
                         │  Eureka Server (:8761) │
                         └───────────┬────────────┘
                                     │
Client ──► Gateway-Service (:8083)   │
              ├── /student/** ───────┼──► STUDENT-SERVICE (:8081) ──► PostgreSQL (student)
              │                      │         ▲        │
              │                      │   hostel-events  student-events
              │                      │         │        ▼
              └── /hostel/**  ───────┴──► HOSTEL-SERVICE (:8082)  ──► PostgreSQL (hostel)
                                               │
                                    Apache Kafka (:9092)
                                    Kafka UI     (:8090)
```

---

## Services

| Service | Application Name | Port | Database / Store | Role |
| :--- | :--- | :--- | :--- | :--- |
| `ServiceRegistry` | `Service-Registry` | `8761` | — | Netflix Eureka service registry |
| `gateway` | `Gateway-Service` | `8083` | — | Spring Cloud Gateway reverse proxy |
| `Student` | `STUDENT-SERVICE` | `8081` | PostgreSQL (`student`) | Student CRUD, local `hostel_replica` read model, Kafka producer/consumer |
| `Hostel` | `HOSTEL-SERVICE` | `8082` | PostgreSQL (`hostel`) | Hostel CRUD, Kafka producer/consumer |

---

## Tech Stack

- **Language:** Java 21
- **Frameworks:** Spring Boot (`3.4.1` for `ServiceRegistry`, `Student`, `Hostel`; `3.2.12` for `gateway`), Spring Cloud (`2024.0.0` / `2023.0.0`)
- **Messaging:** Apache Kafka (`apache/kafka:3.9.0` in KRaft mode), Spring Kafka
- **Service Discovery & Routing:** Netflix Eureka, Spring Cloud Gateway, Spring Cloud LoadBalancer
- **Persistence:** Spring Data JPA / Hibernate, PostgreSQL
- **Rate Limiting:** Bucket4j (`8.0.1`) — in-memory per-IP limit of **5 requests/minute** on `Student` and `Hostel` (HTTP `429 Too Many Requests` when exceeded)
- **Utilities:** Lombok, Spring Boot Actuator (`gateway`)

---

## Asynchronous Kafka Event Flow

Instead of synchronous inter-service HTTP calls, `Student` and `Hostel` synchronize state asynchronously over Kafka (`localhost:9092`):

### 1. `Hostel` → `Student` (`hostel-events`)
- **Producer:** `HostelService` publishes `HostelEvent` (`CREATED`, `UPDATED`, `DELETED`) keyed by `studentId` whenever a hostel is created, updated, or deleted.
- **Consumer:** `HostelEventConsumer` (`group-id: student-group`) upserts or deletes the record in `Student`'s local `hostel_replica` PostgreSQL table and keeps `Student.hostelId` in sync.
- **Read Path:** `GET /student` and `GET /student/{studId}` attach hostel details directly from `hostel_replica` with no synchronous call to `HOSTEL-SERVICE`.

### 2. `Student` → `Hostel` (`student-events`)
- **Producer:** `StudentImpl` publishes `StudentEvent` (`CREATED`, `UPDATED`, `DELETED`) keyed by `studentId` on student create, full/partial update, and delete.
- **Consumer:** `StudentEventConsumer` (`group-id: hostel-group`) deletes assigned hostel records when a student is deleted and updates `Hostel.studentId` when a student is created/updated with a valid `hostelId`.

### 3. Topics & Dead-Letter Handling
- **Topics:** `hostel-events`, `student-events`
- **Dead-Letter Topics (DLT):** `hostel-events.DLT`, `student-events.DLT`
- Consumers use `ErrorHandlingDeserializer` + `JsonDeserializer` (type headers disabled across services) and `DefaultErrorHandler` with `FixedBackOff(1000L, 2)` + `DeadLetterPublishingRecoverer`.

---

## Prerequisites

- **Java 21**
- **Docker & Docker Compose** (for Kafka and Kafka UI)
- **PostgreSQL** running on `localhost:5432` with two databases created:
  ```sql
  CREATE DATABASE student;
  CREATE DATABASE hostel;
  ```
  *(Default credentials configured in both services: username `postgres`, password `root`.)*

---

## Getting Started

### 1. Start Kafka & Kafka UI
From the repository root:
```powershell
docker compose up -d
```
- **Kafka broker:** `localhost:9092`
- **Kafka UI:** `http://localhost:8090`

### 2. Run the Microservices
Start the services in the following order (from separate terminals or your IDE):

1. **Service Registry (`:8761`)**
   ```powershell
   .\ServiceRegistry\mvnw.cmd -f .\ServiceRegistry\pom.xml spring-boot:run
   ```
2. **Hostel Service (`:8082`)**
   ```powershell
   .\Hostel\mvnw.cmd -f .\Hostel\pom.xml spring-boot:run
   ```
3. **Student Service (`:8081`)** *(uses the Maven wrapper from `Hostel` or your system Maven/IDE)*
   ```powershell
   .\Hostel\mvnw.cmd -f .\Student\pom.xml spring-boot:run
   ```
4. **API Gateway (`:8083`)**
   ```powershell
   .\gateway\mvnw.cmd -f .\gateway\pom.xml spring-boot:run
   ```

Eureka Dashboard will be available at `http://localhost:8761`.

---

## API Endpoints

All endpoints can be accessed through the **API Gateway** (`http://localhost:8083`) or directly on each service port.

### Student Service (`/student` — `:8081` or via `:8083`)
| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/student` | Create a student (rejects duplicate `studentRollNumber`) |
| `GET` | `/student` | List all students with synced hostel details |
| `GET` | `/student/{studId}` | Get a student by ID with synced hostel details |
| `PUT` | `/student/update/{id}` | Full update of a student |
| `PATCH` | `/student/updatePartial/{id}` | Partial update (`studentname`, `studentrollnumber`, `studentemail`, `studentbooks`, `hostelid`) |
| `DELETE` | `/student/{id}` | Delete a student (cleans up local replica & publishes `DELETED` event) |
| `GET` | `/student/hostel/{hostelId}` | Find students by `hostelId` |

### Hostel Service (`/hostel` — `:8082` or via `:8083`)
| Method | Endpoint | Description |
| :--- | :--- | :--- |
| `POST` | `/hostel` | Create a hostel assignment (rejects duplicate `studentId`) |
| `GET` | `/hostel` | List all hostels |
| `GET` | `/hostel/{id}` | Get a hostel by `hostelID` |
| `GET` | `/hostel/student/{studId}` | List hostels by `studentId` |
| `GET` | `/hostel/hostelByStudent/{id}` | Get `Optional<Hostel>` by `studentId` |
| `PUT` | `/hostel/{id}` | Update hostel details and publish `UPDATED` event |
| `DELETE` | `/hostel/{id}` | Delete a hostel and publish `DELETED` event |

---

## Running Tests

Unit tests for Kafka event production and consumption (using Mockito, no running DB/broker required):

```powershell
# Hostel Kafka sync tests
.\Hostel\mvnw.cmd -f .\Hostel\pom.xml test -Dtest=HostelKafkaSyncTest

# Student Kafka sync tests
.\Hostel\mvnw.cmd -f .\Student\pom.xml test -Dtest=StudentKafkaSyncTest
```

To run full test suites including `@SpringBootTest` context loads, ensure PostgreSQL (`student` & `hostel`) and Kafka (`localhost:9092`) are running first.

---

## Project Structure

```text
Microservice/
├── docker-compose.yml       # Apache Kafka (KRaft) + Kafka UI
├── README.md
├── ServiceRegistry/         # Eureka Server (:8761)
├── gateway/                 # Spring Cloud Gateway (:8083)
├── Student/                 # Student microservice (:8081)
└── Hostel/                  # Hostel microservice (:8082)
```
