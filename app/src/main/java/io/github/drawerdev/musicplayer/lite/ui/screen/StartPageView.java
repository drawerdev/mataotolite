package io.github.drawerdev.musicplayer.lite.ui.screen;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ImageSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import io.github.drawerdev.musicplayer.lite.data.Strings;
import io.github.drawerdev.musicplayer.lite.device.MusicHome;
import io.github.drawerdev.musicplayer.lite.model.AlbumItem;
import io.github.drawerdev.musicplayer.lite.model.ArtistItem;
import io.github.drawerdev.musicplayer.lite.model.PlaylistItem;
import io.github.drawerdev.musicplayer.lite.model.Song;
import io.github.drawerdev.musicplayer.lite.ui.AppState;
import io.github.drawerdev.musicplayer.lite.ui.Theme;
import io.github.drawerdev.musicplayer.lite.ui.widget.BoltDrawable;
import io.github.drawerdev.musicplayer.lite.ui.widget.MetroTileView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Panorama "start" page: live clock + battery when this app is the home screen (otherwise the
 * page title), empty/demo banner, Now Playing wide tile,
 * quick navigation links, editable 3-column pinned grid, and recently added albums.
 */
public final class StartPageView extends ScrollView {

    public interface Callbacks {
        void onNavigatePage(String pageTag);
        void onOpenPlayer();
        void onOpenDeskClock();
        void onOpenAlbum(AlbumItem album);
        void onOpenArtist(ArtistItem artist);
        void onOpenPlaylist(PlaylistItem playlist);
        void onRequestStoragePermission();
    }

    private final AppState appState;
    private final Callbacks callbacks;
    private final LinearLayout contentCol;
    private StartHeaderView headerView;
    private MetroTileView.PanoramaTitleView pageTitleView;
    private boolean showClock = false;
    private final MetroTileView.ParallaxHeader headerParallax = new MetroTileView.ParallaxHeader() {
        @Override
        public void setParallaxOffsetX(float px) {
            headerView.setParallaxOffsetX(px);
            pageTitleView.setParallaxOffsetX(px);
        }
    };

    private TextView clockView;
    private TextView dateView;
    private TextView batteryView;
    private BoltDrawable boltDrawable;
    private TextView deviceInfoView;
    private String editingPinKey = null;

    private final LinearLayout dynamicSection;
    private FrameLayout nowPlayingSlot;
    private MetroTileView.IconView nowPlayingPlayIcon;
    private boolean nowPlayingHasSong = false;
    private String nowPlayingMediaId = null;
    private Uri nowPlayingArtUri = null;
    private int nowPlayingAccent = 0;

    /** Horizontal StartHeaderClock row supporting horizontal Canvas parallax. */
    private static final class StartHeaderView extends MetroTileView.PressLinear
            implements MetroTileView.ParallaxHeader {
        private float parallaxX = 0f;

        StartHeaderView(Context context) {
            super(context);
        }

        @Override
        public void setParallaxOffsetX(float px) {
            float snapped = Math.abs(px) < 0.5f ? 0f : px;
            if (this.parallaxX != snapped) {
                this.parallaxX = snapped;
                invalidate();
            }
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (parallaxX != 0f) {
                canvas.save();
                canvas.translate(parallaxX, 0f);
                super.dispatchDraw(canvas);
                canvas.restore();
            } else {
                super.dispatchDraw(canvas);
            }
        }
    }

    public StartPageView(Context context, AppState appState, Callbacks callbacks) {
        super(context);
        this.appState = appState;
        this.callbacks = callbacks;
        Theme t = appState.theme;

        setVerticalScrollBarEnabled(false);
        Theme.disableFadingEdges(this);
        setClipChildren(true);
        setClipToPadding(false);
        setPadding(0, 0, 0, t.miniPlayerClearancePx);

        contentCol = new LinearLayout(context);
        contentCol.setOrientation(LinearLayout.VERTICAL);
        contentCol.setClipChildren(false);
        contentCol.setPadding(0, t.statusBarHeightPx, 0, t.dp(16f));
        addView(contentCol, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildClockBlock(context, t);

        dynamicSection = new LinearLayout(context);
        dynamicSection.setOrientation(LinearLayout.VERTICAL);
        dynamicSection.setPadding(t.pageMarginPx, 0, t.pageMarginPx, 0);
        contentCol.addView(dynamicSection, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        rebuild();
    }

    public MetroTileView.ParallaxHeader getHeaderView() {
        return headerParallax;
    }

    private void buildClockBlock(Context context, Theme t) {
        headerView = new StartHeaderView(context);
        headerView.setOrientation(LinearLayout.HORIZONTAL);
        headerView.setGravity(Gravity.CENTER_VERTICAL);
        headerView.setPadding(t.pageMarginPx, t.dp(12f), t.pageMarginPx, t.dp(16f));
        headerView.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onOpenDeskClock();
            }
        });

