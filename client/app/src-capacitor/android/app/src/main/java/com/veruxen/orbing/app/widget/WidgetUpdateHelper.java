package com.veruxen.orbing.app.widget;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import com.veruxen.orbing.app.R;

/** 全ウィジェットの再描画をまとめて要求するヘルパー */
public final class WidgetUpdateHelper {

    private WidgetUpdateHelper() {}

    public static void refreshAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);

        int[] agendaIds = mgr.getAppWidgetIds(new ComponentName(ctx, AgendaWidgetProvider.class));
        if (agendaIds.length > 0) {
            new AgendaWidgetProvider().onUpdate(ctx, mgr, agendaIds);
            mgr.notifyAppWidgetViewDataChanged(agendaIds, R.id.event_list);
        }

        int[] agendaSmallIds = mgr.getAppWidgetIds(new ComponentName(ctx, AgendaWidgetSmallProvider.class));
        if (agendaSmallIds.length > 0) {
            new AgendaWidgetSmallProvider().onUpdate(ctx, mgr, agendaSmallIds);
            mgr.notifyAppWidgetViewDataChanged(agendaSmallIds, R.id.event_list);
        }

        int[] monthIds = mgr.getAppWidgetIds(new ComponentName(ctx, MonthWidgetProvider.class));
        if (monthIds.length > 0) {
            new MonthWidgetProvider().onUpdate(ctx, mgr, monthIds);
        }
    }
}
