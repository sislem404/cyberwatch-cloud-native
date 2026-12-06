# CyberWatch

### Cloud-Native Security Monitoring Platform

CyberWatch is a cybersecurity monitoring application built with **Spring Boot, React, Docker, Kubernetes, Istio and Apache Kafka**.

The project demonstrates the design, deployment and security of a distributed application through microservices, REST APIs, asynchronous event-driven communication, persistent storage and container orchestration.

## Features

- Security event creation and retrieval.
- Rule-based detection of failed login attempts.
- Interactive dashboard displaying events, alerts and notifications.
- Asynchronous alert publication and consumption through Apache Kafka.
- Persistent PostgreSQL storage.
- Duplicate notification prevention.
- Recovery of pending alerts after a notification service outage.
- Kubernetes-based microservices deployment.
- Secure REST communication with Istio and mTLS.

## Architecture

### Application routing and hybrid communication

Traefik acts as the application's HTTP entry point. The backend combines synchronous REST communication with asynchronous event-driven communication through Kafka.

```mermaid
flowchart TD
    Browser["User / Browser"] --> Gateway["Traefik Gateway"]
    Gateway -->|"/"| Frontend["React / Nginx"]
    Gateway -->|"/events"| Events["Events Service"]
    Gateway -->|"/alerts"| Detection["Detection Service"]
    Gateway -->|"/notifications"| Notification["Notification Service"]
    Detection -->|"GET /events - REST / mTLS"| Events
    Detection -->|"Publish alert"| Kafka["Apache Kafka - alerts topic"]
    Kafka -->|"Consume alert"| Notification
    Events --> Database[("PostgreSQL")]
    Notification --> Database
    Notification --> Output["Logs / Optional webhook"]
```

Each incoming HTTP route represents a separate request. Traefik forwards it to its corresponding destination rather than broadcasting it to all services.

Kafka is an internal component and is not exposed through Traefik (Kafka --> "Consume alert" Notification )

| Component | Responsibility |
|---|---|
| Frontend | Displays security events, alerts and notifications |
| Events Service | Manages security events and stores them in PostgreSQL |
| Detection Service | Retrieves events, identifies failed login attempts and publishes alerts to Kafka |
| Apache Kafka | Retains alert messages and decouples producers from consumers |
| Notification Service | Consumes Kafka alerts, stores notifications and delivers them through logs or an optional webhook |
| Traefik | Routes incoming HTTP requests |
| PostgreSQL | Provides persistent storage for events and notifications in separate tables |

### Event-driven alert processing

Detection Service runs a scheduled detection task every 10 seconds using a fixed delay.

It retrieves events from Events Service through REST, identifies failed login attempts and publishes newly detected alerts to the `alerts` topic.

Notification Service subscribes to this topic using the `notification-group` consumer group. It no longer polls Detection Service through REST.

```mermaid
sequenceDiagram
    participant D as Detection Service
    participant E as Events Service
    participant K as Kafka
    participant N as Notification Service
    participant P as PostgreSQL

    loop Scheduled detection (10-second fixed delay)
        D->>E: GET /events (REST / mTLS)
        E->>P: Read security events
        P-->>E: Events
        E-->>D: Events (JSON)
        Note over D: Detect failed login attempts
        D->>K: Publish newly detected alert
    end

    N->>K: Poll alerts as notification-group
    K-->>N: Alert message
    N->>P: Check event ID and save notification if new
    Note over N: Deliver through logs or optional webhook
    N->>P: Mark notification delivered on success
    N->>K: Commit consumer offset through Spring Kafka
```

The existing `GET /alerts` endpoint remains available for the dashboard. Frontend refresh requests are independent of the internal Kafka processing flow.

### Kafka configuration

| Configuration | Value |
|---|---|
| Broker image | Apache Kafka 4.1.2 |
| Deployment | Kubernetes StatefulSet |
| Broker replicas | 1 |
| Metadata management | KRaft (without ZooKeeper) |
| Internal broker address | `kafka:9092` |
| Topic | `alerts` |
| Partitions | 1 |
| Replication factor | 1 |
| Consumer group | `notification-group` |
| Offset reset policy | `earliest` |
| Persistent storage | 2 GiB PersistentVolumeClaim |
| Serialization | JSON payload, string key and value |

Example Kafka message:

