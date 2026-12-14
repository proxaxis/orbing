package com.veruxen.orbing.app.widget;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * JS 側からのウィジェットデータ同期を受ける Capacitor プラグイン。
 * 受け取った JSON を SharedPreferences に保存し、全ウィジェットを再描画する。
 */
@CapacitorPlugin(name = "WidgetBridge")
public class OrbitWidgetBridge extends Plugin {

    @PluginMethod
    public void sync(PluginCall call) {
        String json = call.getString("json");
        if (json == null) {
            call.reject("json is required");
            return;
        }
        WidgetData.save(getContext(), json);
        WidgetUpdateHelper.refreshAll(getContext());
        call.resolve();
    }
}
