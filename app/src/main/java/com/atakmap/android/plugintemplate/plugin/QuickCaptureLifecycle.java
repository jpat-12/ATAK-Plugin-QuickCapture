package com.atakmap.android.plugintemplate.plugin;

import android.content.Context;

import com.atak.plugins.impl.AbstractPlugin;
import com.atak.plugins.impl.PluginContextProvider;
import com.atakmap.android.plugintemplate.QuickCaptureMapComponent;
import com.atakmap.android.quickcapture.plugin.R;
import gov.tak.api.plugin.IServiceController;

/**
 * Plugin entry point — registered in plugin.xml.
 * Uses AbstractPlugin so we get AbstractPluginTool + AbstractMapComponent wiring.
 */
public class QuickCaptureLifecycle extends AbstractPlugin {

    public QuickCaptureLifecycle(IServiceController serviceController) {
        super(serviceController,
                new QuickCaptureTool(initContext(serviceController)),
                new QuickCaptureMapComponent());
    }

    // super() must be the first statement, so theme init goes in a static helper.
    private static Context initContext(IServiceController serviceController) {
        Context ctx = serviceController.getService(PluginContextProvider.class).getPluginContext();
        ctx.setTheme(R.style.ATAKPluginTheme);
        return ctx;
    }
}
