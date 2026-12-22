package com.veruxen.orbing.app.widget;

import android.content.Context;
import android.widget.RemoteViews;
import com.veruxen.orbing.app.R;

/**
 * 2x2 コンパクト版の予定リストウィジェット。
 * ナビボタンは置けないため、ヘッダの左半分・右半分を透明タップゾーンにして前後日へ移動する
 */
public class AgendaWidgetSmallProvider extends AgendaWidgetProvider {

    @Override
    protected int layoutRes() {
        return R.layout.widget_agenda_small;
    }

    @Override
    protected void applyDayNav(RemoteViews views, Context context, int widgetId) {
        views.setOnClickPendingIntent(R.id.day_prev_zone, dayAction(context, widgetId, ACTION_PREV));
        views.setOnClickPendingIntent(R.id.day_next_zone, dayAction(context, widgetId, ACTION_NEXT));
    }
}
