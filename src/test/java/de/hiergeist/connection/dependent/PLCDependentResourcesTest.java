package de.hiergeist.connection.dependent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.hiergeist.connection.api.PLCConnection;
import de.hiergeist.connection.api.PLCConnectionSpec;
import io.fabric8.kubernetes.api.model.ObjectMeta;
import org.junit.jupiter.api.Test;

class PLCDependentResourcesTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    private PLCConnection sampleConnection() {
        var connection = new PLCConnection();
        var meta = new ObjectMeta();
        meta.setName("demo-plc");
        meta.setNamespace("industrial-quarkus");
        connection.setMetadata(meta);

        var tag = new PLCConnectionSpec.Tag();
        tag.setName("temperature");
        tag.setAddress("%DB90.DBW0:INT");
        tag.setJavaDataType("Integer");

        var spec = new PLCConnectionSpec();
        spec.setSource("demo");
        spec.setConnectionString("s7://192.0.2.10?controller-type=S7_300");
        spec.setVectorURL("http://vector:8080/");
        spec.setTags(List.of(tag));
        connection.setSpec(spec);
        return connection;
    }

    @Test
    void configMapUsesGoCollectorJsonContract() throws Exception {
        var cm = PLCConfigMapDependentResource.buildDesired(sampleConnection());
        assertEquals("demo-plc-config", cm.getMetadata().getName());
        assertEquals("industrial-quarkus", cm.getMetadata().getNamespace());
        JsonNode cfg = JSON.readTree(cm.getData().get("collector.json"));
        assertEquals("demo", cfg.get("source").asText());
        assertTrue(cfg.get("active").asBoolean());
        assertEquals("1s", cfg.get("pollInterval").asText());
        assertEquals("s7://192.0.2.10?controller-type=S7_300",
                cfg.get("connectionString").asText());
        assertEquals("Integer", cfg.get("tags").get(0).get("javaDataType").asText());
        assertFalse(cfg.has("httpListen")); // Go collector supplies :8081
    }

    @Test
    void deploymentMountsConfigAndUsesHarborImage() {
        var deployment = PLCDeploymentDependentResource.buildDesired(
                sampleConnection(), "harbor.cluster.lab/industrial-quarkus/plc-collector:latest",
                "harbor-regcred");
        assertEquals("demo-plc-collector", deployment.getMetadata().getName());
        assertEquals(1, deployment.getSpec().getReplicas());
        assertEquals("Recreate", deployment.getSpec().getStrategy().getType());
        var pod = deployment.getSpec().getTemplate().getSpec();
        var container = pod.getContainers().get(0);
        assertEquals("harbor.cluster.lab/industrial-quarkus/plc-collector:latest",
                container.getImage());
        assertEquals("Always", container.getImagePullPolicy());
        assertEquals(List.of("-config", "/etc/plc-collector/collector.json"),
                container.getArgs());
        assertEquals("/etc/plc-collector", container.getVolumeMounts().get(0).getMountPath());
        assertEquals("demo-plc-config", pod.getVolumes().get(0).getConfigMap().getName());
        assertEquals("harbor-regcred", pod.getImagePullSecrets().get(0).getName());
        assertNotNull(container.getLivenessProbe());
        assertNotNull(container.getReadinessProbe());
    }

    @Test
    void disablingConnectionOnlyChangesCollectorConfig() throws Exception {
        var connection = sampleConnection();
        var originalDeployment = PLCDeploymentDependentResource.buildDesired(
                connection, "collector:latest", null);
        connection.getSpec().setActive(false);
        var config = JSON.readTree(PLCConfigMapDependentResource.configJson(connection));
        assertFalse(config.get("active").asBoolean());
        assertEquals(1, PLCDeploymentDependentResource.buildDesired(
                connection, "collector:latest", null).getSpec().getReplicas());
        assertEquals(originalDeployment.getSpec().getTemplate(),
                PLCDeploymentDependentResource.buildDesired(
                        connection, "collector:latest", null).getSpec().getTemplate());
    }

    @Test
    void changingTagsAndConnectionStringDoesNotChangePodTemplate() throws Exception {
        var connection = sampleConnection();
        var originalDeployment = PLCDeploymentDependentResource.buildDesired(
                connection, "collector:latest", null);
        var originalConfig = PLCConfigMapDependentResource.configJson(connection);

        connection.getSpec().setConnectionString("s7://192.0.2.11?controller-type=S7_300");
        connection.getSpec().getTags().get(0).setAddress("%DB90.DBW2:INT");
        connection.getSpec().setPollInterval("2s");

        var updatedConfig = PLCConfigMapDependentResource.configJson(connection);
        assertFalse(originalConfig.equals(updatedConfig));
        var parsed = JSON.readTree(updatedConfig);
        assertEquals("s7://192.0.2.11?controller-type=S7_300",
                parsed.get("connectionString").asText());
        assertEquals("%DB90.DBW2:INT", parsed.get("tags").get(0).get("address").asText());
        assertEquals("2s", parsed.get("pollInterval").asText());
        var updatedDeployment = PLCDeploymentDependentResource.buildDesired(
                connection, "collector:latest", null);
        assertEquals(originalDeployment.getSpec().getTemplate(),
                updatedDeployment.getSpec().getTemplate());
    }
}
