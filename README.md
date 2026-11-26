# 🛡️ CyberWatch
### Cloud-Native Security Monitoring Platform

A cybersecurity monitoring application built with **Spring Boot, React, Docker, Kubernetes and Istio**.

CyberWatch allows users to record security events, detect failed login attempts and visualize security alerts through a web dashboard, while implementing cloud-native security mechanisms.

## ✨ Features

- **Security Events** — Create and store security events.
- **Threat Detection** — Automatically identify failed login attempts.
- **Dashboard** — Visualize events and alerts through a React interface.
- **Persistent Storage** — Store events in PostgreSQL.
- **Cloud-Native Architecture** — Deploy independent microservices on Kubernetes.
- **Secure Communication** — Encrypt inter-service communication using Istio and mTLS.

## 🏗️ Architecture

```mermaid
flowchart TD
    User["User / Browser"] --> Traefik["Traefik Gateway"]

    Traefik -->|"/"| React["React Frontend"]
    Traefik -->|"/events"| EventsProxy
    Traefik -->|"/alerts"| DetectionProxy

    subgraph Mesh["Istio Service Mesh"]
        subgraph DetectionPod["Detection Pod"]
            Detection["Detection Service"]
            DetectionProxy["Envoy Proxy"]
            Detection <--> DetectionProxy
        end

        subgraph EventsPod["Events Pod"]
            Events["Events Service"]
            EventsProxy["Envoy Proxy"]
            EventsProxy <--> Events
        end

        DetectionProxy <-->|"mTLS"| EventsProxy
    end

    EventsProxy --> PostgreSQL[("PostgreSQL + PVC")]
    Istiod["Istiod"] -.-> DetectionProxy
    Istiod -.-> EventsProxy
```

Traefik manages incoming HTTP requests, while Istio secures communication between the two backend microservices through Envoy sidecar proxies.

## 🛠️ Tech Stack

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

## 🚀 Getting Started

**Prerequisites:** Git, Docker Desktop, Minikube and Helm.

The following instructions are intended for a fresh local Minikube cluster.

### 1. Clone the repository and start Kubernetes

```powershell
git clone https://github.com/sislem404/cyberwatch-cloud-native.git
cd cyberwatch-cloud-native
minikube start --driver=docker
```

### 2. Install Traefik

```powershell
helm repo add traefik https://traefik.github.io/charts
helm repo update
helm install traefik traefik/traefik --namespace traefik --create-namespace --wait
```

### 3. Install Istio

```powershell
helm repo add istio https://blob.istio.io/istio-release/charts
helm repo update
helm install istio-base istio/base --version 1.32.0 -n istio-system --set defaultRevision=default --create-namespace
helm install istiod istio/istiod --version 1.32.0 -n istio-system --wait
```

Envoy proxies are automatically injected into the Events and Detection Pods through their Kubernetes Deployment configurations.

Traefik remains the application's entry point.

### 4. Configure PostgreSQL and deploy

Replace `your-password` with a password for your local environment.

```powershell
minikube kubectl -- create secret generic postgres-secret --from-literal=POSTGRES_PASSWORD="your-password"
minikube kubectl -- apply -f k8s/
minikube kubectl -- get pods
```

Expected Pod readiness:

| Component | Ready |
|---|---|
| Events Service | 2/2 |
| Detection Service | 2/2 |
| Frontend | 1/1 |
| PostgreSQL | 1/1 |

### 5. Access the application

```powershell
minikube kubectl -- port-forward service/traefik 8088:80 -n traefik
```

**Dashboard:** http://localhost:8088

Keep the port-forward terminal running while using the application.

## 🔌 REST API

| Method | Endpoint | Description |
|---|---|---|
| GET | `/events` | List security events |
| POST | `/events` | Create a security event |
| GET | `/alerts` | Retrieve detected alerts |

## 🔐 Security

CyberWatch implements multiple infrastructure security mechanisms:

- **RBAC** — Read-only permissions for a dedicated auditor ServiceAccount.
- **NetworkPolicy** — Restricts incoming database connections to the Events Service Pods.
- **Secrets** — Stores database credentials outside the source code.
- **SecurityContext** — Runs application containers with restricted privileges.
- **ServiceAccounts** — Disables automatic Kubernetes API token mounting for application workloads.
- **Istio and Envoy** — Manage secure communication between backend microservices.
- **mTLS** — Encrypts and mutually authenticates inter-service communication using certificates.

### mTLS Verification

After creating a security event and accessing `/alerts`, verify the communication security policy:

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

This confirms that a successful request between Detection Service and Events Service was protected by mTLS.

The current deployment uses automatic mTLS rather than strict enforcement. Both microservices share the same Kubernetes ServiceAccount identity.

### Docker Image Security

The frontend image was analyzed using Docker Scout. System packages were upgraded to reduce known vulnerabilities.

| Severity | Before (v2) | After (v4) |
|---|---:|---:|
| Critical | 1 | 0 |
| High | 6 | 2 |
| Medium | 6 | 5 |
| Low | 5 | 5 |
| **Total** | **18** | **12** |

**Results:** 33.3% reduction in detected vulnerabilities and elimination of the detected critical vulnerability.

## 📌 Project Status

- [x] Microservices deployed on Kubernetes
- [x] Traefik API Gateway
- [x] Persistent PostgreSQL storage
- [x] Kubernetes security controls
- [x] Docker image vulnerability analysis
- [x] Istio Service Mesh
- [x] Inter-service mTLS verification

The application is a local cloud-native prototype. External HTTPS, strict mTLS enforcement and application-level authentication remain potential improvements.

