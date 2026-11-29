# CyberWatch

### Cloud-Native Security Monitoring Platform

CyberWatch is a cybersecurity monitoring application built with **Spring Boot, React, Docker, Kubernetes and Istio**.

The project demonstrates the design, deployment and security of a distributed application using microservices, REST APIs, persistent storage and container orchestration.

## Features

- Security event creation and management.
- Rule-based detection of failed login attempts.
- Interactive monitoring dashboard.
- Persistent PostgreSQL storage.
- Kubernetes-based microservices deployment.
- Secure inter-service communication with Istio and mTLS.

## Architecture

### Application routing

Traefik acts as the application's entry point and routes incoming HTTP requests to the appropriate component.

```mermaid
flowchart TD
    Browser["User / Browser"] --> Gateway["Traefik Gateway"]
    Gateway -->|"/"| Frontend["React / Nginx"]
    Gateway -->|"/events"| Events["Events Service"]
    Gateway -->|"/alerts"| Detection["Detection Service"]
    Gateway -->|"/notifications"| Notification["Notification Service"]
    Notification -->|"polls /alerts"| Detection
```

Each route represents a separate request. Traefik forwards the request to its corresponding destination rather than broadcasting it to all services.

| Component | Responsibility |
|---|---|
| Frontend | Displays security events and alerts |
| Events Service | Manages events and communicates with PostgreSQL |
| Detection Service | Retrieves events and identifies failed login attempts |
| Notification Service | Polls detected alerts, stores one notification per alert and forwards it (logs or webhook) |
| Traefik | Routes incoming HTTP requests |
| PostgreSQL | Provides persistent data storage |

### Secure microservice communication

Istio injects an Envoy sidecar proxy into each backend Pod.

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

When Detection Service receives an alert request, it retrieves security events from Events Service. The communication between their Envoy proxies is encrypted and mutually authenticated using mTLS.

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

Traefik remains responsible for incoming HTTP traffic, while Istio manages secure communication between the backend microservices.

## Technology Stack

| Category | Technologies |
|---|---|
| Frontend | React, Vite, Nginx |
| Backend | Java 21, Spring Boot, REST APIs |
| Database | PostgreSQL 17 |
| Containerization | Docker, Docker Hub |
| Orchestration | Kubernetes, Minikube |
| API Gateway | Traefik |
| Service Mesh | Istio 1.32.0, Envoy |
| Package Management | Helm |
| Security | mTLS, RBAC, NetworkPolicy, Secrets, SecurityContext |
| Vulnerability Scanning | Docker Scout |

## Project Structure

```text
cyberwatch-cloud-native/
├── events-service/       # Event management microservice
├── detection-service/    # Alert detection microservice
├── notification-service/ # Alert notification microservice
├── frontend/             # React application
├── k8s/                  # Kubernetes manifests
└── README.md
```

## Getting Started

**Prerequisites:** Git, Docker Desktop, Minikube and Helm.

The following instructions are intended for a fresh local Minikube cluster.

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

### 5. Configure PostgreSQL and deploy

Replace `your-password` with a password for your local environment.

```powershell
minikube kubectl -- create secret generic postgres-secret --from-literal=POSTGRES_PASSWORD="your-password"
minikube kubectl -- apply -f k8s/
minikube kubectl -- get pods
```

Expected Pod readiness after startup:

| Component | Ready |
|---|---|
| Events Service | 2/2 |
| Detection Service | 2/2 |
| Notification Service | 2/2 |
| Frontend | 1/1 |
| PostgreSQL | 1/1 |

The backend Pods contain both the Spring Boot application and its Envoy sidecar proxy.

### 6. Access the application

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
| GET | `/notifications` | Retrieve sent notifications |

Example event:

```json
{
  "type": "LOGIN_FAILED",
  "severity": "HIGH"
}
```

## Infrastructure Security

CyberWatch implements several security mechanisms:

| Security mechanism | Implementation |
|---|---|
| RBAC | Read-only Pod permissions for a dedicated auditor |
| NetworkPolicy | Restricts incoming PostgreSQL connections to Events Service |
| Kubernetes Secrets | Database password stored outside the source code |
| SecurityContext | Non-root execution and restricted container privileges |
| ServiceAccounts | Automatic API token mounting disabled for application workloads |
| Istio | Service mesh for backend communication |
| mTLS | Encryption and mutual authentication between Envoy proxies |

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

The updated image achieved a **33.3% reduction in detected vulnerabilities**, with no remaining critical vulnerabilities detected by the scan.

## Scope and Limitations

CyberWatch is a functional cloud-native prototype deployed locally on Minikube.

External HTTPS, strict mTLS enforcement, application-level authentication and advanced detection rules remain potential improvements.

