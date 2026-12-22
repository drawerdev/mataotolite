package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.model.AppEntry;
import io.github.drawerdev.musicplayer.lite.model.PlaylistItem;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure API 7+ Metro dark modal dialogs (action menu, playlist add/create/rename, confirm, hidden apps).
 */
public final class MetroDialogs {

    private MetroDialogs() {}

    public static final class ActionItem {
        public final String label;
        public final Runnable action;
        public final boolean accent;

        public ActionItem(String label, Runnable action) {
            this(label, action, false);
        }

        public ActionItem(String label, Runnable action, boolean accent) {
            this.label = label;
            this.action = action;
            this.accent = accent;
        }
    }

    public interface TextCallback {
        void onConfirm(String text);
    }

    public interface ChoiceCallback {
        void onSelected(int index);
    }

    private static Dialog createBackdropDialog(Context context, Theme theme, View content) {
        final Dialog dialog = new Dialog(context, android.R.style.Theme_Translucent_NoTitleBar);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        FrameLayout backdrop = new FrameLayout(context);
        backdrop.setBackgroundColor(0xB8000000);
        int pad = theme.dp(20f);
        backdrop.setPadding(pad, pad, pad, pad);
        backdrop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });

        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Theme.DIALOG_BG);
        bg.setStroke(Math.max(1, theme.dp(1f)), Theme.DIVIDER);
        box.setBackgroundDrawable(bg);
        int innerPad = theme.dp(18f);
        box.setPadding(innerPad, innerPad, innerPad, innerPad);
        box.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                // Consume clicks inside box
            }
        });
        box.addView(content, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int boxWidth = Math.min(theme.screenWidthPx - pad * 2, theme.dp(340f));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                boxWidth, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        backdrop.addView(box, lp);

        dialog.setContentView(backdrop);
        return dialog;
    }

    private static TextView makeTitle(Context context, Theme theme, String title) {
        TextView tv = new TextView(context);
        tv.setText(title);
        tv.setTypeface(theme.lightFont);
        tv.setTextColor(Theme.TEXT_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, theme.isCompact ? 20f : 24f);
        tv.setMaxLines(2);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    private static View makeButton(
            Context context,
            Theme theme,
            String label,
            int bgColor,
            int textColor,
            View.OnClickListener onClick
    ) {
        MetroTileView.PressFrame btn = new MetroTileView.PressFrame(context);
        btn.setBackgroundColor(bgColor);
        int padH = theme.dp(14f);
        int padV = theme.dp(10f);
        btn.setPadding(padH, padV, padH, padV);
        TextView tv = new TextView(context);
        tv.setText(label);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        tv.setTypeface(theme.boldFont);
        tv.setGravity(Gravity.CENTER);
        btn.addView(tv, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        btn.setOnClickListener(onClick);
        return btn;
    }

    public static void showActionMenu(
            Context context,
            Theme theme,
            String title,
            String subtitle,
            List<ActionItem> items,
            String cancelLabel
    ) {
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);

        body.addView(makeTitle(context, theme, title));
        if (subtitle != null && subtitle.length() > 0) {
            TextView sub = new TextView(context);
            sub.setText(subtitle);
            sub.setTextColor(Theme.TEXT_SECONDARY);
            sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            sub.setSingleLine(true);
            sub.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = theme.dp(2f);
            body.addView(sub, slp);
        }

        MetroTileView.addDivider(body, context, theme.dp(10f));

        ScrollView scroll = new ScrollView(context);
        Theme.disableFadingEdges(scroll);
        LinearLayout listCol = new LinearLayout(context);
        listCol.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(listCol);
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scrollLp.weight = 1f;
        body.addView(scroll, scrollLp);

        final Dialog[] holder = new Dialog[1];
        for (int i = 0; i < items.size(); i++) {
            final ActionItem item = items.get(i);
            MetroTileView.PressLinear row = new MetroTileView.PressLinear(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            int padV = theme.dp(11f);
            row.setPadding(theme.dp(4f), padV, theme.dp(4f), padV);
            TextView tv = new TextView(context);
            tv.setText(item.label);
            tv.setTextColor(item.accent ? theme.accentTextColor : Theme.TEXT_PRIMARY);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
            tv.setTypeface(theme.lightFont);
            row.addView(tv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (holder[0] != null) holder[0].dismiss();
                    if (item.action != null) item.action.run();
                }
            });
            listCol.addView(row);
        }

        View cancelBtn = makeButton(context, theme, cancelLabel, Theme.BUTTON_BG, Theme.TEXT_PRIMARY, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = theme.dp(10f);
        body.addView(cancelBtn, clp);

        holder[0] = createBackdropDialog(context, theme, body);
        holder[0].show();
    }

    public static void showChoiceDialog(
            Context context,
            Theme theme,
            String title,
            String[] labels,
            int checkedIndex,
            String cancelLabel,
            final ChoiceCallback callback
    ) {
        List<ActionItem> items = new ArrayList<ActionItem>(labels.length);
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            boolean sel = (i == checkedIndex);
            String prefix = sel ? "\u25B6 " : "";
            items.add(new ActionItem(prefix + labels[i], new Runnable() {
                @Override
                public void run() {
                    if (callback != null) callback.onSelected(idx);
                }
            }, sel));
        }
        showActionMenu(context, theme, title, null, items, cancelLabel);
    }

    public static void showTextInputDialog(
            Context context,
            Theme theme,
            Strings strings,
            String title,
            String hint,
            String initialValue,
            String confirmLabel,
            final TextCallback callback
    ) {
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(makeTitle(context, theme, title));

        final EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setTextColor(Theme.TEXT_PRIMARY);
        input.setHintTextColor(Theme.TEXT_MUTED);
        input.setHint(hint);
        if (initialValue != null) {
            input.setText(initialValue);
            input.setSelection(initialValue.length());
        }
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        GradientDrawable editBg = new GradientDrawable();
        editBg.setColor(Theme.FIELD_BG);
        editBg.setStroke(Math.max(1, theme.dp(1f)), theme.accentColor);
        input.setBackgroundDrawable(editBg);
        int ep = theme.dp(10f);
        input.setPadding(ep, ep, ep, ep);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.topMargin = theme.dp(12f);
        ilp.bottomMargin = theme.dp(14f);
        body.addView(input, ilp);

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        final Dialog[] holder = new Dialog[1];

        View cancelBtn = makeButton(context, theme, strings.cancel, Theme.BUTTON_BG, Theme.TEXT_PRIMARY, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp1.rightMargin = theme.dp(8f);
        btnRow.addView(cancelBtn, blp1);

        View okBtn = makeButton(context, theme, confirmLabel, theme.accentColor, theme.onAccentColor, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String txt = input.getText() != null ? input.getText().toString().trim() : "";
                if (holder[0] != null) holder[0].dismiss();
                if (callback != null && txt.length() > 0) {
                    callback.onConfirm(txt);
                }
            }
        });
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnRow.addView(okBtn, blp2);

        body.addView(btnRow);
        holder[0] = createBackdropDialog(context, theme, body);
        holder[0].show();
    }

    public static void showConfirmDialog(
            Context context,
            Theme theme,
            Strings strings,
            String title,
            String message,
            String confirmLabel,
            final Runnable onConfirm
    ) {
        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        body.addView(makeTitle(context, theme, title));

        if (message != null && message.length() > 0) {
            TextView msg = new TextView(context);
            msg.setText(message);
            msg.setTextColor(Theme.TEXT_SECONDARY);
            msg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            mlp.topMargin = theme.dp(10f);
            mlp.bottomMargin = theme.dp(16f);
            body.addView(msg, mlp);
        }

        LinearLayout btnRow = new LinearLayout(context);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        final Dialog[] holder = new Dialog[1];

        View cancelBtn = makeButton(context, theme, strings.cancel, Theme.BUTTON_BG, Theme.TEXT_PRIMARY, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
            }
        });
        LinearLayout.LayoutParams blp1 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        blp1.rightMargin = theme.dp(8f);
        btnRow.addView(cancelBtn, blp1);

        View okBtn = makeButton(context, theme, confirmLabel, theme.accentColor, theme.onAccentColor, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (holder[0] != null) holder[0].dismiss();
                if (onConfirm != null) onConfirm.run();
            }
        });
        LinearLayout.LayoutParams blp2 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnRow.addView(okBtn, blp2);

        body.addView(btnRow);
        holder[0] = createBackdropDialog(context, theme, body);
        holder[0].show();
    }

    public static void showAddToPlaylistDialog(final Context context, final AppState appState, final Song song) {
        final Strings s = appState.strings;
        if (song == null || song.isDemo) {
            Toast.makeText(context, s.demoTrackNotPlayable, Toast.LENGTH_SHORT).show();
            return;
        }
        List<ActionItem> items = new ArrayList<ActionItem>();
        items.add(new ActionItem("+ " + s.newPlaylist, new Runnable() {
            @Override
            public void run() {
                showTextInputDialog(context, appState.theme, s, s.newPlaylist, s.playlistNameHint, "", s.create, new TextCallback() {
                    @Override
                    public void onConfirm(String text) {
                        PlaylistItem created = appState.createUserPlaylist(text, song);
                        if (created != null) {
                            Toast.makeText(context, String.format(s.addedToPlaylist, created.name), Toast.LENGTH_SHORT).show();
                        }
                    }
                });
            }
        }, true));

        for (int i = 0; i < appState.allPlaylists.size(); i++) {
            final PlaylistItem pl = appState.allPlaylists.get(i);
            if (!pl.isUser) continue;
            items.add(new ActionItem(pl.name, new Runnable() {
                @Override
                public void run() {
                    int res = appState.addSongToPlaylist(pl.id, song);
                    if (res == 1) {
                        Toast.makeText(context, String.format(s.addedToPlaylist, pl.name), Toast.LENGTH_SHORT).show();
                    } else if (res == 0) {
                        Toast.makeText(context, String.format(s.alreadyInPlaylist, pl.name), Toast.LENGTH_SHORT).show();
                    }
                }
            }));
        }

        showActionMenu(context, appState.theme, s.addToPlaylist, song.title, items, s.cancel);
    }

    public static void showHiddenAppsDialog(final Context context, final AppState appState) {
        Strings s = appState.strings;
        List<AppEntry> hidden = appState.getHiddenAppEntries();
        if (hidden.isEmpty()) {
            showConfirmDialog(context, appState.theme, s, s.hiddenAppsFolder, s.hiddenAppsHint, s.done, null);
            return;
        }
        List<ActionItem> items = new ArrayList<ActionItem>(hidden.size());
        for (int i = 0; i < hidden.size(); i++) {
            final AppEntry entry = hidden.get(i);
            items.add(new ActionItem(s.unhideApp + ": " + entry.label, new Runnable() {
                @Override
                public void run() {
                    appState.unhideApp(entry.getKey());
                }
            }));
        }
        showActionMenu(context, appState.theme, s.hiddenAppsFolder, s.hiddenAppsHint, items, s.back);
    }
}
