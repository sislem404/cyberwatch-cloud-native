# React + Vite

This template provides a minimal setup to get React working in Vite with HMR and some ESLint rules.

Currently, two official plugins are available:

- [@vitejs/plugin-react](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react) uses [Oxc](https://oxc.rs)
- [@vitejs/plugin-react-swc](https://github.com/vitejs/vite-plugin-react/blob/main/packages/plugin-react-swc) uses [SWC](https://swc.rs/)

## React Compiler

The React Compiler is not enabled on this template because of its impact on dev & build performances. To add it, see [this documentation](https://react.dev/learn/react-compiler/installation).

## Expanding the ESLint configuration

If you are developing a production application, we recommend using TypeScript with type-aware lint rules enabled. Check out the [TS template](https://github.com/vitejs/vite/tree/main/packages/create-vite/template-react-ts) for information on how to integrate TypeScript and [`typescript-eslint`](https://typescript-eslint.io) in your project.

# CyberWatch Frontend

React dashboard for **CyberWatch**, built with **Vite** and served in production by **Nginx**.

It displays security events, detected alerts and notifications by calling the CyberWatch microservices through the Traefik gateway.

## Pages

| Page | Description | Data source |
|---|---|---|
| Overview | Statistics: total events, alerts, HIGH severity events, notifications | All services |
| Events | Table of recorded security events | `GET /events` |
| Alerts | Failed login attempts detected by the detection service | `GET /alerts` |
| Notifications | Notifications sent for each detected alert, with date and delivery status | `GET /notifications` |
| New event | Form to create a test event | `POST /events` |

### Notifications page

- Lists the notifications created by **Notification Service**, newest first.
- Each notification shows the alert message, the related event ID, the creation date and its status (`ENVOYÉE` if delivered, `EN ÉCHEC` if the webhook failed).
- The list refreshes **automatically every 10 seconds**, because Notification Service creates notifications in the background (it polls Detection Service every 10 seconds).
- A counter badge in the navigation bar shows the number of notifications.
- Notifications are loaded **independently** from events and alerts: if Notification Service is unavailable, a warning is displayed on the page, but the rest of the dashboard keeps working.

Example notification returned by the API:

```json
{
  "id": 1,
  "eventId": 3,
  "message": "Connexion échouée détectée",
  "createdAt": "2026-11-29T13:45:12.345Z",
  "delivered": true
}
```

## API routing

The frontend only uses **relative URLs** (`/events`, `/alerts`, `/notifications`). The same build therefore works locally and in Kubernetes.

| Path | Local development (Vite proxy) | Kubernetes (Traefik Ingress) |
|---|---|---|
| `/` | Vite dev server | `frontend-service:80` |
| `/events` | `http://localhost:8080` | `events-service:8080` |
| `/alerts` | `http://localhost:8084` | `detection-service:8080` |
| `/notifications` | `http://localhost:8085` | `notification-service:8080` |

The local proxy is configured in `vite.config.js`, and the Kubernetes routes in `k8s/events-ingress.yaml`.

## Local development

**Prerequisites:** Node.js 24, plus the backend services running locally on the ports listed above (Notification Service defaults to port `8085`).

```powershell
npm ci
npm run dev
```

Open the URL displayed by Vite (usually http://localhost:5173).

Useful scripts:

| Command | Description |
|---|---|
| `npm run dev` | Start the development server with hot reload |
| `npm run build` | Build the production bundle into `dist/` |
| `npm run preview` | Preview the production build locally |
| `npm run lint` | Run ESLint |

## Docker image

The `Dockerfile` uses a **multi-stage build**:

1. A `node:24-alpine` stage installs the dependencies and builds the application.
2. Only the generated `dist/` folder is copied into `nginx/nginx-unprivileged`, which runs as a **non-root user** (UID 101) on port `8080`.

```powershell
docker build -t sofianefianso226/cyberwatch-frontend:v5 .
docker push sofianefianso226/cyberwatch-frontend:v5
```

After adding the Notifications page, publish a **new tag** (for example `v5`) and update `image:` in `k8s/frontend-deployment.yaml`. Otherwise Kubernetes keeps running the previous version (`v4`), which has no Notifications page.

```powershell
minikube kubectl -- apply -f k8s/frontend-deployment.yaml
minikube kubectl -- rollout status deployment/frontend
```

## Tech stack

- React + Vite (template with `@vitejs/plugin-react` and ESLint)
- Nginx unprivileged (production server)
- Docker, Kubernetes, Traefik
