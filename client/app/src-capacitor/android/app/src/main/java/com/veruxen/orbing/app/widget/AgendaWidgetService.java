package com.veruxen.orbing.app.widget;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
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
        String targetDate = intent.getStringExtra(AgendaWidgetProvider.EXTRA_TARGET_DATE);
        return new AgendaFactory(getApplicationContext(), targetDate);
    }

    private static class AgendaFactory implements RemoteViewsFactory {

        private static final SimpleDateFormat YMD = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        /** 「次の予定」表示時に時刻列へ出す日付 (M/d) */
        private static final SimpleDateFormat MD = new SimpleDateFormat("M/d", Locale.JAPAN);

        private final Context context;
        private final String targetDate;
        private List<JSONObject> items = new ArrayList<>();
        /** 今日が空で次の予定を表示しているとき true（時刻列を日付表示に変える） */
        private boolean upcomingMode;

        AgendaFactory(Context context, String targetDate) {
            this.context = context;
            this.targetDate = targetDate != null ? targetDate : YMD.format(new Date());
        }

        @Override
        public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            items = WidgetData.eventsOn(context, targetDate);
            String today = YMD.format(new Date());
            upcomingMode = targetDate.equals(today) && items.isEmpty();
            if (upcomingMode) {
                items = WidgetData.upcomingEvents(context, today, 30);
            }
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

            String time;
            if (e.optBoolean("allDay")) {
                time = "終日";
            } else if (upcomingMode) {
                time = MD.format(parseYmd(e.optString("date")));
            } else {
                time = e.optString("time", "");
            }
            views.setTextViewText(R.id.event_time, time);

            String icon = e.optString("icon", "");
            views.setTextViewText(R.id.event_title, icon.isEmpty() ? e.optString("title", "") : icon + e.optString("title", ""));

            // 予定タップ → アプリのイベント詳細画面を開くカスタムスキーム URI
            Intent fillIn = new Intent();
            String eid = e.optString("eid", "");
            String cid = e.optString("cid", "");
            if (!eid.isEmpty() && !cid.isEmpty()) {
                fillIn.setAction(Intent.ACTION_VIEW);
                fillIn.setData(Uri.parse("com.veruxen.orbing.app://event?eid=" + Uri.encode(eid) + "&cid=" + Uri.encode(cid)));
            }
            views.setOnClickFillInIntent(R.id.event_row, fillIn);
            views.setOnClickFillInIntent(R.id.event_title, fillIn);
            views.setOnClickFillInIntent(R.id.event_time, fillIn);
            views.setOnClickFillInIntent(R.id.event_accent, fillIn);
            return views;
        }

        private static Date parseYmd(String ymd) {
            try {
                return YMD.parse(ymd);
            } catch (java.text.ParseException ex) {
                return new Date();
            }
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
