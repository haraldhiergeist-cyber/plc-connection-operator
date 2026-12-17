# PLC Connection Operator

Quarkus 3 / Java 21 Kubernetes operator based on Java Operator SDK.

A `PLCConnection` custom resource declares one PLC connection. The operator
manages two child Kubernetes resources in the same namespace:

- `<cr-name>-config`: ConfigMap with `collector.json` in the exact JSON format
  supported by [plc-collector-service-go](https://github.com/haraldhiergeist-cyber/plc-collector-service-go).
- `<cr-name>-collector`: Deployment with one collector replica, the ConfigMap
  mounted at `/etc/plc-collector/collector.json`, and the collector started
  with `-config /etc/plc-collector/collector.json`.

A managed Java Operator SDK dependent-resource workflow creates or updates the
ConfigMap before the Deployment. Kubernetes owner references allow automatic
cleanup when the owning `PLCConnection` is deleted. A SHA-256 annotation on the
pod template triggers a rollout when the rendered configuration changes.
The Deployment uses `Recreate` to avoid briefly running two collector instances
against the same PLC during upgrades.

## Harbor worker image

Set the following environment variables on the **operator's** Deployment:

```yaml
env:
  - name: PLC_WORKER_IMAGE
    value: harbor.cluster.lab/industrial-quarkus/plc-collector:latest
  - name: PLC_WORKER_PULL_SECRET
    value: harbor-regcred
```

`PLC_WORKER_IMAGE` is required. The exact registry/project must match the
collector build pipeline, which currently publishes SHA-tagged images. To use
`:latest`, create that tag on the desired Harbor artifact or publish it in CI.
`PLC_WORKER_PULL_SECRET` is optional (for an existing imagePullSecret in the
`PLCConnection` namespace). The referenced Harbor secret should have the
name `harbor-regcred` when using the example above.

The generated Deployment sets `imagePullPolicy: Always`. This checks the
registry when a pod starts, but does **not** automatically restart already
running pods when the remote `latest` tag changes. To roll out a new digest,
update the configured image reference, or trigger a Deployment rollout.

## Example PLCConnection

```yaml
apiVersion: plc.hiergeist.de/v1alpha1
kind: PLCConnection
metadata:
  name: demo-plc
  namespace: industrial-quarkus
spec:
  source: demo-plc
  connectionString: "s7://192.0.2.10?controller-type=S7_300&cotp.remote-rack=0&cotp.remote-slot=2"
  pollInterval: 1s
  readTimeout: 5s
  vectorURL: "http://vector.industrial-quarkus.svc.cluster.local:8080/"
  tags:
    - name: temperature
      address: "%DB90.DBW0:INT"
      javaDataType: Integer
```

The example PLC IP is reserved for documentation. Replace the PLC address,
driver parameters, Vector endpoint, and tags with valid site-specific values.
The Go collector supplies defaults for optional queue, HTTP health listener,
heartbeat, and change-detection settings.

**Security:** A ConfigMap is not a suitable place for credentials. Do not put
secrets into the connection string in production. Use a Kubernetes Secret and
a separate secret-reference mechanism before using credential-bearing URIs.

## Runtime prerequisites

The operator service account needs get/list/watch/create/update/patch/delete
permissions on ConfigMaps and Deployments in the watched namespace. The Java
Operator SDK also needs permissions for `PLCConnection` and its status/finalizers
as applicable. Do not GitOps-manage the generated child resources.

The collector Deployment exposes HTTP liveness `/healthz` and readiness
`/readyz` on port 8081. These report process readiness, not successful PLC
data ingestion.

## Build and tests

```bash
mvn clean verify
```

GitLab builds and publishes the *operator* image through `.gitlab-ci.yml`.
The operator creates deployments of the separate Go collector image.
