package com.veruxen.orbing.app.widget;

import android.content.Context;
import com.veruxen.orbing.app.R;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * ウィジェット表示用の共有データ。WebView 側(JS)が WidgetBridge プラグイン経由で
 * SharedPreferences に JSON ペイロードを書き込み、各ウィジェットがここから読み出す。
 *
 * ペイロード形式:
 * {
 *   "weather": { "2026-12-15": {"icon": "IconCloudRain", "text": "雨", "max": 11, "min": 7} },
 *   "events": [{"date": "2026-12-15", "time": "09:00", "title": "病院",
 *               "color": "#9E9E9E", "allDay": false, "icon": "🏥"}]
 * }
 */
public final class WidgetData {

    public static final String PREFS = "orbit_widget";
    public static final String KEY_PAYLOAD = "payload";

    private WidgetData() {}

    public static void save(Context ctx, String json) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_PAYLOAD, json).apply();
    }

    public static JSONObject payload(Context ctx) {
        String json = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PAYLOAD, null);
        if (json == null) return null;
        try {
            return new JSONObject(json);
        } catch (JSONException e) {
            return null;
        }
    }

    /** 指定日(yyyy-MM-dd)のイベント一覧。終日が先、以降は開始時刻順 */
    public static List<JSONObject> eventsOn(Context ctx, String ymd) {
        List<JSONObject> out = new ArrayList<>();
        JSONObject payload = payload(ctx);
        if (payload == null) return out;
        JSONArray events = payload.optJSONArray("events");
        if (events == null) return out;
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e != null && ymd.equals(e.optString("date"))) out.add(e);
        }
        Collections.sort(out, EVENT_ORDER);
        return out;
    }

    /** 指定日以降の予定を日付・終日・時刻順で最大 limit 件返す（「次の予定」表示用） */
    public static List<JSONObject> upcomingEvents(Context ctx, String afterYmd, int limit) {
        List<JSONObject> out = new ArrayList<>();
        JSONObject payload = payload(ctx);
        if (payload == null) return out;
        JSONArray events = payload.optJSONArray("events");
        if (events == null) return out;
        for (int i = 0; i < events.length(); i++) {
            JSONObject e = events.optJSONObject(i);
            if (e != null && e.optString("date", "").compareTo(afterYmd) > 0) out.add(e);
        }
        Collections.sort(out, EVENT_ORDER);
        return out.subList(0, Math.min(out.size(), limit));
    }

    private static final Comparator<JSONObject> EVENT_ORDER = new Comparator<JSONObject>() {
        @Override
        public int compare(JSONObject a, JSONObject b) {
            int c = a.optString("date", "").compareTo(b.optString("date", ""));
            if (c != 0) return c;
            if (a.optBoolean("allDay") != b.optBoolean("allDay")) return a.optBoolean("allDay") ? -1 : 1;
            return a.optString("time", "").compareTo(b.optString("time", ""));
        }
    };

    /** 指定日の天気予報。予報期間外なら null */
    public static JSONObject weatherOn(Context ctx, String ymd) {
        JSONObject payload = payload(ctx);
        if (payload == null) return null;
        JSONObject weather = payload.optJSONObject("weather");
        return weather == null ? null : weather.optJSONObject(ymd);
    }

    /** JS の weatherIconName(IconXxx) → ウィジェット用ベクター drawable */
    public static int weatherIconRes(String name) {
        if (name == null) return 0;
        switch (name) {
            case "IconSun":
                return R.drawable.wx_sun;
            case "IconCloudSun":
                return R.drawable.wx_cloud_sun;
            case "IconCloud":
                return R.drawable.wx_cloud;
            case "IconSmog":
                return R.drawable.wx_smog;
            case "IconCloudBolt":
                return R.drawable.wx_bolt;
            case "IconSnowflake":
                return R.drawable.wx_snow;
            case "IconCloudShowersHeavy":
                return R.drawable.wx_showers;
            case "IconCloudRain":
                return R.drawable.wx_rain;
            default:
                return 0;
        }
    }
}
