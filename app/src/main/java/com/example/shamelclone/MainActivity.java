package com.example.shamelclone;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Generic M3U player UI (phones and Android TV). It ships with no content: add your own playlist. */
public class MainActivity extends Activity {
    private static final int REQ_PICK = 42;
    private static final String PREFS = "shamel", KEY_URL = "playlist_url", CACHE = "playlist.m3u";
    private static final String[] TABS = {"الكل", "مباشر", "أفلام", "مسلسلات", "الإعدادات"};

    private final int bg = Color.rgb(16, 19, 27), card = Color.rgb(31, 37, 49), accent = Color.rgb(229, 57, 53);

    private final List<Channel> all = new ArrayList<>();
    private final List<Channel> shown = new ArrayList<>();
    private ArrayAdapter<Channel> adapter;
    private ListView list;
    private LinearLayout browsePanel, settingsPanel;
    private EditText search, urlField;
    private TextView status;
    private final Button[] tabButtons = new Button[TABS.length];
    private int tab = 0;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().getDecorView().setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);

        TextView header = label("شامل TV", 26, Color.WHITE, true);
        header.setGravity(Gravity.CENTER);
        header.setPadding(dp(16), dp(16), dp(16), dp(8));
        root.addView(header);

        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(dp(8), 0, dp(8), dp(8));
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            Button b = button(TABS[i]);
            b.setOnClickListener(v -> selectTab(idx));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1);
            lp.setMargins(dp(3), 0, dp(3), 0);
            nav.addView(b, lp);
            tabButtons[i] = b;
        }
        root.addView(nav);

        status = label("", 14, Color.LTGRAY, false);
        status.setPadding(dp(16), 0, dp(16), dp(6));
        root.addView(status);

        // Browse panel: search + list
        browsePanel = new LinearLayout(this);
        browsePanel.setOrientation(LinearLayout.VERTICAL);
        search = edit("بحث…");
        search.setSingleLine(true);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) { refresh(); }
        });
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.setMargins(dp(16), 0, dp(16), dp(8));
        browsePanel.addView(search, sp);

        list = new ListView(this);
        list.setDivider(new ColorDrawable(bg));
        list.setDividerHeight(dp(6));
        list.setSelector(new ColorDrawable(0x66E53935));
        list.setDrawSelectorOnTop(true);
        list.setPadding(dp(16), 0, dp(16), dp(16));
        list.setClipToPadding(false);
        adapter = new ArrayAdapter<Channel>(this, 0, shown) {
            @Override public View getView(int pos, View convert, ViewGroup parent) {
                LinearLayout row;
                if (convert instanceof LinearLayout) {
                    row = (LinearLayout) convert;
                } else {
                    row = new LinearLayout(getContext());
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setBackgroundColor(card);
                    row.setPadding(dp(16), dp(12), dp(16), dp(12));
                    row.addView(label("", 17, Color.WHITE, true));
                    row.addView(label("", 12, Color.LTGRAY, false));
                }
                Channel c = getItem(pos);
                ((TextView) row.getChildAt(0)).setText(c.name);
                TextView sub = (TextView) row.getChildAt(1);
                sub.setText(c.group.isEmpty() ? typeName(c.type) : c.group + " • " + typeName(c.type));
                return row;
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> {
            PlayerActivity.queue = new ArrayList<>(shown);
            PlayerActivity.startIndex = pos;
            startActivity(new Intent(this, PlayerActivity.class));
        });
        browsePanel.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(browsePanel, new LinearLayout.LayoutParams(-1, 0, 1));

        // Settings panel
        settingsPanel = new LinearLayout(this);
        settingsPanel.setOrientation(LinearLayout.VERTICAL);
        settingsPanel.setPadding(dp(16), dp(8), dp(16), dp(16));
        settingsPanel.addView(label("رابط قائمة التشغيل (M3U / M3U8)", 16, Color.WHITE, true));
        urlField = edit("https://example.com/list.m3u");
        urlField.setSingleLine(true);
        urlField.setImeOptions(EditorInfo.IME_ACTION_GO);
        urlField.setText(getSharedPreferences(PREFS, MODE_PRIVATE).getString(KEY_URL, ""));
        settingsPanel.addView(urlField, new LinearLayout.LayoutParams(-1, -2));
        Button load = button("تحميل القائمة");
        load.setOnClickListener(v -> loadFromUrl(urlField.getText().toString().trim()));
        Button pick = button("اختيار ملف من الجهاز");
        pick.setOnClickListener(v -> pickFile());
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(48));
        bp.setMargins(0, dp(10), 0, 0);
        settingsPanel.addView(load, bp);
        settingsPanel.addView(pick, bp);
        TextView note = label("التطبيق لا يتضمن أي قنوات أو محتوى. أضف قائمة تملك حق استخدامها من مزوّدك.", 13, Color.LTGRAY, false);
        note.setPadding(0, dp(16), 0, 0);
        settingsPanel.addView(note);
        root.addView(settingsPanel, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(root);
        selectTab(0);

        File cache = new File(getFilesDir(), CACHE);
        if (cache.exists()) loadFile(cache, false);
        else { setStatus("لا توجد قائمة بعد. افتح «الإعدادات» وأضف رابط M3U."); selectTab(4); }
    }

    // ---------- UI helpers ----------
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView label(String text, int sp, int color, boolean bold) {
        TextView v = new TextView(this);
        v.setText(text); v.setTextSize(sp); v.setTextColor(color);
        if (bold) v.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return v;
    }

    private EditText edit(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setHintTextColor(Color.GRAY); e.setTextColor(Color.WHITE);
        e.setBackgroundColor(card); e.setPadding(dp(12), dp(10), dp(12), dp(10));
        e.setTextSize(15);
        return e;
    }

    private Button button(String text) {
        Button b = new Button(this);
        b.setText(text); b.setTextSize(13); b.setTextColor(Color.WHITE);
        b.setAllCaps(false); b.setFocusable(true);
        b.setBackground(buttonBg(false));
        b.setOnFocusChangeListener((v, focused) -> {
            if (v instanceof Button) {
                boolean selected = false;
                for (int i = 0; i < tabButtons.length; i++) if (tabButtons[i] == v) selected = (i == tab);
                v.setBackground(buttonBg(focused || selected));
            }
        });
        return b;
    }

    private StateListDrawable buttonBg(boolean strong) {
        GradientDrawable on = new GradientDrawable(); on.setColor(accent); on.setCornerRadius(dp(8));
        GradientDrawable off = new GradientDrawable(); off.setColor(Color.rgb(60, 66, 80)); off.setCornerRadius(dp(8));
        GradientDrawable border = new GradientDrawable(); border.setColor(accent); border.setCornerRadius(dp(8)); border.setStroke(dp(3), Color.WHITE);
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, border);
        s.addState(new int[]{android.R.attr.state_pressed}, border);
        s.addState(new int[]{}, strong ? on : off);
        return s;
    }

    private static String typeName(int t) {
        return t == Channel.MOVIE ? "فيلم" : t == Channel.SERIES ? "مسلسل" : "مباشر";
    }

    private void setStatus(String s) { status.setText(s); }

    // ---------- Tabs / filtering ----------
    private void selectTab(int idx) {
        tab = idx;
        for (int i = 0; i < tabButtons.length; i++) tabButtons[i].setBackground(buttonBg(i == idx));
        boolean settings = idx == TABS.length - 1;
        settingsPanel.setVisibility(settings ? View.VISIBLE : View.GONE);
        browsePanel.setVisibility(settings ? View.GONE : View.VISIBLE);
        if (!settings) refresh();
    }

    private void refresh() {
        String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        shown.clear();
        for (Channel c : all) {
            if (tab == 1 && c.type != Channel.LIVE) continue;
            if (tab == 2 && c.type != Channel.MOVIE) continue;
            if (tab == 3 && c.type != Channel.SERIES) continue;
            if (!q.isEmpty() && !c.name.toLowerCase(Locale.ROOT).contains(q)
                    && !c.group.toLowerCase(Locale.ROOT).contains(q)) continue;
            shown.add(c);
        }
        adapter.notifyDataSetChanged();
        if (!all.isEmpty()) setStatus(shown.size() + " عنصر من أصل " + all.size());
    }

    // ---------- Loading playlists ----------
    private void loadFromUrl(String url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            setStatus("الرابط غير صالح. يجب أن يبدأ بـ http:// أو https://");
            return;
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_URL, url).apply();
        setStatus("جارٍ تحميل القائمة…");
        new Thread(() -> {
            try {
                File tmp = new File(getFilesDir(), CACHE + ".tmp");
                download(url, tmp);
                File cache = new File(getFilesDir(), CACHE);
                if (!tmp.renameTo(cache)) { copy(tmp, cache); tmp.delete(); }
                runOnUiThread(() -> loadFile(cache, true));
            } catch (Exception e) {
                runOnUiThread(() -> setStatus("فشل التحميل: " + e.getMessage()));
            }
        }).start();
    }

    private void download(String url, File dest) throws Exception {
        String current = url;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(current).openConnection();
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 11) ShamelProject/1.1");
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new Exception("إعادة توجيه بدون وجهة");
                current = new URL(new URL(current), loc).toString();
                continue;
            }
            if (code != 200) { c.disconnect(); throw new Exception("رمز الخادم " + code); }
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(dest)) {
                pipe(in, out);
            } finally { c.disconnect(); }
            return;
        }
        throw new Exception("عدد كبير من إعادات التوجيه");
    }

    private static void pipe(InputStream in, OutputStream out) throws Exception {
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
    }

    private static void copy(File from, File to) throws Exception {
        try (InputStream in = new FileInputStream(from); OutputStream out = new FileOutputStream(to)) { pipe(in, out); }
    }

    private void pickFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try { startActivityForResult(i, REQ_PICK); }
        catch (Exception e) { setStatus("لا يوجد تطبيق لاختيار الملفات على هذا الجهاز. استخدم الرابط."); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        setStatus("جارٍ قراءة الملف…");
        new Thread(() -> {
            try {
                File cache = new File(getFilesDir(), CACHE);
                try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(cache)) {
                    if (in == null) throw new Exception("تعذّر فتح الملف");
                    pipe(in, out);
                }
                runOnUiThread(() -> loadFile(cache, true));
            } catch (Exception e) {
                runOnUiThread(() -> setStatus("فشلت القراءة: " + e.getMessage()));
            }
        }).start();
    }

    private void loadFile(File f, boolean openList) {
        new Thread(() -> {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                List<Channel> parsed = M3uParser.parse(r);
                runOnUiThread(() -> {
                    all.clear(); all.addAll(parsed);
                    if (all.isEmpty()) {
                        setStatus("لم يتم العثور على قنوات في الملف. تأكد أنه بصيغة M3U.");
                    } else {
                        search.setText("");
                        selectTab(openList ? 0 : tab == TABS.length - 1 ? 0 : tab);
                        if (openList) list.requestFocus();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> setStatus("خطأ في قراءة القائمة: " + e.getMessage()));
            }
        }).start();
    }
}
