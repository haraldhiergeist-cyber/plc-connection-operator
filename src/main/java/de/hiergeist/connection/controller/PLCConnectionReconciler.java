



package de.hiergeist.connection.controller;

import de.hiergeist.connection.api.PLCConnection;

import io.javaoperatorsdk.operator.api.reconciler.Context;
import io.javaoperatorsdk.operator.api.reconciler.ControllerConfiguration;
import io.javaoperatorsdk.operator.api.reconciler.Reconciler;
import io.javaoperatorsdk.operator.api.reconciler.UpdateControl;

import jakarta.enterprise.context.ApplicationScoped;
import org.jboss.logging.Logger;

@ApplicationScoped
@ControllerConfiguration(name = "plcconnection")
public class PLCConnectionReconciler
        implements Reconciler<PLCConnection> {

    private static final Logger LOG =
            Logger.getLogger(PLCConnectionReconciler.class);

    @Override
    public UpdateControl<PLCConnection> reconcile(
            PLCConnection resource,
            Context<PLCConnection> context) {

        LOG.infof(
                "Reconciling PLCConnection %s/%s",
                resource.getMetadata().getNamespace(),
                resource.getMetadata().getName()
        );

        return UpdateControl.noUpdate();
    }
}
