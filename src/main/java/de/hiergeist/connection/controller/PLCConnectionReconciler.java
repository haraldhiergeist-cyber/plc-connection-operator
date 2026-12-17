package de.hiergeist.connection.controller;

import de.hiergeist.connection.api.PLCConnection;
import de.hiergeist.connection.dependent.PLCConfigMapDependentResource;
import de.hiergeist.connection.dependent.PLCDeploymentDependentResource;
import io.javaoperatorsdk.operator.api.reconciler.Context;
import io.javaoperatorsdk.operator.api.reconciler.ControllerConfiguration;
import io.javaoperatorsdk.operator.api.reconciler.Reconciler;
import io.javaoperatorsdk.operator.api.reconciler.UpdateControl;
import io.javaoperatorsdk.operator.api.reconciler.Workflow;
import io.javaoperatorsdk.operator.api.reconciler.dependent.Dependent;
import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

@ApplicationScoped
@ControllerConfiguration(name = "plcconnection")
@Workflow(dependents = {
    @Dependent(type = PLCConfigMapDependentResource.class, name = "plcConfigMap"),
    @Dependent(type = PLCDeploymentDependentResource.class, dependsOn = "plcConfigMap")
})
public class PLCConnectionReconciler implements Reconciler<PLCConnection> {

    private static final Logger LOG = Logger.getLogger(PLCConnectionReconciler.class);

    @Override
    public UpdateControl<PLCConnection> reconcile(
            PLCConnection resource,
            Context<PLCConnection> context) {

        LOG.infof("Reconciling PLCConnection %s/%s",
                resource.getMetadata().getNamespace(),
                resource.getMetadata().getName());

        // The managed dependent-resource workflow reconciles the ConfigMap first,
        // then the Deployment. No direct writes to the primary resource required.
        return UpdateControl.noUpdate();
    }
}
