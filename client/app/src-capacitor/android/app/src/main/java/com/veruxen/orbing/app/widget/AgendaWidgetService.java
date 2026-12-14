package com.veruxen.orbing.app.widget;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import com.veruxen.orbing.app.R;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import org.json.JSONObject;

/** アジェンダウィジェットの予定リストを RemoteViewsFactory 経由で提供する */
public class AgendaWidgetService extends RemoteViewsService {

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new AgendaFactory(getApplicationContext());
    }

    private static class AgendaFactory implements RemoteViewsFactory {

        private final Context context;
        private List<JSONObject> items = new ArrayList<>();

        AgendaFactory(Context context) {
            this.context = context;
        }

        @Override
        public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
            items = WidgetData.eventsOn(context, today);
        }

        @Override
        public void onDestroy() {
            items = new ArrayList<>();
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            JSONObject e = items.get(position);
            RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_agenda_item);

            int color;
            try {
                color = Color.parseColor(e.optString("color", "#9E9E9E"));
            } catch (IllegalArgumentException ex) {
                color = 0xFF9E9E9E;
            }
            views.setInt(R.id.event_accent, "setColorFilter", color);

            String time = e.optBoolean("allDay") ? "終日" : e.optString("time", "");
            views.setTextViewText(R.id.event_time, time);

            String icon = e.optString("icon", "");
            views.setTextViewText(R.id.event_title, icon.isEmpty() ? e.optString("title", "") : icon + e.optString("title", ""));

            views.setOnClickFillInIntent(R.id.event_title, new Intent());
            views.setOnClickFillInIntent(R.id.event_time, new Intent());
            views.setOnClickFillInIntent(R.id.event_accent, new Intent());
            return views;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return true;
        }
    }
}
