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

/** 今日の予定リスト(アジェンダ)ウィジェット */
public class AgendaWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int widgetId : appWidgetIds) {
            appWidgetManager.updateAppWidget(widgetId, buildViews(context, widgetId));
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (Intent.ACTION_DATE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            WidgetUpdateHelper.refreshAll(context);
        }
    }

    static RemoteViews buildViews(Context context, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_agenda);
        Calendar now = Calendar.getInstance();

        views.setTextViewText(R.id.widget_day, String.valueOf(now.get(Calendar.DAY_OF_MONTH)));
        views.setTextViewText(R.id.widget_month_label, (now.get(Calendar.MONTH) + 1) + "月");
        views.setTextViewText(R.id.widget_weekday, new SimpleDateFormat("E曜日", Locale.JAPAN).format(now.getTime()));

        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now.getTime());
        JSONObject weather = WidgetData.weatherOn(context, today);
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

        Intent serviceIntent = new Intent(context, AgendaWidgetService.class);
        serviceIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        serviceIntent.setData(Uri.parse(serviceIntent.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(R.id.event_list, serviceIntent);
        views.setEmptyView(R.id.event_list, R.id.event_list_empty);

        Intent launch = new Intent(context, MainActivity.class);
        PendingIntent template = PendingIntent.getActivity(context, widgetId, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setPendingIntentTemplate(R.id.event_list, template);

        return views;
    }
}
