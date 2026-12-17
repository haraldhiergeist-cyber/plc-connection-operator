package de.hiergeist.connection.dependent;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

import de.hiergeist.connection.api.PLCConnection;
import io.fabric8.kubernetes.api.model.ConfigMapVolumeSourceBuilder;
import io.fabric8.kubernetes.api.model.ContainerBuilder;
import io.fabric8.kubernetes.api.model.IntOrString;
import io.fabric8.kubernetes.api.model.LocalObjectReferenceBuilder;
import io.fabric8.kubernetes.api.model.PodSpecBuilder;
import io.fabric8.kubernetes.api.model.ProbeBuilder;
import io.fabric8.kubernetes.api.model.apps.Deployment;
import io.fabric8.kubernetes.api.model.apps.DeploymentBuilder;
import io.fabric8.kubernetes.api.model.apps.DeploymentStrategyBuilder;
import io.javaoperatorsdk.operator.api.reconciler.Context;
import io.javaoperatorsdk.operator.processing.dependent.kubernetes.CRUDKubernetesDependentResource;
import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** One collector pod per PLCConnection, reading the operator-generated ConfigMap. */
@ApplicationScoped
public class PLCDeploymentDependentResource
        extends CRUDKubernetesDependentResource<Deployment, PLCConnection> {

    @ConfigProperty(name = "plc.worker.image")
    Optional<String> workerImage;

    @ConfigProperty(name = "plc.worker.pull-secret")
    Optional<String> pullSecret;

    @Override
    protected Deployment desired(PLCConnection connection, Context<PLCConnection> context) {
        String image = workerImage.filter(s -> !s.isBlank())
                .orElseThrow(() -> new IllegalStateException(
                        "PLC_WORKER_IMAGE (plc.worker.image) must be configured with the Harbor image"));
        return buildDesired(connection, image, pullSecret.orElse(null));
    }

    static Deployment buildDesired(PLCConnection connection, String image, String imagePullSecret) {
        String name = connection.getMetadata().getName();
        String namespace = connection.getMetadata().getNamespace();
        Map<String, String> labels = Map.of("plc.hiergeist.de/connection", name);

        String configHash = sha256(PLCConfigMapDependentResource.configJson(connection));

        var container = new ContainerBuilder()
                .withName("plc-collector")
                .withImage(image)
                .withImagePullPolicy("Always")
                .withArgs("-config",
                        PLCConfigMapDependentResource.CONFIG_DIR + "/"
                                + PLCConfigMapDependentResource.CONFIG_FILE)
                .addNewVolumeMount()
                    .withName("collector-config")
                    .withMountPath(PLCConfigMapDependentResource.CONFIG_DIR)
                    .withReadOnly(true)
                .endVolumeMount()
                .withLivenessProbe(new ProbeBuilder()
                        .withNewHttpGet()
                            .withPath("/healthz")
                            .withPort(new IntOrString(8081))
                        .endHttpGet()
                        .withInitialDelaySeconds(10)
                        .withPeriodSeconds(20)
                        .build())
                .withReadinessProbe(new ProbeBuilder()
                        .withNewHttpGet()
                            .withPath("/readyz")
                            .withPort(new IntOrString(8081))
                        .endHttpGet()
                        .withInitialDelaySeconds(2)
                        .withPeriodSeconds(5)
                        .build())
                .build();

        var podSpec = new PodSpecBuilder()
                .withContainers(container)
                .addNewVolume()
                    .withName("collector-config")
                    .withConfigMap(new ConfigMapVolumeSourceBuilder()
                            .withName(PLCConfigMapDependentResource.configMapName(connection))
                            .build())
                .endVolume();

        if (imagePullSecret != null && !imagePullSecret.isBlank()) {
            podSpec.addToImagePullSecrets(
                    new LocalObjectReferenceBuilder().withName(imagePullSecret).build());
        }

        return new DeploymentBuilder()
                .withNewMetadata()
                    .withName(name + "-collector")
                    .withNamespace(namespace)
                .endMetadata()
                .withNewSpec()
                    .withReplicas(1)
                    // Prevent simultaneous PLC polling by old and new pods during a rollout.
                    .withStrategy(new DeploymentStrategyBuilder().withType("Recreate").build())
                    .withNewSelector()
                        .addToMatchLabels(labels)
                    .endSelector()
                    .withNewTemplate()
                        .withNewMetadata()
                            .addToLabels(labels)
                            .addToAnnotations("plc.hiergeist.de/config-sha256", configHash)
                        .endMetadata()
                        .withSpec(podSpec.build())
                    .endTemplate()
                .endSpec()
                .build();
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
