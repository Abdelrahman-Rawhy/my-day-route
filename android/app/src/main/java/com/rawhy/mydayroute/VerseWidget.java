package com.rawhy.mydayroute;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;
import android.util.TypedValue;
import android.widget.RemoteViews;
import java.util.Calendar;
import org.json.JSONArray;
import org.json.JSONObject;

/** Verse of the day: the app sends the next 7 days' verses; the widget shows today's and opens it in the Mushaf. */
public class VerseWidget extends AppWidgetProvider {
    private static final RouteWidgetBase.Variant[] VARIANTS = {
        new RouteWidgetBase.Variant(R.layout.widget_vod, 200f, 100f, 16),
        new RouteWidgetBase.Variant(R.layout.widget_vod, 250f, 180f, 20),
        new RouteWidgetBase.Variant(R.layout.widget_vod, 300f, 260f, 24),
    };

    static final String[][] DHIKR = {
        { "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ", "كلمتان خفيفتان على اللسان، ثقيلتان في الميزان (متفق عليه)" },
        { "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ", "كنز من كنوز الجنة (متفق عليه)" },
        { "سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ", "أحب الكلام إلى الله (رواه مسلم)" },
        { "أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ", "كان النبي ﷺ يقولها أكثر من سبعين مرة في اليوم (رواه البخاري)" },
        { "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ", "من صلّى عليّ صلاة صلّى الله عليه بها عشرًا (رواه مسلم)" },
        { "لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ", "متفق عليه" },
        { "حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ، عَلَيْهِ تَوَكَّلْتُ وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ", "سورة التوبة 129" },
        { "رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ ﷺ نَبِيًّا", "رواه أبو داود" },
    };

    private RemoteViews build(Context ctx, RouteWidgetBase.Variant v, JSONObject data, int wid) {
        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_vod);
        WidgetKit.applyStyle(ctx, rv, R.id.w_root, data, false, wid);
        int c = ClockWidget.textColor(data), soft = (c & 0x00FFFFFF) | 0xB3000000;
        String key = WidgetKit.todayKey(), txt = "", ref = "";
        JSONArray a = data.optJSONArray("vod");
        if (a != null) for (int i = 0; i < a.length(); i++) {
            JSONArray x = a.optJSONArray(i);
            if (x != null && key.equals(x.optString(0))) { txt = x.optString(1); ref = x.optString(2); break; }
        }
        if (txt.length() == 0) { txt = RouteWidgetBase.L(data, "vodOpen", "Open Yawmi to load the verse of the day"); ref = ""; }
        rv.setTextViewText(R.id.wv_l, RouteWidgetBase.L(data, "vod", "Verse of the day"));
        rv.setTextViewText(R.id.wv_t, "\u2067﴿" + txt + "﴾\u2069");
        rv.setTextViewText(R.id.wv_r, ref);
        rv.setTextViewTextSize(R.id.wv_t, TypedValue.COMPLEX_UNIT_SP, v.ids.iterator().next());
        rv.setTextColor(R.id.wv_t, c);
        rv.setTextColor(R.id.wv_l, soft);
        rv.setTextColor(R.id.wv_r, soft);
        // v181: the widget fades between the verse and a dhikr of the day every 12 seconds (ViewFlipper)
        String[] dk = DHIKR[Calendar.getInstance().get(Calendar.DAY_OF_YEAR) % DHIKR.length];
        rv.setTextViewText(R.id.wv_l2, RouteWidgetBase.L(data, "dhikrDay", data.optBoolean("rtl") ? "ذكر اليوم" : "Dhikr of the day"));
        rv.setTextViewText(R.id.wv_t2, dk[0]);
        rv.setTextViewText(R.id.wv_r2, dk[1]);
        rv.setTextViewTextSize(R.id.wv_t2, TypedValue.COMPLEX_UNIT_SP, v.ids.iterator().next());
        rv.setTextColor(R.id.wv_t2, c);
        rv.setTextColor(R.id.wv_l2, soft);
        rv.setTextColor(R.id.wv_r2, soft);
        rv.setOnClickPendingIntent(R.id.w_root, WidgetKit.open(ctx, "vod", 2630));
        return rv;
    }

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        JSONObject data = WidgetKit.data(ctx);
        for (int id : ids) { final int wid = id; mgr.updateAppWidget(id, RouteWidgetBase.responsive(VARIANTS, v -> build(ctx, v, data, wid), mgr, id)); }
        Calendar m = Calendar.getInstance();
        m.add(Calendar.DAY_OF_MONTH, 1);
        m.set(Calendar.HOUR_OF_DAY, 0); m.set(Calendar.MINUTE, 0); m.set(Calendar.SECOND, 30); m.set(Calendar.MILLISECOND, 0);
        DayWidget.scheduleNext(ctx, VerseWidget.class, 2631, m.getTimeInMillis());
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle o) { onUpdate(ctx, mgr, new int[] { id }); }
}
