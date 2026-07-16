package com.atakmap.android.plugintemplate.plugin;

import android.content.Context;

import com.atak.plugins.impl.AbstractPlugin;
import com.atak.plugins.impl.PluginContextProvider;
import com.atakmap.android.plugintemplate.FieldTakMapComponent;
import com.atakmap.android.quickcapture.plugin.R;
import gov.tak.api.plugin.IServiceController;

/**
 * Plugin entry point — registered in plugin.xml.
 * Uses AbstractPlugin so we get AbstractPluginTool + AbstractMapComponent wiring.
 */
public class FieldTakLifecycle extends AbstractPlugin {

    public FieldTakLifecycle(IServiceController serviceController) {
        super(serviceController,
                new FieldTakTool(initContext(serviceController)),
                new FieldTakMapComponent());
    }

    // super() must be the first statement, so theme init goes in a static helper.
    private static Context initContext(IServiceController serviceController) {
        Context ctx = serviceController.getService(PluginContextProvider.class).getPluginContext();
        ctx.setTheme(R.style.ATAKPluginTheme);
        return ctx;
    }
}
