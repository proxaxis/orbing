package com.veruxen.orbing.app.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.view.View;
import android.widget.RemoteViews;
import androidx.core.content.ContextCompat;
import com.veruxen.orbing.app.MainActivity;
import com.veruxen.orbing.app.R;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import org.json.JSONObject;

/** 月間カレンダーウィジェット。グリッドは RemoteViews.addView で週行・日セルを動的に組み立てる */
public class MonthWidgetProvider extends AppWidgetProvider {

    private static final String ACTION_PREV = "com.veruxen.orbing.app.widget.MONTH_PREV";
    private static final String ACTION_NEXT = "com.veruxen.orbing.app.widget.MONTH_NEXT";
    private static final String OFFSET_PREFIX = "month_offset_";

    private static final int[] CELL_IDS = { R.id.cell_0, R.id.cell_1, R.id.cell_2, R.id.cell_3, R.id.cell_4, R.id.cell_5, R.id.cell_6 };

    private static final SimpleDateFormat YMD = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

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
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        if (ACTION_PREV.equals(action) || ACTION_NEXT.equals(action)) {
            int widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
            if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return;
            int offset = context.getSharedPreferences(WidgetData.PREFS, Context.MODE_PRIVATE).getInt(OFFSET_PREFIX + widgetId, 0);
            offset += ACTION_NEXT.equals(action) ? 1 : -1;
            context.getSharedPreferences(WidgetData.PREFS, Context.MODE_PRIVATE).edit().putInt(OFFSET_PREFIX + widgetId, offset).apply();
            mgr.updateAppWidget(widgetId, buildViews(context, widgetId));
        } else if (Intent.ACTION_DATE_CHANGED.equals(action) || Intent.ACTION_TIME_CHANGED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            WidgetUpdateHelper.refreshAll(context);
        }
    }

    static RemoteViews buildViews(Context context, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_month);

        int offset = context.getSharedPreferences(WidgetData.PREFS, Context.MODE_PRIVATE).getInt(OFFSET_PREFIX + widgetId, 0);
        Calendar month = Calendar.getInstance();
        month.set(Calendar.DAY_OF_MONTH, 1);
        month.add(Calendar.MONTH, offset);

        views.setTextViewText(R.id.month_year, month.get(Calendar.YEAR) + "年");
        views.setTextViewText(R.id.month_label, (month.get(Calendar.MONTH) + 1) + "月");

        views.setOnClickPendingIntent(R.id.month_prev, monthAction(context, widgetId, ACTION_PREV));
        views.setOnClickPendingIntent(R.id.month_next, monthAction(context, widgetId, ACTION_NEXT));

        Intent launch = new Intent(context, MainActivity.class);
        PendingIntent openApp = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        // 日曜始まりで当月を含む週数を求め、週行 RemoteViews を積み上げる
        Calendar cell = (Calendar) month.clone();
        int daysInMonth = cell.getActualMaximum(Calendar.DAY_OF_MONTH);
        int startOffset = cell.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        cell.add(Calendar.DAY_OF_YEAR, -startOffset);
        int rows = (startOffset + daysInMonth + 6) / 7;

        String today = YMD.format(Calendar.getInstance().getTime());
        for (int r = 0; r < rows; r++) {
            RemoteViews row = new RemoteViews(context.getPackageName(), R.layout.widget_month_row);
            for (int c = 0; c < 7; c++) {
                row.addView(CELL_IDS[c], buildCell(context, (Calendar) cell.clone(), cell.get(Calendar.MONTH) == month.get(Calendar.MONTH), today, openApp));
                cell.add(Calendar.DAY_OF_YEAR, 1);
            }
            views.addView(R.id.month_grid, row);
        }
        return views;
    }

    private static RemoteViews buildCell(Context context, Calendar date, boolean inMonth, String today, PendingIntent openApp) {
        RemoteViews cell = new RemoteViews(context.getPackageName(), R.layout.widget_month_cell);
        String ymd = YMD.format(date.getTime());
        boolean isToday = ymd.equals(today);

        cell.setTextViewText(R.id.day_num, String.valueOf(date.get(Calendar.DAY_OF_MONTH)));
        if (isToday) {
            cell.setViewVisibility(R.id.day_circle, View.VISIBLE);
            cell.setInt(R.id.day_circle, "setColorFilter", ContextCompat.getColor(context, R.color.widget_today));
            cell.setTextColor(R.id.day_num, Color.WHITE);
        } else if (!inMonth) {
            cell.setTextColor(R.id.day_num, ContextCompat.getColor(context, R.color.widget_other_month));
        } else {
            int dow = date.get(Calendar.DAY_OF_WEEK);
            int colorRes = dow == Calendar.SUNDAY ? R.color.widget_sun : (dow == Calendar.SATURDAY ? R.color.widget_sat : R.color.widget_text);
            cell.setTextColor(R.id.day_num, ContextCompat.getColor(context, colorRes));
        }

        JSONObject weather = WidgetData.weatherOn(context, ymd);
        int iconRes = weather == null ? 0 : WidgetData.weatherIconRes(weather.optString("icon"));
        if (iconRes != 0) {
            cell.setImageViewResource(R.id.day_wx, iconRes);
            cell.setViewVisibility(R.id.day_wx, View.VISIBLE);
        }

        List<JSONObject> events = WidgetData.eventsOn(context, ymd);
        int chipCount = Math.min(events.size(), 2);
        for (int i = 0; i < chipCount; i++) {
            JSONObject e = events.get(i);
            RemoteViews chip = new RemoteViews(context.getPackageName(), R.layout.widget_month_chip);
            int color;
            try {
                color = Color.parseColor(e.optString("color", "#9E9E9E"));
            } catch (IllegalArgumentException ex) {
                color = 0xFF9E9E9E;
            }
            chip.setInt(R.id.chip_bg, "setColorFilter", color);
            String icon = e.optString("icon", "");
            chip.setTextViewText(R.id.chip_text, icon.isEmpty() ? e.optString("title", "") : icon + e.optString("title", ""));
            cell.addView(R.id.cell_chips, chip);
        }

        cell.setOnClickPendingIntent(R.id.cell_root, openApp);
        return cell;
    }

    private static PendingIntent monthAction(Context context, int widgetId, String action) {
        Intent intent = new Intent(context, MonthWidgetProvider.class);
        intent.setAction(action);
        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        return PendingIntent.getBroadcast(context, widgetId * 2 + (ACTION_NEXT.equals(action) ? 1 : 0), intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