        clockView = new TextView(context);
        clockView.setTypeface(t.lightFont);
        clockView.setTextColor(0xEBFFFFFF);
        clockView.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.startClockSp);
        clockView.setIncludeFontPadding(false);
        clockView.setSingleLine(true);
        headerView.addView(clockView);

        LinearLayout metaCol = new LinearLayout(context);
        metaCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams metaLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        metaLp.leftMargin = t.dp(16f);

        dateView = new TextView(context);
        dateView.setTypeface(t.regularFont);
        dateView.setTextColor(0xBFFFFFFF);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, t.isCompact ? 13f : 15f);
        dateView.setSingleLine(true);
        dateView.setEllipsize(TextUtils.TruncateAt.END);
        metaCol.addView(dateView);

        batteryView = new TextView(context);
        batteryView.setTypeface(t.regularFont);
        batteryView.setTextColor(0x8CFFFFFF);
        batteryView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        batteryView.setSingleLine(true);
        metaCol.addView(batteryView);

        deviceInfoView = new TextView(context);
        deviceInfoView.setTypeface(t.regularFont);
        deviceInfoView.setTextColor(Theme.withAlpha(appState.accentTextColor, 216));
        deviceInfoView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        deviceInfoView.setSingleLine(true);
        deviceInfoView.setEllipsize(TextUtils.TruncateAt.END);
        metaCol.addView(deviceInfoView);

        headerView.addView(metaCol, metaLp);
        contentCol.addView(headerView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        pageTitleView = new MetroTileView.PanoramaTitleView(context, t, "start");
        pageTitleView.setLeftPaddingPx(t.pageMarginPx);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.bottomMargin = t.dp(12f);
        contentCol.addView(pageTitleView, tlp);
    }

    public void updateClockAndStatus() {
        if (!showClock) return;
        Date now = new Date();
        boolean is24 = android.text.format.DateFormat.is24HourFormat(getContext());
        clockView.setText(new SimpleDateFormat(is24 ? "HH:mm" : "h:mm", Locale.US).format(now));

        String dateStr;
        if (appState.strings != null && appState.strings.isJapanese) {
            dateStr = new SimpleDateFormat("M\u6708d\u65e5 EEEE", Locale.JAPANESE).format(now);
        } else {
            dateStr = new SimpleDateFormat("EEEE, MMMM d", Locale.ENGLISH)
                    .format(now).toLowerCase(Locale.US);
        }
        dateView.setText(dateStr);

        if (appState.batteryLevel >= 0) {
            batteryView.setVisibility(VISIBLE);
            if (Build.VERSION.SDK_INT >= 19) {
                batteryView.setText(appState.batteryLevel + (appState.isCharging ? "% \u26A1" : "%"));
            } else if (appState.isCharging) {
                // Android 2.x fonts lack U+26A1: draw the bolt inline, right after the "%".
                int color = batteryView.getCurrentTextColor();
                int h = Math.round(batteryView.getTextSize() * 0.8f);
                if (boltDrawable == null || boltDrawable.getColor() != color
                        || boltDrawable.getBounds().height() != h) {
                    boltDrawable = new BoltDrawable(color);
                    boltDrawable.setBounds(0, 0, Math.round(h * 0.6f), h);
                }
                SpannableString text = new SpannableString(appState.batteryLevel + "% ⚡");
                text.setSpan(new ImageSpan(boltDrawable, ImageSpan.ALIGN_BASELINE),
                        text.length() - 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                batteryView.setText(text);
            } else {
                batteryView.setText(appState.batteryLevel + "%");
            }
        } else {
            batteryView.setVisibility(GONE);
        }

        if (appState.showDeviceInfo) {
            deviceInfoView.setVisibility(VISIBLE);
            deviceInfoView.setTextColor(Theme.withAlpha(appState.accentTextColor, 216));
            String model = Build.MODEL != null ? Build.MODEL : "";
            deviceInfoView.setText(model + " \u00B7 Android " + Build.VERSION.RELEASE);
        } else {
            deviceInfoView.setVisibility(GONE);
        }
    }

    public void rebuild() {
        setPadding(0, 0, 0, appState.theme.miniPlayerClearancePx);
        showClock = MusicHome.isDefaultHome(getContext());
        headerView.setVisibility(showClock ? VISIBLE : GONE);
        pageTitleView.setVisibility(showClock ? GONE : VISIBLE);
        pageTitleView.setAccentColor(appState.accentColor);
        updateClockAndStatus();
        nowPlayingSlot = null;
        nowPlayingPlayIcon = null;
        dynamicSection.removeAllViews();

        Context ctx = getContext();
        Theme t = appState.theme;
        Strings s = appState.strings;

        // 1. Permission / Scanning / Empty / Demo Banner
        if (!appState.hasStoragePermission) {
            MetroTileView.PressFrame permBtn = new MetroTileView.PressFrame(ctx);
            permBtn.setBackgroundColor(appState.accentColor);
            int p = t.dp(12f);
            permBtn.setPadding(p, p, p, p);
            TextView tv = new TextView(ctx);
            tv.setText(s.grantPermission);
            tv.setTextColor(appState.onAccentColor);
            tv.setTypeface(t.boldFont);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            permBtn.addView(tv);
            permBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (callbacks != null) callbacks.onRequestStoragePermission();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = t.dp(12f);
            dynamicSection.addView(permBtn, lp);
        } else if (appState.storageUnavailable) {
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundColor(Theme.TILE_BG);
            int pad = t.dp(14f);
            card.setPadding(pad, pad, pad, pad);

            TextView head = new TextView(ctx);
            head.setText(s.sdCardUnavailable);
            head.setTextColor(Theme.TEXT_PRIMARY);
            head.setTypeface(t.boldFont);
            head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            card.addView(head);

            TextView hint = new TextView(ctx);
            hint.setText(s.sdCardUnavailableHint);
            hint.setTextColor(Theme.TEXT_SECONDARY);
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hlp.topMargin = t.dp(4f);
            card.addView(hint, hlp);

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = t.dp(12f);
            dynamicSection.addView(card, clp);
        } else if (appState.isScanning) {
            TextView scanTv = new TextView(ctx);
            scanTv.setText(s.scanning);
            scanTv.setTextColor(appState.accentTextColor);
            scanTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            scanTv.setPadding(0, 0, 0, t.dp(10f));
            dynamicSection.addView(scanTv);
        } else if (appState.allSongs.isEmpty() && !appState.isShowingDemoLibrary()) {
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundColor(Theme.TILE_BG);
            int pad = t.dp(14f);
            card.setPadding(pad, pad, pad, pad);

            TextView head = new TextView(ctx);
            head.setText(s.noMusicFound);
            head.setTextColor(Theme.TEXT_PRIMARY);
            head.setTypeface(t.boldFont);
            head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
            card.addView(head);

            TextView hint = new TextView(ctx);
            hint.setText(s.noMusicHint);
            hint.setTextColor(Theme.TEXT_SECONDARY);
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hlp.topMargin = t.dp(4f);
            hlp.bottomMargin = t.dp(10f);
            card.addView(hint, hlp);

            MetroTileView.PressFrame demoBtn = new MetroTileView.PressFrame(ctx);
            demoBtn.setBackgroundColor(appState.accentColor);
            demoBtn.setPadding(t.dp(12f), t.dp(8f), t.dp(12f), t.dp(8f));
            TextView dtv = new TextView(ctx);
            dtv.setText(s.showDemoLibrary);
            dtv.setTextColor(appState.onAccentColor);
            dtv.setTypeface(t.boldFont);
            dtv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            demoBtn.addView(dtv);
            demoBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    appState.setDemoModeEnabled(true);
                }
            });
            card.addView(demoBtn, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = t.dp(12f);
            dynamicSection.addView(card, clp);
        } else if (appState.isShowingDemoLibrary()) {
            LinearLayout banner = new LinearLayout(ctx);
            banner.setOrientation(LinearLayout.VERTICAL);
            banner.setBackgroundColor(Theme.withAlpha(appState.accentColor, 48));
            int pad = t.dp(10f);
            banner.setPadding(pad, pad, pad, pad);

            TextView bt = new TextView(ctx);
            bt.setText(s.demoModeBanner);
            bt.setTextColor(Theme.TEXT_PRIMARY);
            bt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            banner.addView(bt);

            MetroTileView.PressLinear exitBtn = MetroTileView.createLinkRow(
                    ctx, t, "\u00D7 " + s.exitDemoLibrary, appState.accentTextColor, 13f);
            exitBtn.setPadding(0, t.dp(6f), 0, 0);
            exitBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    appState.setDemoModeEnabled(false);
                }
            });
            banner.addView(exitBtn);

            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.bottomMargin = t.dp(12f);
            dynamicSection.addView(banner, blp);
        }

        // 2. Wide Now Playing Tile (hosted in dedicated slot for flicker-free playback refresh)
        nowPlayingSlot = new FrameLayout(ctx);
        LinearLayout.LayoutParams npSlotLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        npSlotLp.bottomMargin = t.dp(14f);
        dynamicSection.addView(nowPlayingSlot, npSlotLp);
        populateNowPlayingTile(ctx, t, s);

        // 3. Horizontal wrapping quick links
        MetroTileView.WrapLayout linksWrap = new MetroTileView.WrapLayout(ctx, t.dp(14f), t.dp(8f));
        linksWrap.setPadding(0, t.dp(4f), 0, t.dp(8f));
        addQuickLink(linksWrap, ctx, t, s.shuffleAll, appState.accentTextColor, new OnClickListener() {
            @Override
            public void onClick(View v) {
                appState.shuffleAll();
            }
        });
        addQuickLink(linksWrap, ctx, t, s.tracksTile, 0xD9FFFFFF, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onNavigatePage("tracks");
            }
        });
        addQuickLink(linksWrap, ctx, t, s.artistsTile, 0xD9FFFFFF, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onNavigatePage("artists");
            }
        });
        addQuickLink(linksWrap, ctx, t, s.albumsTile, 0xD9FFFFFF, new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) callbacks.onNavigatePage("albums");
            }
        });
        dynamicSection.addView(linksWrap, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 4. Pinned section
        buildPinnedSection(ctx, t, s);

        // 5. Recently Added section
        buildRecentlyAddedSection(ctx, t, s);
    }

    public void refreshPlayback() {
        if (nowPlayingSlot == null) {
            rebuild();
            return;
        }
        Song current = appState.getCurrentSong();
        boolean hasSong = (current != null);
        String mediaId = hasSong ? current.mediaId : null;
        boolean sameMediaId = TextUtils.equals(mediaId, nowPlayingMediaId);
        Uri artUri = hasSong ? current.artworkUri : null;
        boolean sameArt = (artUri == nowPlayingArtUri)
                || (artUri != null && artUri.equals(nowPlayingArtUri));
        if (hasSong == nowPlayingHasSong
                && sameMediaId
                && sameArt
                && appState.accentColor == nowPlayingAccent
                && nowPlayingPlayIcon != null) {
            nowPlayingPlayIcon.setIcon((hasSong && appState.isPlaying())
                    ? MetroTileView.IconView.PAUSE : MetroTileView.IconView.PLAY);
            return;
        }
        populateNowPlayingTile(getContext(), appState.theme, appState.strings);
    }

    private void populateNowPlayingTile(Context ctx, Theme t, Strings s) {
        if (nowPlayingSlot == null) return;
        nowPlayingSlot.removeAllViews();

        final Song current = appState.getCurrentSong();
        nowPlayingHasSong = (current != null);
        nowPlayingMediaId = current != null ? current.mediaId : null;
        nowPlayingArtUri = current != null ? current.artworkUri : null;
        nowPlayingAccent = appState.accentColor;

        int availW = Math.max(t.dp(180f), t.screenWidthPx - t.pageMarginPx * 2);
        int tileH = Math.max(t.dp(110f), Math.round(availW / 2.4f));

        MetroTileView.PressFrame tile = new MetroTileView.PressFrame(ctx);
        tile.setBackgroundColor(appState.accentColor);

        if (current != null && current.artworkUri != null) {
            ImageView iv = new ImageView(ctx);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            appState.imageLoader.loadInto(iv, current.artworkUri, availW, 0);
            tile.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

            View scrim = new View(ctx);
            scrim.setBackgroundDrawable(MetroTileView.createVerticalGradient(0x00000000, 0xB3000000));
            tile.addView(scrim, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        LinearLayout bottomRow = new LinearLayout(ctx);
        bottomRow.setOrientation(LinearLayout.HORIZONTAL);
        bottomRow.setGravity(Gravity.CENTER_VERTICAL);
        int pad = t.dp(12f);
        bottomRow.setPadding(pad, pad, pad, pad);

        LinearLayout info = new LinearLayout(ctx);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(0, 0, t.dp(8f), 0);

        boolean hasArt = current != null && current.artworkUri != null;
        TextView mainTv = new TextView(ctx);
        mainTv.setText(current != null ? current.title : s.nothingPlaying);
        mainTv.setTextColor(hasArt ? Theme.TEXT_PRIMARY : appState.onAccentColor);
        mainTv.setTypeface(t.boldFont);
        mainTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        mainTv.setSingleLine(true);
        mainTv.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(mainTv);

        if (current != null && current.artist != null && current.artist.length() > 0) {
            TextView subTv = new TextView(ctx);
            subTv.setText(current.artist);
            subTv.setTextColor(hasArt ? 0xCCFFFFFF
                    : Theme.withAlpha(appState.onAccentColor, 0xCC));
            subTv.setTypeface(t.regularFont);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            subTv.setSingleLine(true);
            subTv.setEllipsize(TextUtils.TruncateAt.END);
            info.addView(subTv);
        }
        bottomRow.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        int btnSize = t.dp(44f);
        int playIconPx = t.dp(22f);
        MetroTileView.PressFrame playBtn = new MetroTileView.PressFrame(ctx);
        playBtn.setBackgroundDrawable(MetroTileView.createOvalDrawable(0x59000000));
        MetroTileView.IconView playIcon = new MetroTileView.IconView(ctx,
                (current != null && appState.isPlaying())
                        ? MetroTileView.IconView.PAUSE : MetroTileView.IconView.PLAY,
                Theme.TEXT_PRIMARY);
        nowPlayingPlayIcon = playIcon;
        FrameLayout.LayoutParams piLp = new FrameLayout.LayoutParams(playIconPx, playIconPx);
        piLp.gravity = Gravity.CENTER;
        playBtn.addView(playIcon, piLp);
        playBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (current != null) appState.togglePlayPause();
                else appState.shuffleAll();
            }
        });
        bottomRow.addView(playBtn, new LinearLayout.LayoutParams(btnSize, btnSize));

        if (current != null) {
            MetroTileView.PressFrame nextBtn = new MetroTileView.PressFrame(ctx);
            nextBtn.setBackgroundDrawable(MetroTileView.createOvalDrawable(0x59000000));
            MetroTileView.IconView nextIcon = new MetroTileView.IconView(
                    ctx, MetroTileView.IconView.NEXT, Theme.TEXT_PRIMARY);
            int nextIconPx = t.dp(20f);
            FrameLayout.LayoutParams niLp = new FrameLayout.LayoutParams(nextIconPx, nextIconPx);
            niLp.gravity = Gravity.CENTER;
            nextBtn.addView(nextIcon, niLp);
            nextBtn.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    appState.skipToNext();
                }
            });
            LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(btnSize, btnSize);
            nextLp.leftMargin = t.dp(8f);
            bottomRow.addView(nextBtn, nextLp);
        }

        FrameLayout.LayoutParams brLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.gravity = Gravity.BOTTOM;
        tile.addView(bottomRow, brLp);

        tile.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (callbacks != null) {
                    if (current != null) callbacks.onOpenPlayer();
                    else callbacks.onNavigatePage("tracks");
                }
            }
        });

        nowPlayingSlot.addView(tile, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, tileH));
    }

    private void addQuickLink(ViewGroup parent, Context ctx, Theme t, String label, int color, OnClickListener listener) {
        MetroTileView.PressLinear row = MetroTileView.createLinkRow(
                ctx, t, label, color, t.startLinkSp);
        row.setPadding(0, t.dp(4f), 0, t.dp(4f));
        row.setOnClickListener(listener);
        parent.addView(row);
    }

    private TextView makeSectionHeading(Context ctx, Theme t, String label) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(Theme.TEXT_PRIMARY);
        tv.setTypeface(t.lightFont);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = t.dp(16f);
        lp.bottomMargin = t.dp(8f);
        tv.setLayoutParams(lp);
        return tv;
    }

    private void buildPinnedSection(Context ctx, Theme t, Strings s) {
        dynamicSection.addView(makeSectionHeading(ctx, t, s.pinned));

        final List<PinnedResolved> resolved = resolvePinnedItems();
        if (resolved.isEmpty()) {
            editingPinKey = null;
            TextView hint = new TextView(ctx);
            hint.setText(s.pinHint);
            hint.setTextColor(Theme.TEXT_MUTED);
            hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            dynamicSection.addView(hint);
            return;
        }

        if (editingPinKey != null && !appState.isPinned(editingPinKey)) {
            editingPinKey = null;
        }

        if (editingPinKey != null) {
            final String activeKey = editingPinKey;
            LinearLayout bar = new LinearLayout(ctx);
            bar.setOrientation(LinearLayout.HORIZONTAL);
            bar.setBackgroundColor(Theme.BAR_BG);
            int pad = t.dp(6f);
            bar.setPadding(pad, pad, pad, pad);

            addPinBarBtn(bar, ctx, t, s.moveEarlier, false, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    appState.movePin(activeKey, -1);
                }
            });
            addPinBarBtn(bar, ctx, t, s.moveLater, false, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    appState.movePin(activeKey, 1);
                }
            });
            addPinBarBtn(bar, ctx, t, s.unpin, false, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    editingPinKey = null;
                    appState.togglePin(activeKey);
                }
            });
            addPinBarBtn(bar, ctx, t, s.done, true, new OnClickListener() {
                @Override
                public void onClick(View v) {
                    editingPinKey = null;
                    rebuild();
                }
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            blp.bottomMargin = t.dp(8f);
            dynamicSection.addView(bar, blp);
        }

        int cols = 3;
        int gap = t.dp(8f);
        int availW = Math.max(t.dp(180f), t.screenWidthPx - t.pageMarginPx * 2);
        int tileSize = (availW - gap * (cols - 1)) / cols;

        for (int i = 0; i < resolved.size(); i += cols) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < cols; c++) {
                int idx = i + c;
                if (idx < resolved.size()) {
                    final PinnedResolved item = resolved.get(idx);
                    boolean isEditing = item.key.equals(editingPinKey);
                    int tileAccent = isEditing ? Theme.darken(appState.accentColor, 0.7f) : appState.accentColor;
                    MetroTileView.PressLinear tile = createArtTile(
                            ctx, t, tileSize, item.title, item.subtitle, item.artUri,
                            item.artist != null, item.playlist, tileAccent, isEditing);
                    tile.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (editingPinKey != null) {
                                editingPinKey = item.key;
                                rebuild();
                                return;
                            }
                            openPinned(item);
                        }
                    });
                    tile.setOnLongClickListener(new OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            editingPinKey = item.key;
                            rebuild();
                            return true;
                        }
                    });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                            tileSize, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (c < cols - 1) tlp.rightMargin = gap;
                    row.addView(tile, tlp);
                } else {
                    View spacer = new View(ctx);
                    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(tileSize, tileSize);
                    if (c < cols - 1) slp.rightMargin = gap;
                    row.addView(spacer, slp);
                }
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = t.dp(10f);
            dynamicSection.addView(row, rlp);
        }
    }

    private void addPinBarBtn(LinearLayout bar, Context ctx, Theme t, String label, boolean accent, OnClickListener listener) {
        MetroTileView.PressFrame btn = new MetroTileView.PressFrame(ctx);
        btn.setBackgroundColor(accent ? appState.accentColor : Theme.BAR_BUTTON_BG);
        btn.setPadding(t.dp(6f), t.dp(6f), t.dp(6f), t.dp(6f));
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(accent ? appState.onAccentColor : Theme.TEXT_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        tv.setTypeface(t.boldFont);
        tv.setGravity(Gravity.CENTER);
        tv.setSingleLine(true);
        btn.addView(tv);
        btn.setOnClickListener(listener);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.rightMargin = t.dp(4f);
        bar.addView(btn, lp);
    }

    private void buildRecentlyAddedSection(final Context ctx, Theme t, final Strings s) {
        List<AlbumItem> recent = appState.recentlyAddedAlbums;
        if (recent.isEmpty()) return;

        dynamicSection.addView(makeSectionHeading(ctx, t, s.recentlyAdded));

        int cols = t.isCompact ? 2 : 3;
        int gap = t.dp(8f);
        int availW = Math.max(t.dp(180f), t.screenWidthPx - t.pageMarginPx * 2);
        int tileSize = (availW - gap * (cols - 1)) / cols;

        for (int i = 0; i < recent.size(); i += cols) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < cols; c++) {
                int idx = i + c;
                if (idx < recent.size()) {
                    final AlbumItem album = recent.get(idx);
                    MetroTileView.PressLinear tile = createArtTile(
                            ctx, t, tileSize, album.title, album.artist, album.artworkUri,
                            false, null, appState.accentColor, false);
                    tile.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (callbacks != null) callbacks.onOpenAlbum(album);
                        }
                    });
                    tile.setOnLongClickListener(new OnLongClickListener() {
                        @Override
                        public boolean onLongClick(View v) {
                            showAlbumMenu(ctx, album);
                            return true;
                        }
                    });
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                            tileSize, ViewGroup.LayoutParams.WRAP_CONTENT);
                    if (c < cols - 1) tlp.rightMargin = gap;
                    row.addView(tile, tlp);
                } else {
                    View spacer = new View(ctx);
                    LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(tileSize, tileSize);
                    if (c < cols - 1) slp.rightMargin = gap;
                    row.addView(spacer, slp);
                }
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = t.dp(10f);
            dynamicSection.addView(row, rlp);
        }
    }

    /** Creates an ArtTile (circular artist, stacked playlist, or square album) with labels below. */
    private MetroTileView.PressLinear createArtTile(
            Context ctx,
            Theme t,
            int tileSize,
            String title,
            String subtitle,
            Uri artUri,
            boolean isArtist,
            PlaylistItem playlist,
            int accentColor,
            boolean isEditing
    ) {
        MetroTileView.PressLinear tile = new MetroTileView.PressLinear(ctx);
        tile.setOrientation(LinearLayout.VERTICAL);

        FrameLayout artFrame;
        if (playlist != null) {
            artFrame = MetroTileView.createStackedArtworkView(
                    ctx, t, appState.imageLoader,
                    MetroTileView.collectPlaylistArtworks(playlist.songs),
                    title, tileSize, t.dp(4f), accentColor, 32f, null, null);
        } else if (isArtist) {
            artFrame = new FrameLayout(ctx);
            MetroTileView.CircleAvatarView avatar = new MetroTileView.CircleAvatarView(ctx, t);
            avatar.bind(artUri, title, tileSize, accentColor, t, appState.imageLoader);
            artFrame.addView(avatar, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            artFrame = new FrameLayout(ctx);
            artFrame.setBackgroundColor(accentColor);
            TextView letter = new TextView(ctx);
            letter.setText(MetroTileView.firstUpperLetter(title, ""));
            letter.setTypeface(t.lightFont);
            letter.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f);
            letter.setTextColor(Theme.onAccent(accentColor));
            letter.setGravity(Gravity.CENTER);
            artFrame.addView(letter, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            if (artUri != null) {
                ImageView img = new ImageView(ctx);
                img.setScaleType(ImageView.ScaleType.CENTER_CROP);
                artFrame.addView(img, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                appState.imageLoader.loadInto(img, artUri, tileSize, 0);
            }
        }

        if (isEditing) {
            View border = new View(ctx);
            border.setBackgroundColor(appState.accentColor);
            FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, t.dp(3f));
            blp.gravity = Gravity.TOP;
            artFrame.addView(border, blp);
        }

        tile.addView(artFrame, new LinearLayout.LayoutParams(tileSize, tileSize));

        TextView titleTv = new TextView(ctx);
        titleTv.setText(title);
        titleTv.setTypeface(t.boldFont);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        titleTv.setTextColor(Theme.TEXT_PRIMARY);
        titleTv.setSingleLine(true);
        titleTv.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams ttlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ttlp.topMargin = t.dp(6f);
        tile.addView(titleTv, ttlp);

        if (subtitle != null && subtitle.length() > 0) {
            TextView subTv = new TextView(ctx);
            subTv.setText(subtitle);
            subTv.setTypeface(t.regularFont);
            subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            subTv.setTextColor(0x99FFFFFF);
            subTv.setSingleLine(true);
            subTv.setEllipsize(TextUtils.TruncateAt.END);
            tile.addView(subTv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        return tile;
    }

    private void showAlbumMenu(Context ctx, final AlbumItem album) {
        Strings s = appState.strings;
        final String key = AppState.pinKeyForAlbum(album);
        boolean pinned = appState.isPinned(key);
        List<MetroDialogs.ActionItem> items = new ArrayList<MetroDialogs.ActionItem>();
        items.add(new MetroDialogs.ActionItem(s.playAll, new Runnable() {
            @Override
            public void run() {
                appState.playSongs(album.songs, 0);
            }
        }));
        items.add(new MetroDialogs.ActionItem(s.shuffle, new Runnable() {
            @Override
            public void run() {
                appState.shuffleSongs(album.songs);
            }
        }));
        items.add(new MetroDialogs.ActionItem(pinned ? s.unpinFromStart : s.pinToStart, new Runnable() {
            @Override
            public void run() {
                appState.togglePin(key);
            }
        }, true));
        MetroDialogs.showActionMenu(ctx, appState.theme, album.title, album.artist, items, s.cancel);
    }

    private List<PinnedResolved> resolvePinnedItems() {
        List<PinnedResolved> out = new ArrayList<PinnedResolved>();
        List<String> keys = appState.pinnedItems;
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            if (key.startsWith("album:")) {
                String rest = key.substring(6);
                int sep = rest.indexOf('|');
                if (sep > 0) {
                    String title = rest.substring(0, sep);
                    String artist = rest.substring(sep + 1);
                    AlbumItem a = appState.findAlbum(title, artist);
                    if (a != null) {
                        out.add(new PinnedResolved(key, a.title, a.artist, a.artworkUri, a, null, null));
                    }
                }
            } else if (key.startsWith("artist:")) {
                String name = key.substring(7);
                ArtistItem ar = appState.findArtist(name);
                if (ar != null) {
                    out.add(new PinnedResolved(key, ar.name, ar.songCount + " " + appState.strings.songsCount,
                            ar.representativeArtworkUri, null, ar, null));
                }
            } else if (key.startsWith("playlist:")) {
                String id = key.substring(9);
                PlaylistItem pl = appState.findPlaylistById(id);
                if (pl != null) {
                    Uri art = (!pl.songs.isEmpty()) ? pl.songs.get(0).artworkUri : null;
                    out.add(new PinnedResolved(key, pl.name, pl.songs.size() + " " + appState.strings.songsCount,
                            art, null, null, pl));
                }
            }
        }
        return out;
    }

    private void openPinned(PinnedResolved item) {
        if (callbacks == null) return;
        if (item.album != null) callbacks.onOpenAlbum(item.album);
        else if (item.artist != null) callbacks.onOpenArtist(item.artist);
        else if (item.playlist != null) callbacks.onOpenPlaylist(item.playlist);
    }

    private static final class PinnedResolved {
        final String key;
        final String title;
        final String subtitle;
        final Uri artUri;
        final AlbumItem album;
        final ArtistItem artist;
        final PlaylistItem playlist;

        PinnedResolved(String key, String title, String subtitle, Uri artUri,
                       AlbumItem album, ArtistItem artist, PlaylistItem playlist) {
            this.key = key;
            this.title = title;
            this.subtitle = subtitle;
            this.artUri = artUri;
            this.album = album;
            this.artist = artist;
            this.playlist = playlist;
        }
    }
}
