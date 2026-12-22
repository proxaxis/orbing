package com.veruxen.orbing.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.RemoteViews;
import com.veruxen.orbing.app.MainActivity;
import com.veruxen.orbing.app.R;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import org.json.JSONObject;

/** 予定リスト(アジェンダ)ウィジェット。‹ › ボタンで前後日に移動する */
public class AgendaWidgetProvider extends AppWidgetProvider {

    static final String EXTRA_TARGET_DATE = "target_date";

    protected static final String ACTION_PREV = "com.veruxen.orbing.app.widget.AGENDA_PREV";
    protected static final String ACTION_NEXT = "com.veruxen.orbing.app.widget.AGENDA_NEXT";
    private static final String OFFSET_PREFIX = "agenda_offset_";

    private static final SimpleDateFormat YMD = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    private static final SimpleDateFormat WEEKDAY = new SimpleDateFormat("E曜日", Locale.JAPAN);

    /** ルートレイアウトのリソース ID（2x2 版はサブクラスが差し替える） */
    protected int layoutRes() {
        return R.layout.widget_agenda;
    }

    /** 前後日ナビのタップ領域を配線する（2x2 はヘッダ左右の透明ゾーンに差し替える） */
    protected void applyDayNav(RemoteViews views, Context context, int widgetId) {
        views.setOnClickPendingIntent(R.id.day_prev, dayAction(context, widgetId, ACTION_PREV));
        views.setOnClickPendingIntent(R.id.day_next, dayAction(context, widgetId, ACTION_NEXT));
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int widgetId : appWidgetIds) {
            appWidgetManager.updateAppWidget(widgetId, buildViews(context, widgetId));
            appWidgetManager.notifyAppWidgetViewDataChanged(new int[] { widgetId }, R.id.event_list);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        if (ACTION_PREV.equals(action) || ACTION_NEXT.equals(action)) {
            int widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return;
            int offset = offsetOf(context, widgetId) + (ACTION_NEXT.equals(action) ? 1 : -1);
            context.getSharedPreferences(WidgetData.PREFS, Context.MODE_PRIVATE).edit().putInt(OFFSET_PREFIX + widgetId, offset).apply();
            mgr.updateAppWidget(widgetId, buildViews(context, widgetId));
            mgr.notifyAppWidgetViewDataChanged(new int[] { widgetId }, R.id.event_list);
        } else if (Intent.ACTION_DATE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            WidgetUpdateHelper.refreshAll(context);
        }
    }

    private static int offsetOf(Context context, int widgetId) {
        return context.getSharedPreferences(WidgetData.PREFS, Context.MODE_PRIVATE).getInt(OFFSET_PREFIX + widgetId, 0);
    }

    /** 表示対象日 (今日 + オフセット) */
    static Calendar targetDate(Context context, int widgetId) {
        Calendar date = Calendar.getInstance();
        date.add(Calendar.DAY_OF_YEAR, offsetOf(context, widgetId));
        return date;
    }

    RemoteViews buildViews(Context context, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), layoutRes());
        int offset = offsetOf(context, widgetId);
        Calendar target = targetDate(context, widgetId);

        views.setTextViewText(R.id.widget_day, String.valueOf(target.get(Calendar.DAY_OF_MONTH)));
        views.setTextViewText(R.id.widget_month_label, (target.get(Calendar.MONTH) + 1) + "月");
        views.setTextViewText(R.id.widget_weekday, WEEKDAY.format(target.getTime()));

        String targetYmd = YMD.format(target.getTime());
        JSONObject weather = WidgetData.weatherOn(context, targetYmd);
        int iconRes = weather == null ? 0 : WidgetData.weatherIconRes(weather.optString("icon"));
        if (weather != null && iconRes != 0) {
            views.setImageViewResource(R.id.widget_weather_icon, iconRes);
            String text = weather.optString("text", "");
            double max = weather.optDouble("max", Double.NaN);
            double min = weather.optDouble("min", Double.NaN);
            if (!Double.isNaN(max) && !Double.isNaN(min)) {
                text += " " + Math.round(max) + "°/" + Math.round(min) + "°";
            }
            views.setTextViewText(R.id.widget_weather_text, text);
            views.setViewVisibility(R.id.widget_weather_icon, View.VISIBLE);
            views.setViewVisibility(R.id.widget_weather_text, View.VISIBLE);
        } else {
            views.setViewVisibility(R.id.widget_weather_icon, View.GONE);
            views.setViewVisibility(R.id.widget_weather_text, View.GONE);
        }

        // 今日が空なら「次の予定」を表示する旨の案内を出す
        boolean upcomingMode = offset == 0 && WidgetData.eventsOn(context, targetYmd).isEmpty() && !WidgetData.upcomingEvents(context, targetYmd, 1).isEmpty();
        views.setViewVisibility(R.id.agenda_notice, upcomingMode ? View.VISIBLE : View.GONE);

        Intent serviceIntent = new Intent(context, AgendaWidgetService.class);
        serviceIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        serviceIntent.putExtra(EXTRA_TARGET_DATE, targetYmd);
        serviceIntent.setData(Uri.parse(serviceIntent.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(R.id.event_list, serviceIntent);
        views.setEmptyView(R.id.event_list, R.id.event_list_empty);

        // 予定タップ → 詳細画面 (fillInIntent の URI を JS の appUrlOpen が拾う)
        Intent launch = new Intent(context, MainActivity.class);
        PendingIntent template = PendingIntent.getActivity(context, widgetId, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setPendingIntentTemplate(R.id.event_list, template);

        // ヘッダー (日付) タップ → アプリホーム
        Intent home = new Intent(context, MainActivity.class);
        views.setOnClickPendingIntent(R.id.agenda_header, PendingIntent.getActivity(context, widgetId + 10000, home, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));

        applyDayNav(views, context, widgetId);

        return views;
    }

    protected PendingIntent dayAction(Context context, int widgetId, String action) {
        // サブクラス (2x2 版) からも自分自身のプロバイダへブロードキャストする
        Intent intent = new Intent(context, getClass());
        intent.setAction(action);
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        return PendingIntent.getBroadcast(context, widgetId * 2 + (ACTION_NEXT.equals(action) ? 1 : 0), intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
