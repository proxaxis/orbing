package com.veruxen.orbing.app;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;
import com.veruxen.orbing.app.widget.OrbitWidgetBridge;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(OrbitWidgetBridge.class);
        super.onCreate(savedInstanceState);
        AlarmChannels.ensure(this);
    }
}
