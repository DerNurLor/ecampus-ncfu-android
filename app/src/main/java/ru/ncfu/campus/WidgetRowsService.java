package ru.ncfu.campus;

import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.Collections;
import java.util.List;

import ru.ncfu.campus.core.WidgetContent;

/** Scrollable, cache-only content. Adapter intents never carry personal data. */
public final class WidgetRowsService extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Rows(getApplicationContext(), CampusWidgets.findKind(intent),
                intent.getIntExtra(CampusWidgets.INSTANCE, -1));
    }

    private static final class Rows implements RemoteViewsFactory {
        private final Context context;
        private final CampusWidgets.Kind kind;
        private final int id;
        private volatile Snapshot state = new Snapshot(Collections.emptyList(), -1);

        Rows(Context context, CampusWidgets.Kind kind, int id) {
            this.context = context; this.kind = kind; this.id = id;
        }

        @Override public void onCreate() {}

        @Override public void onDataSetChanged() {
            long caller = android.os.Binder.clearCallingIdentity();
            try {
                long generation = kind == null ? -1 : CampusWidgets.privacyGeneration(context, kind);
                long group = kind != null && kind.isSchedule() ? new SessionCache(context).scheduleGroupId() : 0;
                List<WidgetContent> loaded = Collections.emptyList();
                if (kind != null && CampusWidgets.ownsInstance(context, kind, id)
                        && CampusWidgets.unavailable(context, kind) == null) {
                    try {
                        loaded = new CampusWidgets.Data(context).content(kind, CampusWidgets.alternative(context, id));
                    } catch (Exception ignored) {
                        loaded = Collections.singletonList(WidgetContent.missing());
                    }
                }
                state = new Snapshot(loaded, generation, group);
            } finally { android.os.Binder.restoreCallingIdentity(caller); }
        }

        @Override public void onDestroy() { state = new Snapshot(Collections.emptyList(), -1); }
        @Override public int getCount() { return state.rows.size(); }

        @Override public RemoteViews getViewAt(int position) {
            Snapshot current = state;
            if (kind == null || position < 0 || position >= current.rows.size()) return null;
            long caller = android.os.Binder.clearCallingIdentity();
            try {
                if (kind.personal && (current.generation != CampusWidgets.privacyGeneration(context, kind)
                        || CampusWidgets.unavailable(context, kind) != null)) return row(null);
                if (kind.isSchedule() && current.group != new SessionCache(context).scheduleGroupId()) return row(null);
                return row(current.rows.get(position));
            } finally { android.os.Binder.restoreCallingIdentity(caller); }
        }

        private RemoteViews row(WidgetContent data) {
            boolean dark = AppTheme.dark(context);
            RemoteViews view = new RemoteViews(context.getPackageName(), R.layout.widget_row);
            String body = data == null ? "" : WidgetContent.lines(data.detail, data.note);
            view.setTextViewText(R.id.widget_row_title, data == null ? "" : data.main);
            view.setTextViewText(R.id.widget_row_body, body);
            view.setViewVisibility(R.id.widget_row_body, body.isEmpty() ? View.GONE : View.VISIBLE);
            view.setTextColor(R.id.widget_row_title, data != null && data.heading
                    ? (dark ? 0xffb7d4ff : 0xff245a9b) : (dark ? 0xfff0f3f8 : 0xff192330));
            view.setTextColor(R.id.widget_row_body, dark ? 0xffc7d2e3 : 0xff455468);
            Intent click = new Intent();
            if (kind == CampusWidgets.Kind.SCHEDULE && data != null && !data.scheduleDate.isEmpty())
                click.putExtra(CampusWidgets.LESSON_DATE, data.scheduleDate);
            view.setOnClickFillInIntent(R.id.widget_row, click);
            return view;
        }

        @Override public RemoteViews getLoadingView() { return null; }
        @Override public int getViewTypeCount() { return 1; }
        @Override public long getItemId(int position) { return position; }
        @Override public boolean hasStableIds() { return false; }
    }

    private static final class Snapshot {
        final List<WidgetContent> rows;
        final long generation, group;

        Snapshot(List<WidgetContent> rows, long generation) { this(rows, generation, 0); }
        Snapshot(List<WidgetContent> rows, long generation, long group) {
            this.rows = rows; this.generation = generation; this.group = group;
        }
    }
}