```json
{
  "eventId": 12,
  "message": "Connexion échouée détectée"
}
```

Detection Service tracks published event IDs in memory. Restarting it can cause previous alerts to be published again.

Notification Service checks the event ID against its database, where a unique constraint prevents duplicate notification records.

This provides application-level deduplication rather than an exactly-once delivery guarantee.

### Secure microservice communication

Istio injects an Envoy sidecar proxy into each Spring Boot backend Pod.

```mermaid
flowchart LR
    subgraph Detection["Detection Pod"]
        D["Detection Service"]
        DP["Envoy"]
        D <--> DP
    end

    subgraph Events["Events Pod"]
        EP["Envoy"]
        E["Events Service"]
        EP <--> E
    end

    DP <-->|"mTLS"| EP
```

When Detection Service retrieves security events, its REST requests pass through the Envoy proxies.

Communication between these proxies is encrypted and mutually authenticated using mTLS.

```mermaid
sequenceDiagram
    participant D as Detection
    participant DP as Envoy Detection
    participant EP as Envoy Events
    participant E as Events

    D->>DP: GET /events
    DP->>EP: Encrypted request (mTLS)
    EP->>E: GET /events
    Note over E: Retrieve events from PostgreSQL
    E-->>EP: Events (JSON)
    EP-->>DP: Encrypted response (mTLS)
    DP-->>D: Events (JSON)
    Note over D: Detect failed login attempts
```

Istiod manages proxy configuration and certificates. It does not process application requests directly.

Traefik remains responsible for incoming HTTP traffic, while Istio manages backend communication.

Kafka runs outside the Istio mesh and uses internal plaintext TCP communication. The demonstrated mTLS protection applies to the Detection-to-Events REST path.

## Technology Stack

| Category | Technologies |
|---|---|
| Frontend | React, Vite, Nginx |
| Backend | Java 21, Spring Boot, REST APIs, Spring Kafka |
| Database | PostgreSQL 17 |
| Event Streaming | Apache Kafka 4.1.2, KRaft |
| Containerization | Docker, Docker Hub |
| Orchestration | Kubernetes, Minikube |
| API Gateway | Traefik |
| Service Mesh | Istio 1.32.0, Envoy |
| Package Management | Helm |
| Security | mTLS, RBAC, NetworkPolicy, Secrets, SecurityContext |
| Vulnerability Scanning | Docker Scout |
| Testing | Gradle, JUnit, Spring Boot Test, H2 |

## Project Structure

```text
cyberwatch-cloud-native/
|-- events-service/        # Event management microservice
|-- detection-service/     # Detection, Kafka producer and scheduler
|-- notification-service/  # Kafka consumer and notifications
|-- frontend/              # React application
|-- k8s/                   # Kubernetes manifests
|   |-- kafka-service.yaml
|   |-- kafka-statefulset.yaml
|   |-- detection-deployment.yaml
|   |-- notification-deployment.yaml
|   `-- ...
`-- README.md
```

## Container Images

| Component | Docker Image |
|---|---|
| Events Service | `sofianefianso226/cyberwatch-events:v2` |
| Detection Service | `sofianefianso226/cyberwatch-detection:v2` |
| Notification Service | `sofianefianso226/cyberwatch-notification:v3` |
| Frontend | `sofianefianso226/cyberwatch-frontend:v5` |
| PostgreSQL | `postgres:17` |
| Kafka | `apache/kafka:4.1.2` |

## Getting Started

**Prerequisites:** Git, Docker Desktop, Minikube and Helm.

Use a Minikube cluster with sufficient CPU, memory and storage for the application, Kafka, PostgreSQL and Istio.

The following instructions are intended for a fresh local Minikube cluster and a repository version containing the Kafka integration.

### 1. Clone the repository

```powershell
git clone https://github.com/sislem404/cyberwatch-cloud-native.git
cd cyberwatch-cloud-native
```

### 2. Start Kubernetes

```powershell
minikube start --driver=docker
```

### 3. Install Traefik

```powershell
helm repo add traefik https://traefik.github.io/charts
helm repo update
helm install traefik traefik/traefik --namespace traefik --create-namespace
```

### 4. Install Istio

```powershell
helm repo add istio https://blob.istio.io/istio-release/charts
helm repo update
helm install istio-base istio/base --version 1.32.0 -n istio-system --set defaultRevision=default --create-namespace
helm install istiod istio/istiod --version 1.32.0 -n istio-system --wait
```

