# Kubernetes Setup & Usage

This project is configured to run on a local Kubernetes cluster, such as the one built into Docker Desktop.

## Prerequisites

1.  **Docker Desktop**: Install Docker Desktop for Mac.
2.  **Enable Kubernetes**:
    - Open Docker Desktop Dashboard.
    - Go to **Settings** (gear icon) -> **Kubernetes**.
    - Check **Enable Kubernetes**.
    - Click **Apply & Restart**.
    - Wait for the green Kubernetes icon in the bottom left of the Docker Desktop window.

## Configuration

Enabling Kubernetes in Docker Desktop should automatically generate your `~/.kube/config` file.

To verify your setup:

```bash
kubectl config get-contexts
kubectl get nodes
```

You should see a context named `docker-desktop` and a node with status `Ready`.

## Deploying Services

To deploy the Brillo services to your local cluster:

1.  **Build Images**:
    Ensure you have built the local images for your services so Kubernetes can find them (or configure image pull policies to `Never` or `IfNotPresent` if relying strictly on local cache).

    ```bash
    docker build -t auth-service:latest ./auth-service
    docker build -t catalog-service:latest ./catalog-service
    docker build -t booking-service:latest ./booking-service
    docker build -t testimonial-service:latest ./testimonial-service
    docker build -t staff-service:latest ./staff-service
    docker build -t gateway-service:latest ./gateway-service
    ```

2.  **Apply Manifests**:
    Navigate to the `k8s` directory and apply the configuration files.

    ```bash
    cd k8s
    kubectl apply -f postgres.yaml
    kubectl apply -f auth-service.yaml
    kubectl apply -f catalog-service.yaml
    kubectl apply -f booking-service.yaml
    kubectl apply -f testimonial-service.yaml
    kubectl apply -f staff-service.yaml
    kubectl apply -f gateway-service.yaml
    kubectl apply -f ingress.yaml
    ```

    The NGINX Ingress routes `/api` (including `/api/auth`, `/api/services`, `/api/bookings`, `/api/treatments`, `/api/testimonials`, and `/api/staff`) to `gateway-service` on port 80 (container port 3000). `gateway-service` forwards each path prefix to the internal service DNS names:
    - `auth-service:80` (container 8081)
    - `catalog-service:80` (container 8082)
    - `booking-service:80` (container 8083)
    - `testimonial-service:80` (container 8084)
    - `staff-service:80` (container 8085)

    `staff-service` shares the `booking_db` database with `booking-service` and runs its Flyway migrations on startup.

3.  **Verify Deployment**:

    ```bash
    kubectl get pods
    kubectl get services
    kubectl rollout status deployment/gateway-service --timeout=120s
    ```

## Troubleshooting

- **"connection refused"**: Ensure Docker Desktop is running and Kubernetes is enabled.
- **"ImagePullBackOff"**: Verify that the image exists locally and your deployment yaml has `imagePullPolicy: IfNotPresent` (or `Never`), or that you are logged into a registry if pulling from remote.
- **Staff endpoints returning 404**: Confirm `gateway-service` has `STAFF_SERVICE_URL` pointing at `http://staff-service:80` and that `staff-service` is ready (it runs Flyway migrations against `booking_db` on startup).
