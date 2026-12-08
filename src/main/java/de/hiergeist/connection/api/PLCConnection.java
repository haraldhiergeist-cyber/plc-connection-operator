
package de.hiergeist.connection.api;

import io.fabric8.kubernetes.api.model.Namespaced;
import io.fabric8.kubernetes.client.CustomResource;
import io.fabric8.kubernetes.model.annotation.Group;
import io.fabric8.kubernetes.model.annotation.Kind;
import io.fabric8.kubernetes.model.annotation.Plural;
import io.fabric8.kubernetes.model.annotation.Version;

@Group("plc.hiergeist.de")
@Version("v1alpha1")
@Kind("PLCConnection")
@Plural("plcconnections")
public class PLCConnection
        extends CustomResource<PLCConnectionSpec, PLCConnectionStatus>
        implements Namespaced {
}
