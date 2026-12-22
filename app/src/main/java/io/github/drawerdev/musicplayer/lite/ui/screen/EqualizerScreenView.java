package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.player.EqualizerHelper;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.Map;

/**
 * 5-band Equalizer screen (API 9+) with custom Canvas vertical sliders (zero View.setRotation).
 */
public final class EqualizerScreenView extends LinearLayout {

    private final AppState appState;
    private final Runnable onBack;
    private final LinearLayout body;
    private TextView enableToggleText;
    private LinearLayout presetWrap;
    private LinearLayout bandsRow;
    private TextView resetBtn;
    private VerticalBandSliderView[] sliders;
    private TextView[] valueLabels;

    public EqualizerScreenView(Context context, AppState appState, final Runnable onBack) {
        super(context);
        this.appState = appState;
        this.onBack = onBack;
        setOrientation(VERTICAL);

        Theme t = appState.theme;
        Strings s = appState.strings;
        setPadding(0, t.statusBarHeightPx, 0, 0);

        LinearLayout topBar = new LinearLayout(context);
        topBar.setOrientation(HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(t.dp(6f), t.dp(6f), t.pageMarginPx, t.dp(4f));

        MetroTileView.PressFrame backBtn = new MetroTileView.PressFrame(context);
        backBtn.addView(new MetroTileView.IconView(context, MetroTileView.IconView.BACK, Theme.TEXT_PRIMARY));
        int btnSz = t.dp(42f);
        backBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onBack != null) onBack.run();
            }
        });
        topBar.addView(backBtn, new LayoutParams(btnSz, btnSz));

        TextView title = new TextView(context);
        title.setText(s.equalizer);
        title.setTypeface(t.lightFont);
        title.setTextColor(Theme.TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.detailTitleSp);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        title.setIncludeFontPadding(false);
        title.setPadding(t.dp(6f), 0, 0, 0);
        topBar.addView(title, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        addView(topBar);

        ScrollView scroll = new ScrollView(context);
        Theme.disableFadingEdges(scroll);
        body = new LinearLayout(context);
        body.setOrientation(VERTICAL);
        body.setPadding(t.pageMarginPx, t.dp(8f), t.pageMarginPx, t.dp(24f));
        scroll.addView(body);
        addView(scroll, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildUi();
        refresh();
    }

    private void buildUi() {
        Context ctx = getContext();
        Theme t = appState.theme;
        Strings s = appState.strings;

        // Enable toggle row
        LinearLayout enableRow = new LinearLayout(ctx);
        enableRow.setOrientation(HORIZONTAL);
        enableRow.setGravity(Gravity.CENTER_VERTICAL);
        enableRow.setPadding(0, t.dp(6f), 0, t.dp(10f));

        TextView enableLbl = new TextView(ctx);
        enableLbl.setText(s.enableEqualizer);
        enableLbl.setTextColor(Theme.TEXT_PRIMARY);
        enableLbl.setTypeface(t.lightFont);
        enableLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        enableRow.addView(enableLbl, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        enableToggleText = new TextView(ctx);
        enableToggleText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        enableToggleText.setTypeface(t.boldFont);
        enableToggleText.setPadding(t.dp(12f), t.dp(6f), t.dp(12f), t.dp(6f));
        enableRow.addView(enableToggleText);
        enableRow.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.setEqEnabled(!appState.eqEnabled);
            }
        });
        body.addView(enableRow);

        TextView presetHdr = new TextView(ctx);
        presetHdr.setText(s.preset);
        presetHdr.setTextColor(Theme.TEXT_SECONDARY);
        presetHdr.setTypeface(t.lightFont);
        presetHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        presetHdr.setPadding(0, t.dp(4f), 0, t.dp(6f));
        body.addView(presetHdr);

        presetWrap = new LinearLayout(ctx);
        presetWrap.setOrientation(VERTICAL);
        body.addView(presetWrap);

        TextView bandsHdr = new TextView(ctx);
        bandsHdr.setText(s.bands);
        bandsHdr.setTextColor(Theme.TEXT_SECONDARY);
        bandsHdr.setTypeface(t.lightFont);
        bandsHdr.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        bandsHdr.setPadding(0, t.dp(14f), 0, t.dp(8f));
        body.addView(bandsHdr);

        EqualizerHelper.Metadata meta = appState.eqMetadata;
        if (meta == null) {
            try {
                meta = EqualizerHelper.loadMetadata();
                appState.eqMetadata = meta;
            } catch (Throwable ignored) {
            }
        }
        int bandCount = meta != null ? meta.bandCount : 5;
        final int minMb = meta != null ? meta.minLevelMb : -1500;
        final int maxMb = meta != null ? meta.maxLevelMb : 1500;
        int[] freqs = meta != null ? meta.centerFreqsHz : new int[]{60, 230, 910, 3600, 14000};

        bandsRow = new LinearLayout(ctx);
        bandsRow.setOrientation(HORIZONTAL);
        sliders = new VerticalBandSliderView[bandCount];
        valueLabels = new TextView[bandCount];
        int sliderH = t.dp(t.isCompact ? 130f : 170f);

        for (int i = 0; i < bandCount; i++) {
            final int bandIdx = i;
            LinearLayout col = new LinearLayout(ctx);
            col.setOrientation(VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);

            TextView valTv = new TextView(ctx);
            valTv.setTextColor(Theme.TEXT_SECONDARY);
            valTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            valTv.setGravity(Gravity.CENTER);
            valueLabels[i] = valTv;
            col.addView(valTv);

            VerticalBandSliderView slider = new VerticalBandSliderView(ctx, minMb, maxMb);
            slider.setOnChangeListener(new VerticalBandSliderView.OnLevelChangeListener() {
                @Override
                public void onLevelChanged(int levelMb, boolean fromUser) {
                    updateBandLabel(bandIdx, levelMb);
                    if (fromUser) {
                        appState.setEqBandLevel(bandIdx, levelMb);
                    }
                }
            });
            sliders[i] = slider;
            col.addView(slider, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sliderH));

            TextView freqTv = new TextView(ctx);
            freqTv.setText(formatFreq(i < freqs.length ? freqs[i] : 1000));
            freqTv.setTextColor(Theme.TEXT_MUTED);
            freqTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            freqTv.setGravity(Gravity.CENTER);
            col.addView(freqTv);

            bandsRow.addView(col, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        body.addView(bandsRow);

        MetroTileView.PressFrame resetFrame = new MetroTileView.PressFrame(ctx);
        resetFrame.setBackgroundColor(Theme.TILE_BG);
        resetFrame.setPadding(t.dp(14f), t.dp(10f), t.dp(14f), t.dp(10f));
        resetBtn = new TextView(ctx);
        resetBtn.setText(s.reset);
        resetBtn.setTextColor(Theme.TEXT_PRIMARY);
        resetBtn.setTypeface(t.boldFont);
        resetBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        resetBtn.setGravity(Gravity.CENTER);
        resetFrame.addView(resetBtn);
        resetFrame.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.resetEqCustomLevels();
            }
        });
        LayoutParams rlp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = t.dp(14f);
        body.addView(resetFrame, rlp);
    }

    public void refresh() {
        Theme t = appState.theme;
        Strings s = appState.strings;
        boolean on = appState.eqEnabled;
        enableToggleText.setText(on ? "ON" : "OFF");
        enableToggleText.setBackgroundColor(on ? appState.accentColor : Theme.BUTTON_BG);
        enableToggleText.setTextColor(on ? appState.onAccentColor : Theme.TEXT_SECONDARY);

        // Build 3-per-row preset chips
        presetWrap.removeAllViews();
        EqualizerHelper.Metadata meta = appState.eqMetadata;
        String[] presets = meta != null ? meta.presetNames : new String[]{"Normal", "Rock", "Pop", "Jazz", "Flat"};
        int totalChips = presets.length + 1; // + Custom
        int perRow = t.isCompact ? 3 : 4;
        int gap = t.dp(4f);
        Context ctx = getContext();

        for (int i = 0; i < totalChips; i += perRow) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(HORIZONTAL);
            for (int c = 0; c < perRow; c++) {
                int idx = i + c;
                if (idx < totalChips) {
                    final boolean isCustom = (idx == presets.length);
                    final int presetIdx = isCustom ? -1 : idx;
                    String label = isCustom ? s.presetCustom : presets[idx];
                    boolean selected = (appState.eqPreset == presetIdx);

                    MetroTileView.PressFrame chip = new MetroTileView.PressFrame(ctx);
                    chip.setBackgroundColor(selected ? appState.accentColor : Theme.TILE_BG);
                    chip.setPadding(t.dp(6f), t.dp(7f), t.dp(6f), t.dp(7f));
                    TextView tv = new TextView(ctx);
                    tv.setText(label);
                    tv.setTextColor(selected ? appState.onAccentColor : Theme.TEXT_PRIMARY);
                    tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
                    tv.setSingleLine(true);
                    tv.setEllipsize(TextUtils.TruncateAt.END);
                    tv.setGravity(Gravity.CENTER);
                    chip.addView(tv);
                    chip.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            appState.setEqPreset(presetIdx);
                        }
                    });
                    LayoutParams clp = new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    if (c < perRow - 1) clp.rightMargin = gap;
                    row.addView(chip, clp);
                } else {
                    View sp = new View(ctx);
                    LayoutParams slp = new LayoutParams(0, 1, 1f);
                    if (c < perRow - 1) slp.rightMargin = gap;
                    row.addView(sp, slp);
                }
            }
            LayoutParams rlp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = gap;
            presetWrap.addView(row, rlp);
        }

        Map<Integer, Integer> customMap = appState.getEqCustomLevelsMap();
        for (int i = 0; i < sliders.length; i++) {
            Integer val = customMap.get(i);
            int level = (appState.eqPreset < 0 && val != null) ? val : 0;
            sliders[i].setAccentColor(appState.accentColor);
            sliders[i].setEnabledState(on);
            sliders[i].setLevel(level);
            updateBandLabel(i, level);
        }
    }

    private void updateBandLabel(int idx, int levelMb) {
        if (idx >= 0 && idx < valueLabels.length) {
            int db = Math.round(levelMb / 100f);
            valueLabels[idx].setText((db > 0 ? "+" : "") + db + "dB");
        }
    }

    private static String formatFreq(int hz) {
        if (hz >= 1000) {
            float khz = hz / 1000f;
            if (Math.abs(khz - Math.round(khz)) < 0.05f) {
                return Math.round(khz) + "k";
            }
            return String.format(java.util.Locale.US, "%.1fk", khz);
        }
        return hz + "Hz";
    }

    /** Custom vertical band slider drawn with Canvas (API 7+ safe, no View.setRotation). */
    public static final class VerticalBandSliderView extends View {
        public interface OnLevelChangeListener {
            void onLevelChanged(int levelMb, boolean fromUser);
        }

        private final int minMb;
        private final int maxMb;
        private int levelMb = 0;
        private int accentColor = Theme.DEFAULT_ACCENT;
        private boolean active = false;
        private OnLevelChangeListener listener;

        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        public VerticalBandSliderView(Context context, int minMb, int maxMb) {
            super(context);
            this.minMb = minMb;
            this.maxMb = maxMb;
            trackPaint.setColor(Theme.DIVIDER);
        }

        public void setOnChangeListener(OnLevelChangeListener listener) {
            this.listener = listener;
        }

        public void setAccentColor(int color) {
            this.accentColor = color;
            invalidate();
        }

        public void setEnabledState(boolean enabled) {
            this.active = enabled;
            invalidate();
        }

        public void setLevel(int mb) {
            this.levelMb = Math.max(minMb, Math.min(maxMb, mb));
            invalidate();
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int action = event.getAction() & MotionEvent.ACTION_MASK;
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE || action == MotionEvent.ACTION_UP) {
                if (getParent() != null) {
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                int h = Math.max(1, getHeight());
                int pad = Math.max(8, h / 12);
                float usable = Math.max(1f, h - pad * 2);
                float norm = 1f - ((event.getY() - pad) / usable);
                norm = Math.max(0f, Math.min(1f, norm));
                int nextMb = Math.round(minMb + norm * (maxMb - minMb));
                if (nextMb != levelMb) {
                    levelMb = nextMb;
                    invalidate();
                    if (listener != null) {
                        listener.onLevelChanged(levelMb, true);
                    }
                }
                return true;
            }
            return super.onTouchEvent(event);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float cx = w * 0.5f;
            float pad = Math.max(10f, h * 0.08f);
            float top = pad;
            float bottom = h - pad;
            float range = Math.max(1f, bottom - top);

            float norm = (float) (levelMb - minMb) / Math.max(1, (maxMb - minMb));
            float thumbY = bottom - norm * range;
            float zeroNorm = (float) (0 - minMb) / Math.max(1, (maxMb - minMb));
            float zeroY = bottom - zeroNorm * range;

            float barHalfW = Math.max(2f, w * 0.06f);
            canvas.drawRect(cx - barHalfW, top, cx + barHalfW, bottom, trackPaint);

            fillPaint.setColor(active ? accentColor : Theme.TEXT_MUTED);
            canvas.drawRect(cx - barHalfW, Math.min(zeroY, thumbY), cx + barHalfW, Math.max(zeroY, thumbY), fillPaint);

            thumbPaint.setColor(active ? Theme.TEXT_PRIMARY : Theme.TEXT_SECONDARY);
            float thumbHalfW = Math.max(10f, w * 0.28f);
            float thumbHalfH = Math.max(4f, h * 0.03f);
            canvas.drawRect(cx - thumbHalfW, thumbY - thumbHalfH, cx + thumbHalfW, thumbY + thumbHalfH, thumbPaint);
        }
    }
}
