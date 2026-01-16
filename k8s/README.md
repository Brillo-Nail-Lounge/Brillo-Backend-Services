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
    # ... repeat for other services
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
    kubectl apply -f ingress.yaml
    ```

3.  **Verify Deployment**:

    ```bash
    kubectl get pods
    kubectl get services
    ```

## Troubleshooting

- **"connection refused"**: Ensure Docker Desktop is running and Kubernetes is enabled.
- **"ImagePullBackOff"**: Verify that the image exists locally and your deployment yaml has `imagePullPolicy: IfNotPresent` (or `Never`), or that you are logged into a registry if pulling from remote.