Envoy proxies are automatically injected into the backend Pods through their Deployment configurations.

### 5. Deploy Kafka

```powershell
minikube kubectl -- apply -f k8s/kafka-service.yaml
minikube kubectl -- apply -f k8s/kafka-statefulset.yaml
minikube kubectl -- rollout status statefulset/kafka
```

Create the alert topic:

```powershell
minikube kubectl -- exec kafka-0 -- /opt/kafka/bin/kafka-topics.sh --create --if-not-exists --topic alerts --bootstrap-server kafka:9092 --partitions 1 --replication-factor 1
```

If Kafka is still initializing, retry the topic command once the broker accepts connections.

Verify the topic configuration:

```powershell
minikube kubectl -- exec kafka-0 -- /opt/kafka/bin/kafka-topics.sh --describe --topic alerts --bootstrap-server kafka:9092
```

### 6. Configure PostgreSQL and deploy the application

Replace `your-password` with a password for your local environment.

The password must not be committed to the repository.

```powershell
minikube kubectl -- create secret generic postgres-secret --from-literal=POSTGRES_PASSWORD="your-password"
minikube kubectl -- apply -f k8s/
minikube kubectl -- get pods
```

The optional `notification-webhook` Secret, containing a key named `url`, may be configured for external webhook delivery.

Without it, notifications are delivered through application logs.

Expected Pod readiness after startup:

| Component | Ready |
|---|---|
| Events Service | 2/2 |
| Detection Service | 2/2 |
| Notification Service | 2/2 |
| Frontend | 1/1 |
| PostgreSQL | 1/1 |
| Kafka | 1/1 |

The backend Pods contain both the Spring Boot application and its Envoy sidecar proxy.

PostgreSQL and Kafka use persistent volumes.

### 7. Access the application

```powershell
minikube kubectl -- port-forward service/traefik 8088:80 -n traefik
```

Open the dashboard at **http://localhost:8088**.

Keep the port-forward terminal running while using the application.

## REST API

| Method | Endpoint | Description |
|---|---|---|
| GET | `/events` | Retrieve security events |
| POST | `/events` | Create a security event |
| GET | `/alerts` | Retrieve detected alerts |
| GET | `/notifications` | Retrieve stored notifications |

Example event:

```json
{
  "type": "LOGIN_FAILED",
  "severity": "HIGH"
}
```

## Validation and Testing

### Application Tests

Run the test suites from the repository root using Java 21:

```powershell
cd detection-service
.\gradlew.bat clean test
cd ..\notification-service
.\gradlew.bat clean test
cd ..
```

Both test suites completed successfully during development.

The Notification Service tests use an in-memory H2 database and disable automatic Kafka listener startup to test the consumer logic directly.

The tests verify:

- Notification creation.
- Duplicate notification prevention.
- Rejection of alerts without an event ID.

Actual Kafka communication was tested separately in Minikube.

### End-to-End Validation

Create a `LOGIN_FAILED` event with severity `HIGH` through the dashboard.

The system automatically performs the following operations:

1. Events Service stores the security event.
2. Detection Service retrieves and analyzes events.
3. Detection Service publishes the alert to Kafka.
4. Notification Service consumes the alert.
5. The notification is stored in PostgreSQL.
6. The notification appears in the dashboard.

### Temporal Decoupling Verification

The following experiment demonstrates that Detection Service and Notification Service do not need to be available simultaneously.

```mermaid
sequenceDiagram
    participant D as Detection Service
    participant K as Kafka
    participant N as Notification Service

    Note over N: Service unavailable
    D->>K: Publish alert
    Note over K: Retain pending alert
    Note over K: Consumer lag = 1

    Note over N: Service restarted
    N->>K: Resume from committed offset
    K-->>N: Pending alert
    Note over N: Process notification
    N->>K: Commit offset
    Note over K: Consumer lag = 0
```

Temporarily stop Notification Service:

```powershell
minikube kubectl -- scale deployment/notification-service --replicas=0
minikube kubectl -- get pods
```

Once the notification Pod has disappeared, create a new failed-login event through the dashboard.

Allow the detection scheduler to publish the alert.

Inspect the Kafka consumer group:

