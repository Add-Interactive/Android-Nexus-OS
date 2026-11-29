package com.addinteractive.nexusos;

import android.graphics.Color;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** GRID DECK mode (v0.7): the speed mode. No sphere, no core — a clean
 *  holographic full-screen grid of every launchable app (icon + label
 *  tiles), with a search field at the top that filters live as you
 *  type. Tap a tile to launch. Built for the moment you just want the
 *  app NOW. */
public class GridDeckView extends LinearLayout {
    private final MainActivity host;
    private final GridAdapter adapter;
    private final EditText filter;

    public GridDeckView(MainActivity host) {
        super(host);
        this.host = host;
        setOrientation(VERTICAL);
        setBackgroundColor(Color.argb(178, 1, 10, 14));
        setPadding(dp(10), dp(8), dp(10), dp(6));

        filter = new EditText(host);
        filter.setHint("⌕ filter apps…");
        filter.setHintTextColor(MainActivity.DIM);
        filter.setTextColor(MainActivity.PALE);
        filter.setTextSize(13);
        filter.setSingleLine(true);
        filter.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        filter.setBackgroundColor(Color.argb(120, 1, 24, 30));
        filter.setPadding(dp(10), dp(6), dp(10), dp(6));
        addView(filter, new LayoutParams(-1, -2));

        GridView gv = new GridView(host);
        gv.setNumColumns(GridView.AUTO_FIT);
        gv.setColumnWidth(dp(86));
        gv.setVerticalSpacing(dp(12));
        gv.setHorizontalSpacing(dp(8));
        gv.setPadding(0, dp(10), 0, dp(4));
        gv.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        adapter = new GridAdapter();
        gv.setAdapter(adapter);
        gv.setOnItemClickListener((p, v, pos, id) -> {
            MainActivity.AppEntry e = adapter.item(pos);
            if (e != null) host.launch(e);
        });
        addView(gv, new LayoutParams(-1, 0, 1));

        filter.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) { }
            public void onTextChanged(CharSequence s, int st, int b, int c) { }
            public void afterTextChanged(Editable s) { adapter.setFilter(s.toString()); }
        });
    }

    private int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    /** Mode entered: reload from the host's app list (it rescans on
     *  resume) and re-apply the current filter text. */
    public void setActive(boolean on) {
        if (on) adapter.refresh();
    }

    class GridAdapter extends BaseAdapter {
        private List<MainActivity.AppEntry> shown = new ArrayList<>();
        private String q = "";

        void refresh() {
            shown = new ArrayList<>();
            String needle = q.toLowerCase(Locale.US).trim();
            for (MainActivity.AppEntry e : host.appList()) {
                if (needle.isEmpty() || e.label.toLowerCase(Locale.US).contains(needle)) shown.add(e);
            }
            notifyDataSetChanged();
        }

        void setFilter(String s) { q = s == null ? "" : s; refresh(); }

        MainActivity.AppEntry item(int pos) {
            return pos >= 0 && pos < shown.size() ? shown.get(pos) : null;
        }

        public int getCount() { return shown.size(); }
        public Object getItem(int i) { return shown.get(i); }
        public long getItemId(int i) { return i; }

        public View getView(int pos, View cv, ViewGroup parent) {
            LinearLayout cell;
            ImageView iv;
            TextView lab;
            if (cv instanceof LinearLayout) {
                cell = (LinearLayout) cv;
                iv = (ImageView) cell.getChildAt(0);
                lab = (TextView) cell.getChildAt(1);
            } else {
                cell = new LinearLayout(host);
                cell.setOrientation(VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(dp(4), dp(7), dp(4), dp(5));
                cell.setBackgroundColor(Color.argb(52, 0, 229, 255));
                iv = new ImageView(host);
                cell.addView(iv, new LayoutParams(dp(48), dp(48)));
                lab = new TextView(host);
                lab.setTextSize(10);
                lab.setTextColor(MainActivity.PALE);
                lab.setGravity(Gravity.CENTER);
                lab.setMaxLines(1);
                lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
                lab.setPadding(0, dp(4), 0, 0);
                cell.addView(lab, new LayoutParams(-1, -2));
            }
            MainActivity.AppEntry e = shown.get(pos);
            iv.setImageDrawable(e.icon);
            lab.setText(e.label);
            return cell;
        }
    }
}
