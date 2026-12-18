package de.hiergeist.connection.dependent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import de.hiergeist.connection.api.PLCConnection;
import de.hiergeist.connection.api.PLCConnectionSpec;
import io.fabric8.kubernetes.api.model.ConfigMap;
import io.fabric8.kubernetes.api.model.ConfigMapBuilder;
import io.javaoperatorsdk.operator.api.reconciler.Context;
import io.javaoperatorsdk.operator.processing.dependent.kubernetes.CRUDKubernetesDependentResource;
import jakarta.enterprise.context.ApplicationScoped;

/**
 * Generates the JSON file accepted by plc-collector-service-go.
 * The Java Operator SDK handles create/update and owner references.
 */
@ApplicationScoped
public class PLCConfigMapDependentResource
        extends CRUDKubernetesDependentResource<ConfigMap, PLCConnection> {

    static final String CONFIG_FILE = "collector.json";
    static final String CONFIG_DIR = "/etc/plc-collector";
    private static final ObjectMapper JSON = new ObjectMapper();

    @Override
    protected ConfigMap desired(PLCConnection connection, Context<PLCConnection> context) {
        return buildDesired(connection);
    }

    static ConfigMap buildDesired(PLCConnection connection) {
        return new ConfigMapBuilder()
                .withNewMetadata()
                    .withName(configMapName(connection))
                    .withNamespace(connection.getMetadata().getNamespace())
                .endMetadata()
                .addToData(CONFIG_FILE, configJson(connection))
                .build();
    }

    static String configMapName(PLCConnection connection) {
        return connection.getMetadata().getName() + "-config";
    }

    static String configJson(PLCConnection connection) {
        PLCConnectionSpec spec = connection.getSpec();
        if (spec == null) {
            throw new IllegalArgumentException("PLCConnection.spec must not be null");
        }

        // Use explicit JSON property names: the Go collector rejects unknown keys.
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("active", spec.isActive());
        document.put("source", spec.getSource());
        document.put("connectionString", spec.getConnectionString());
        document.put("pollInterval", spec.getPollInterval());
        document.put("readTimeout", spec.getReadTimeout());
        document.put("vectorURL", spec.getVectorURL());

        List<Map<String, String>> tags = new ArrayList<>();
        if (spec.getTags() != null) {
            for (PLCConnectionSpec.Tag tag : spec.getTags()) {
                Map<String, String> item = new LinkedHashMap<>();
                item.put("name", tag.getName());
                item.put("address", tag.getAddress());
                if (tag.getJavaDataType() != null && !tag.getJavaDataType().isBlank()) {
                    item.put("javaDataType", tag.getJavaDataType());
                }
                tags.add(item);
            }
        }
        document.put("tags", tags);

        // Collector defaults for httpListen, changeDetection, heartbeat and queue
        // are provided by the Go config loader when omitted.
        try {
            return JSON.writeValueAsString(document);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not serialize PLCConnection collector config", e);
        }
    }
}
