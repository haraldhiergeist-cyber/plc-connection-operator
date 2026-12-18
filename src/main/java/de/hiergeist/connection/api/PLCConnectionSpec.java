
package de.hiergeist.connection.api;

import java.util.ArrayList;
import java.util.List;

public class PLCConnectionSpec {

    /** Requested PLC connectivity; the collector pod remains running if false. */
    private boolean active = true;

    private String source;
    private String connectionString;
    private String pollInterval = "1s";
    private String readTimeout = "5s";
    private String vectorURL;
    private List<Tag> tags = new ArrayList<>();

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getConnectionString() {
        return connectionString;
    }

    public void setConnectionString(String connectionString) {
        this.connectionString = connectionString;
    }

    public String getPollInterval() {
        return pollInterval;
    }

    public void setPollInterval(String pollInterval) {
        this.pollInterval = pollInterval;
    }

    public String getReadTimeout() {
        return readTimeout;
    }

    public void setReadTimeout(String readTimeout) {
        this.readTimeout = readTimeout;
    }

    public String getVectorURL() {
        return vectorURL;
    }

    public void setVectorURL(String vectorURL) {
        this.vectorURL = vectorURL;
    }

    public List<Tag> getTags() {
        return tags;
    }

    public void setTags(List<Tag> tags) {
        this.tags = tags;
    }

    public static class Tag {

        private String name;
        private String address;
        private String javaDataType;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getAddress() {
            return address;
        }

        public void setAddress(String address) {
            this.address = address;
        }

        public String getJavaDataType() {
            return javaDataType;
        }

        public void setJavaDataType(String javaDataType) {
            this.javaDataType = javaDataType;
        }
    }
}