```powershell
minikube kubectl -- exec kafka-0 -- /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:9092 --describe --group notification-group
```

Observed result during the outage:

```text
Consumer group 'notification-group' has no active members.

CURRENT-OFFSET    LOG-END-OFFSET    LAG
7                 8                 1
```

Kafka retains the pending alert even though Notification Service is unavailable.

Restart Notification Service:

```powershell
minikube kubectl -- scale deployment/notification-service --replicas=1
minikube kubectl -- rollout status deployment/notification-service
```

Inspect the consumer group again:

```powershell
minikube kubectl -- exec kafka-0 -- /opt/kafka/bin/kafka-consumer-groups.sh --bootstrap-server kafka:9092 --describe --group notification-group
```

Observed result after recovery:

```text
CURRENT-OFFSET    LOG-END-OFFSET    LAG
8                 8                 0
```

The pending notification was automatically recovered and displayed in the dashboard.

### Experimental Results

| Indicator | Before Outage | During Outage | After Restart |
|---|---:|---:|---:|
| Active consumer | Yes | No | Yes |
| Current offset | 7 | 7 | 8 |
| Log-end offset | 7 | 8 | 8 |
| Consumer lag | 0 | 1 | 0 |

The experiment was performed using Notification Service v2, before the final code cleanup and v3 deployment.

The during-outage and after-restart offsets were verified using Kafka's consumer group command. The initial offsets follow from the observed single-message experiment.

The transition from a consumer lag of 1 to 0 demonstrates temporal decoupling and automatic recovery after a temporary consumer outage.

Absolute offsets will differ on other deployments.

## Infrastructure Security

CyberWatch implements several security mechanisms:

| Security Mechanism | Implementation |
|---|---|
| RBAC | Read-only Pod permissions for a dedicated auditor |
| NetworkPolicy | Restricts incoming PostgreSQL connections to Events Service and Notification Service |
| Kubernetes Secrets | Database password and optional webhook URL stored outside the source code |
| SecurityContext | Non-root application containers and restricted container privileges |
| ServiceAccounts | Automatic API token mounting disabled for application workloads |
| Istio | Service mesh for Spring Boot backend communication |
| mTLS | Verified encryption and mutual authentication on the Detection-to-Events REST path |

### mTLS Verification

Generate traffic by requesting the alerts endpoint:

```powershell
Invoke-RestMethod http://localhost:8088/alerts
```

Inspect the destination proxy metrics:

```powershell
minikube kubectl -- exec deployment/events-service -c istio-proxy -- pilot-agent request GET stats/prometheus | Select-String "istio_requests_total" | Select-String "mutual_tls"
```

Observed result:

```text
source_workload="detection-service"
destination_workload="events-service"
response_code="200"
connection_security_policy="mutual_tls"
```

This confirms that successful requests between Detection Service and Events Service were protected by mTLS.

The current implementation uses automatic mTLS rather than strict enforcement. Both microservices share the same Kubernetes ServiceAccount identity.

### Docker Image Security

The frontend image was analyzed using Docker Scout. Available system package updates were applied before rebuilding and redeploying the image.

| Severity | Before (v2) | After (v4) |
|---|---:|---:|
| Critical | 1 | 0 |
| High | 6 | 2 |
| Medium | 6 | 5 |
| Low | 5 | 5 |
| **Total** | **18** | **12** |

The v4 image achieved a **33.3% reduction in detected vulnerabilities**, with no remaining critical vulnerabilities detected by that scan.

These historical scan results do not establish the vulnerability count of the currently deployed v5 image.

## Scope and Limitations

CyberWatch is a functional cloud-native prototype deployed locally on Minikube. It is not a production-ready security monitoring platform.

Current limitations and potential improvements include:

- Kafka uses a single broker, one partition and a replication factor of one.
- Persistent storage does not provide broker high availability.
- Kafka communication uses plaintext TCP without broker-level authentication or TLS.
- Detection still retrieves security events through scheduled REST requests. Only alert delivery to Notification Service is event-driven.
- The detection producer's in-memory deduplication state is lost on restart.
- Exactly-once processing is not guaranteed.
- External webhook delivery has no durable retry mechanism.
- External HTTPS.
- Strict mTLS enforcement.
- Application-level authentication.
- Advanced detection rules.
- Automated CI/CD pipelines.
