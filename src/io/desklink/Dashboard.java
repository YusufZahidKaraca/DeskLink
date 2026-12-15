package io.desklink;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;

public final class Dashboard extends ScrollView {

    private static final int COLOR_BG = 0xFF141517;
    private static final int COLOR_CARD = 0xFF1E2024;
    private static final int COLOR_CARD_INNER = 0xFF26292F;
    private static final int COLOR_CARD_BORDER = 0xFF2D3139;
    private static final int COLOR_TRACK = 0xFF2A2E35;
    private static final int COLOR_TRACK_UNAVAILABLE = 0xFF22252B;
    private static final int COLOR_TRACK_STRIPE = 0xFF2F343D;
    private static final int COLOR_ACCENT_LIME = 0xFFC4FA71;
    private static final int COLOR_ACCENT_LIME_DEEP = 0xFF9EE444;
    private static final int COLOR_ACCENT_WARN = 0xFFFFC15E;
    private static final int COLOR_ACCENT_CRIT = 0xFFFF6B6B;
    private static final int COLOR_ACCENT_UPLOAD = 0xFF7AD7FF;
    private static final int COLOR_TEXT_PRIMARY = 0xFFFFFFFF;
    private static final int COLOR_TEXT_SECONDARY = 0xFFA3A8B3;
    private static final int COLOR_TEXT_MUTED = 0xFF6B717E;
    private static final int COLOR_ON_LIME = 0xFF141517;
    private static final int COLOR_RIPPLE_LIGHT = 0x33FFFFFF;
    private static final int COLOR_RIPPLE_DARK = 0x26000000;

    private static final String PREFS_NAME = "desklink_dashboard_prefs";
    private static final String PREF_TILE_PREFIX = "shortcut_tile_";
    private static final int TILE_COUNT = 6;
    private static final int TILE_COLUMNS = 2;
    private static final int TILE_ROWS = 3;

    private static final String[] DEFAULT_TILE_COMMANDS = new String[] {
            "code", "browser", "music", "capture", "mute", "lock"
    };

    private static final ShortcutSpec[] SHORTCUT_SPECS = new ShortcutSpec[] {
            new ShortcutSpec("code", "Code", "Developer IDE", GlyphType.CODE, 0xFF2A4AD8, 0xFF1C3091, 0xFF5C7BFF),
            new ShortcutSpec("browser", "Browser", "Open web", GlyphType.BROWSER, 0xFF11768D, 0xFF0B4E5F, 0xFF42C5E2),
            new ShortcutSpec("music", "Music", "Music folder", GlyphType.MUSIC, 0xFFB82E66, 0xFF7D1B44, 0xFFF26C9F),
            new ShortcutSpec("capture", "Capture", "Screenshot", GlyphType.CAPTURE, 0xFFC76014, 0xFF8A3E09, 0xFFFFA54F),
            new ShortcutSpec("mute", "Mute", "Toggle audio", GlyphType.MUTE, 0xFF653AB8, 0xFF432382, 0xFF9F7AF8),
            new ShortcutSpec("lock", "Lock", "Lock screen", GlyphType.LOCK, 0xFFB62D38, 0xFF7B1B24, 0xFFF26873),
            new ShortcutSpec("files", "Files", "File explorer", GlyphType.FILES, 0xFF177A57, 0xFF0E523A, 0xFF43D49E),
            new ShortcutSpec("clipboard", "Clipboard", "Share text", GlyphType.CLIPBOARD, 0xFF1E64A1, 0xFF13426B, 0xFF5EB4FA),
            new ShortcutSpec("transfer", "Transfer", "Send files", GlyphType.TRANSFER, 0xFF4F7D18, 0xFF34540E, 0xFFC4FA71),
            new ShortcutSpec("play", "Play / Pause", "Media playback", GlyphType.PLAY, 0xFF2B7A37, 0xFF1B5224, 0xFF72D980),
            new ShortcutSpec("previous", "Previous", "Previous track", GlyphType.PREVIOUS, 0xFF394D7F, 0xFF253357, 0xFF7B96D9),
            new ShortcutSpec("next", "Next", "Next track", GlyphType.NEXT, 0xFF295F66, 0xFF1A4045, 0xFF68BFC9)
    };

    private final Activity owner;
    private final boolean monitor;
    private final Consumer<String> send;
    private final SharedPreferences prefs;
    private final Handler mainHandler;
    private final float density;
    private final Typeface mediumTypeface;
    private final LinearLayout contentContainer;

    // Monitor mode views
    private StatusDotView monitorStatusDot;
    private TextView monitorStatusText;
    private MetricRow cpuRow;
    private MetricRow ramRow;
    private MetricRow gpuRow;
    private MetricRow diskRow;
    private TextView downValueView;
    private TextView upValueView;
    private TextView uptimeValueView;

    // Controls mode views
    private AlbumArtView albumArtView;
    private TextView mediaTitleView;
    private TextView mediaArtistView;
    private StatusDotView playerDotView;
    private TextView playerBadgeText;
    private TextView mediaStateView;
    private MediaProgressBarView mediaProgressView;
    private TextView mediaPositionView;
    private TextView mediaDurationView;
    private FrameLayout playPauseButton;
    private GlyphIconView playPauseIconView;
    private TextView editToggleView;
    private TextView editHintView;
    private TileHolder[] tileHolders;
    private boolean editMode;
    private AlertDialog activeDialog;

    public Dashboard(Activity owner, boolean monitor, Consumer<String> send) {
        super(Objects.requireNonNull(owner, "owner"));
        this.owner = owner;
        this.monitor = monitor;
        this.send = send;
        this.prefs = owner.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        this.mainHandler = new Handler(Looper.getMainLooper());
        this.density = owner.getResources().getDisplayMetrics().density;
        this.mediumTypeface = Typeface.create("sans-serif-medium", Typeface.NORMAL);

        setBackgroundColor(COLOR_BG);
        setFillViewport(true);
        setVerticalScrollBarEnabled(false);
        setOverScrollMode(OVER_SCROLL_IF_CONTENT_SCROLLS);
        setClipToPadding(false);

        contentContainer = new LinearLayout(owner);
        contentContainer.setOrientation(LinearLayout.VERTICAL);
        contentContainer.setPadding(dp(16), dp(16), dp(16), dp(24));
        addView(contentContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        if (monitor) {
            buildMonitorUi();
        } else {
            buildControlUi();
        }

        applyUpdate(null);
    }

    public void update(JSONObject data) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            applyUpdate(data);
        } else {
            mainHandler.post(() -> applyUpdate(data));
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        int maxContentWidth = dp(600);
        int horizontalPad = w > maxContentWidth ? (w - maxContentWidth) / 2 : dp(16);
        if (contentContainer.getPaddingLeft() != horizontalPad
                || contentContainer.getPaddingRight() != horizontalPad) {
            contentContainer.setPadding(horizontalPad, dp(16), horizontalPad, dp(24));
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (activeDialog != null && activeDialog.isShowing()) {
            activeDialog.dismiss();
        }
        activeDialog = null;
    }

    private void applyUpdate(JSONObject data) {
        if (monitor) {
            updateMonitor(data);
        } else {
            updateControls(data);
        }
    }

    // -------------------------------------------------------------------------
    // Monitor Mode UI
    // -------------------------------------------------------------------------

    private void buildMonitorUi() {
        LinearLayout headerRow = new LinearLayout(owner);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = dp(14);
        contentContainer.addView(headerRow, headerLp);

        TextView heading = new TextView(owner);
        heading.setText("System Monitor");
        heading.setTextColor(COLOR_TEXT_PRIMARY);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21f);
        heading.setTypeface(mediumTypeface, Typeface.BOLD);
        LinearLayout.LayoutParams headingLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        headerRow.addView(heading, headingLp);

        LinearLayout statusPill = new LinearLayout(owner);
        statusPill.setOrientation(LinearLayout.HORIZONTAL);
        statusPill.setGravity(Gravity.CENTER_VERTICAL);
        statusPill.setPadding(dp(10), dp(5), dp(12), dp(5));
        statusPill.setBackground(createRoundedDrawable(COLOR_CARD, COLOR_CARD_BORDER, dp(1), dp(999)));
        headerRow.addView(statusPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        monitorStatusDot = new StatusDotView(owner);
        LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(8), dp(8));
        dotLp.rightMargin = dp(6);
        statusPill.addView(monitorStatusDot, dotLp);

        monitorStatusText = new TextView(owner);
        monitorStatusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        monitorStatusText.setTypeface(mediumTypeface);
        statusPill.addView(monitorStatusText, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Resource utilization card
        LinearLayout resourcesCard = createCardContainer();
        LinearLayout.LayoutParams resourcesLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        resourcesLp.bottomMargin = dp(14);
        contentContainer.addView(resourcesCard, resourcesLp);

        resourcesCard.addView(createSectionLabel("RESOURCES"), createSectionLabelParams(dp(14)));

        cpuRow = createMetricRow("CPU", GlyphType.CPU);
        ramRow = createMetricRow("RAM", GlyphType.RAM);
        gpuRow = createMetricRow("GPU", GlyphType.GPU);
        diskRow = createMetricRow("Disk", GlyphType.DISK);

        addMetricRow(resourcesCard, cpuRow, dp(16));
        addMetricRow(resourcesCard, ramRow, dp(16));
        addMetricRow(resourcesCard, gpuRow, dp(16));
        addMetricRow(resourcesCard, diskRow, 0);

        // Network card
        LinearLayout networkCard = createCardContainer();
        LinearLayout.LayoutParams networkLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        networkLp.bottomMargin = dp(14);
        contentContainer.addView(networkCard, networkLp);

        networkCard.addView(createSectionLabel("NETWORK"), createSectionLabelParams(dp(12)));

        LinearLayout networkGrid = new LinearLayout(owner);
        networkGrid.setOrientation(LinearLayout.HORIZONTAL);
        networkCard.addView(networkGrid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        downValueView = buildNetworkTile(networkGrid, "Download", GlyphType.DOWNLOAD, COLOR_ACCENT_LIME, dp(10));
        upValueView = buildNetworkTile(networkGrid, "Upload", GlyphType.UPLOAD, COLOR_ACCENT_UPLOAD, 0);

        // Uptime card
        LinearLayout uptimeCard = createCardContainer();
        contentContainer.addView(uptimeCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout uptimeRow = new LinearLayout(owner);
        uptimeRow.setOrientation(LinearLayout.HORIZONTAL);
        uptimeRow.setGravity(Gravity.CENTER_VERTICAL);
        uptimeCard.addView(uptimeRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout uptimeIconWell = new FrameLayout(owner);
        uptimeIconWell.setBackground(createRoundedDrawable(COLOR_CARD_INNER, COLOR_CARD_BORDER, dp(1), dp(14)));
        LinearLayout.LayoutParams wellLp = new LinearLayout.LayoutParams(dp(44), dp(44));
        wellLp.rightMargin = dp(14);
        uptimeRow.addView(uptimeIconWell, wellLp);

        GlyphIconView uptimeIcon = new GlyphIconView(owner, GlyphType.UPTIME, COLOR_ACCENT_LIME);
        FrameLayout.LayoutParams iconLp = new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER);
        uptimeIconWell.addView(uptimeIcon, iconLp);

        LinearLayout uptimeTextCol = new LinearLayout(owner);
        uptimeTextCol.setOrientation(LinearLayout.VERTICAL);
        uptimeRow.addView(uptimeTextCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView uptimeTitle = new TextView(owner);
        uptimeTitle.setText("UPTIME");
        uptimeTitle.setTextColor(COLOR_TEXT_SECONDARY);
        uptimeTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        uptimeTitle.setLetterSpacing(0.10f);
        uptimeTitle.setTypeface(mediumTypeface, Typeface.BOLD);
        uptimeTextCol.addView(uptimeTitle);

        uptimeValueView = new TextView(owner);
        uptimeValueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        uptimeValueView.setTypeface(mediumTypeface, Typeface.BOLD);
        uptimeValueView.setFontFeatureSettings("tnum");
        LinearLayout.LayoutParams uptimeValLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        uptimeValLp.topMargin = dp(2);
        uptimeTextCol.addView(uptimeValueView, uptimeValLp);
    }

    private MetricRow createMetricRow(String label, GlyphType iconType) {
        LinearLayout root = new LinearLayout(owner);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout topRow = new LinearLayout(owner);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams topLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        topLp.bottomMargin = dp(8);
        root.addView(topRow, topLp);

        FrameLayout iconWell = new FrameLayout(owner);
        iconWell.setBackground(createRoundedDrawable(COLOR_CARD_INNER, 0, 0, dp(9)));
        LinearLayout.LayoutParams wellLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        wellLp.rightMargin = dp(10);
        topRow.addView(iconWell, wellLp);

        GlyphIconView iconView = new GlyphIconView(owner, iconType, COLOR_ACCENT_LIME);
        iconWell.addView(iconView, new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));

        TextView labelView = new TextView(owner);
        labelView.setText(label);
        labelView.setTextColor(COLOR_TEXT_PRIMARY);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        labelView.setTypeface(mediumTypeface);
        topRow.addView(labelView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView valueView = new TextView(owner);
        valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        valueView.setTypeface(mediumTypeface, Typeface.BOLD);
        valueView.setFontFeatureSettings("tnum");
        topRow.addView(valueView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        UsageBarView barView = new UsageBarView(owner);
        root.addView(barView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(10)));

        return new MetricRow(root, iconView, valueView, barView);
    }

    private void addMetricRow(LinearLayout parent, MetricRow row, int bottomMarginPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = bottomMarginPx;
        parent.addView(row.root, lp);
    }

    private TextView buildNetworkTile(LinearLayout parent, String title, GlyphType glyph, int accentColor, int rightMarginPx) {
        LinearLayout box = new LinearLayout(owner);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(12), dp(14), dp(12));
        box.setBackground(createRoundedDrawable(COLOR_CARD_INNER, COLOR_CARD_BORDER, dp(1), dp(14)));
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        boxLp.rightMargin = rightMarginPx;
        parent.addView(box, boxLp);

        LinearLayout labelRow = new LinearLayout(owner);
        labelRow.setOrientation(LinearLayout.HORIZONTAL);
        labelRow.setGravity(Gravity.CENTER_VERTICAL);
        box.addView(labelRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        GlyphIconView icon = new GlyphIconView(owner, glyph, accentColor);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dp(15), dp(15));
        iconLp.rightMargin = dp(6);
        labelRow.addView(icon, iconLp);

        TextView label = new TextView(owner);
        label.setText(title);
        label.setTextColor(COLOR_TEXT_SECONDARY);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        label.setTypeface(mediumTypeface);
        labelRow.addView(label);

        TextView value = new TextView(owner);
        value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        value.setTypeface(mediumTypeface, Typeface.BOLD);
        value.setFontFeatureSettings("tnum");
        value.setSingleLine(true);
        value.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams valLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valLp.topMargin = dp(8);
        box.addView(value, valLp);

        return value;
    }

    private void updateMonitor(JSONObject data) {
        double cpu = readPercent(data, "cpu");
        double ram = readPercent(data, "ram");
        double gpu = readPercent(data, "gpu");
        double disk = readPercent(data, "disk");
        double down = readNonNegativeDouble(data, "down");
        double up = readNonNegativeDouble(data, "up");
        double uptime = readNonNegativeDouble(data, "uptime");

        updateMetricRow(cpuRow, cpu);
        updateMetricRow(ramRow, ram);
        updateMetricRow(gpuRow, gpu);
        updateMetricRow(diskRow, disk);

        updateSpeedText(downValueView, down);
        updateSpeedText(upValueView, up);
        updateUptimeText(uptimeValueView, uptime);

        boolean hasAnyData = !Double.isNaN(cpu) || !Double.isNaN(ram) || !Double.isNaN(gpu)
                || !Double.isNaN(disk) || !Double.isNaN(down) || !Double.isNaN(up)
                || !Double.isNaN(uptime);
        monitorStatusDot.setDotColor(hasAnyData ? COLOR_ACCENT_LIME : COLOR_TEXT_MUTED);
        monitorStatusText.setText(hasAnyData ? "Live" : "Unavailable");
        monitorStatusText.setTextColor(hasAnyData ? COLOR_ACCENT_LIME : COLOR_TEXT_MUTED);
    }

    private void updateMetricRow(MetricRow row, double value) {
        if (Double.isNaN(value)) {
            row.valueView.setText("Unavailable");
            row.valueView.setTextColor(COLOR_TEXT_MUTED);
            row.valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            row.iconView.setTint(COLOR_TEXT_MUTED);
            row.barView.setUnavailable();
        } else {
            double clamped = Math.max(0.0, Math.min(100.0, value));
            row.valueView.setText(formatPercent(clamped));
            row.valueView.setTextColor(COLOR_TEXT_PRIMARY);
            row.valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            row.iconView.setTint(colorForPercent(clamped));
            row.barView.setPercentage((float) clamped);
        }
    }

    private void updateSpeedText(TextView view, double bytesPerSecond) {
        if (Double.isNaN(bytesPerSecond)) {
            view.setText("Unavailable");
            view.setTextColor(COLOR_TEXT_MUTED);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        } else {
            view.setText(formatSpeed(bytesPerSecond));
            view.setTextColor(COLOR_TEXT_PRIMARY);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        }
    }

    private void updateUptimeText(TextView view, double seconds) {
        if (Double.isNaN(seconds)) {
            view.setText("Unavailable");
            view.setTextColor(COLOR_TEXT_MUTED);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        } else {
            view.setText(formatUptime(seconds));
            view.setTextColor(COLOR_TEXT_PRIMARY);
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        }
    }

    // -------------------------------------------------------------------------
    // Controls Mode UI (Now Playing + 2x3 Colored Shortcut Tiles)
    // -------------------------------------------------------------------------

    private void buildControlUi() {
        // Now Playing Card
        LinearLayout mediaCard = createCardContainer();
        LinearLayout.LayoutParams mediaCardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mediaCardLp.bottomMargin = dp(20);
        contentContainer.addView(mediaCard, mediaCardLp);

        LinearLayout mediaHeader = new LinearLayout(owner);
        mediaHeader.setOrientation(LinearLayout.HORIZONTAL);
        mediaHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams mediaHeaderLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mediaHeaderLp.bottomMargin = dp(14);
        mediaCard.addView(mediaHeader, mediaHeaderLp);

        TextView npLabel = createSectionLabel("NOW PLAYING");
        mediaHeader.addView(npLabel, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout playerPill = new LinearLayout(owner);
        playerPill.setOrientation(LinearLayout.HORIZONTAL);
        playerPill.setGravity(Gravity.CENTER_VERTICAL);
        playerPill.setPadding(dp(9), dp(4), dp(10), dp(4));
        playerPill.setBackground(createRoundedDrawable(COLOR_CARD_INNER, COLOR_CARD_BORDER, dp(1), dp(999)));
        mediaHeader.addView(playerPill, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        playerDotView = new StatusDotView(owner);
        LinearLayout.LayoutParams pDotLp = new LinearLayout.LayoutParams(dp(7), dp(7));
        pDotLp.rightMargin = dp(6);
        playerPill.addView(playerDotView, pDotLp);

        playerBadgeText = new TextView(owner);
        playerBadgeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        playerBadgeText.setTypeface(mediumTypeface);
        playerBadgeText.setSingleLine(true);
        playerBadgeText.setMaxWidth(dp(140));
        playerBadgeText.setEllipsize(TextUtils.TruncateAt.END);
        playerPill.addView(playerBadgeText);

        // Album art + metadata row
        LinearLayout mediaBody = new LinearLayout(owner);
        mediaBody.setOrientation(LinearLayout.HORIZONTAL);
        mediaBody.setGravity(Gravity.CENTER_VERTICAL);
        mediaCard.addView(mediaBody, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        albumArtView = new AlbumArtView(owner);
        LinearLayout.LayoutParams artLp = new LinearLayout.LayoutParams(dp(76), dp(76));
        artLp.rightMargin = dp(14);
        mediaBody.addView(albumArtView, artLp);

        LinearLayout metaCol = new LinearLayout(owner);
        metaCol.setOrientation(LinearLayout.VERTICAL);
        mediaBody.addView(metaCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        mediaTitleView = new TextView(owner);
        mediaTitleView.setTextColor(COLOR_TEXT_PRIMARY);
        mediaTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        mediaTitleView.setTypeface(mediumTypeface, Typeface.BOLD);
        mediaTitleView.setMaxLines(2);
        mediaTitleView.setEllipsize(TextUtils.TruncateAt.END);
        metaCol.addView(mediaTitleView);

        mediaArtistView = new TextView(owner);
        mediaArtistView.setTextColor(COLOR_TEXT_SECONDARY);
        mediaArtistView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        mediaArtistView.setSingleLine(true);
        mediaArtistView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams artistLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        artistLp.topMargin = dp(3);
        metaCol.addView(mediaArtistView, artistLp);

        mediaStateView = new TextView(owner);
        mediaStateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        mediaStateView.setTypeface(mediumTypeface);
        LinearLayout.LayoutParams stateLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stateLp.topMargin = dp(6);
        metaCol.addView(mediaStateView, stateLp);

        // Progress bar + timestamps
        mediaProgressView = new MediaProgressBarView(owner);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(14));
        progLp.topMargin = dp(16);
        mediaCard.addView(mediaProgressView, progLp);

        LinearLayout timeRow = new LinearLayout(owner);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams timeRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        timeRowLp.topMargin = dp(2);
        mediaCard.addView(timeRow, timeRowLp);

        mediaPositionView = new TextView(owner);
        mediaPositionView.setTextColor(COLOR_TEXT_SECONDARY);
        mediaPositionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        mediaPositionView.setFontFeatureSettings("tnum");
        timeRow.addView(mediaPositionView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        mediaDurationView = new TextView(owner);
        mediaDurationView.setTextColor(COLOR_TEXT_SECONDARY);
        mediaDurationView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        mediaDurationView.setFontFeatureSettings("tnum");
        mediaDurationView.setGravity(Gravity.END);
        timeRow.addView(mediaDurationView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // Transport controls
        LinearLayout transportRow = new LinearLayout(owner);
        transportRow.setOrientation(LinearLayout.HORIZONTAL);
        transportRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams transportLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        transportLp.topMargin = dp(16);
        mediaCard.addView(transportRow, transportLp);

        FrameLayout prevBtn = createMediaControlButton(dp(48), COLOR_CARD_INNER, COLOR_CARD_BORDER,
                GlyphType.PREVIOUS, COLOR_TEXT_PRIMARY, COLOR_RIPPLE_LIGHT, "Previous");
        prevBtn.setOnClickListener(v -> dispatchCommand("previous"));
        LinearLayout.LayoutParams prevLp = new LinearLayout.LayoutParams(dp(48), dp(48));
        prevLp.rightMargin = dp(20);
        transportRow.addView(prevBtn, prevLp);

        playPauseButton = new FrameLayout(owner);
        playPauseButton.setClickable(true);
        playPauseButton.setFocusable(true);
        playPauseButton.setContentDescription("Play");
        playPauseButton.setBackground(createRippleDrawable(
                createRoundedDrawable(COLOR_ACCENT_LIME, 0, 0, dp(999)),
                COLOR_RIPPLE_DARK));
        playPauseButton.setOnClickListener(v -> dispatchCommand("play"));
        playPauseIconView = new GlyphIconView(owner, GlyphType.PLAY, COLOR_ON_LIME);
        playPauseButton.addView(playPauseIconView, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        transportRow.addView(playPauseButton, new LinearLayout.LayoutParams(dp(58), dp(58)));

        FrameLayout nextBtn = createMediaControlButton(dp(48), COLOR_CARD_INNER, COLOR_CARD_BORDER,
                GlyphType.NEXT, COLOR_TEXT_PRIMARY, COLOR_RIPPLE_LIGHT, "Next");
        nextBtn.setOnClickListener(v -> dispatchCommand("next"));
        LinearLayout.LayoutParams nextLp = new LinearLayout.LayoutParams(dp(48), dp(48));
        nextLp.leftMargin = dp(20);
        transportRow.addView(nextBtn, nextLp);

        // Shortcuts header + Edit toggle
        LinearLayout shortcutsHeader = new LinearLayout(owner);
        shortcutsHeader.setOrientation(LinearLayout.HORIZONTAL);
        shortcutsHeader.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams shLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        shLp.bottomMargin = dp(12);
        contentContainer.addView(shortcutsHeader, shLp);

        LinearLayout shTitleCol = new LinearLayout(owner);
        shTitleCol.setOrientation(LinearLayout.VERTICAL);
        shortcutsHeader.addView(shTitleCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView shortcutsTitle = new TextView(owner);
        shortcutsTitle.setText("Shortcuts");
        shortcutsTitle.setTextColor(COLOR_TEXT_PRIMARY);
        shortcutsTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        shortcutsTitle.setTypeface(mediumTypeface, Typeface.BOLD);
        shTitleCol.addView(shortcutsTitle);

        editHintView = new TextView(owner);
        editHintView.setText("Tap a tile to change its command");
        editHintView.setTextColor(COLOR_ACCENT_LIME);
        editHintView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        editHintView.setVisibility(View.GONE);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = dp(2);
        shTitleCol.addView(editHintView, hintLp);

        editToggleView = new TextView(owner);
        editToggleView.setClickable(true);
        editToggleView.setFocusable(true);
        editToggleView.setGravity(Gravity.CENTER);
        editToggleView.setMinWidth(dp(64));
        editToggleView.setMinHeight(dp(36));
        editToggleView.setPadding(dp(16), dp(8), dp(16), dp(8));
        editToggleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        editToggleView.setTypeface(mediumTypeface, Typeface.BOLD);
        editToggleView.setOnClickListener(v -> {
            editMode = !editMode;
            refreshEditModeUi();
        });
        shortcutsHeader.addView(editToggleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 2x3 Colored Shortcut Tiles
        tileHolders = new TileHolder[TILE_COUNT];
        for (int row = 0; row < TILE_ROWS; row++) {
            LinearLayout rowLayout = new LinearLayout(owner);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (row < TILE_ROWS - 1) {
                rowLp.bottomMargin = dp(12);
            }
            contentContainer.addView(rowLayout, rowLp);

            for (int col = 0; col < TILE_COLUMNS; col++) {
                final int slotIndex = row * TILE_COLUMNS + col;
                String savedCommand = loadTileCommand(slotIndex);
                TileHolder holder = createShortcutTile(slotIndex, savedCommand);
                tileHolders[slotIndex] = holder;

                LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(
                        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (col < TILE_COLUMNS - 1) {
                    tileLp.rightMargin = dp(12);
                }
                rowLayout.addView(holder.container, tileLp);
            }
        }

        refreshEditModeUi();
    }

    private FrameLayout createMediaControlButton(
            int sizePx, int fillColor, int borderColor, GlyphType glyph,
            int iconColor, int rippleColor, String contentDesc) {
        FrameLayout btn = new FrameLayout(owner);
        btn.setClickable(true);
        btn.setFocusable(true);
        btn.setContentDescription(contentDesc);
        btn.setBackground(createRippleDrawable(
                createRoundedDrawable(fillColor, borderColor, dp(1), dp(999)),
                rippleColor));
        GlyphIconView icon = new GlyphIconView(owner, glyph, iconColor);
        btn.addView(icon, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        return btn;
    }

    private TileHolder createShortcutTile(int slotIndex, String initialCommand) {
        LinearLayout tile = new LinearLayout(owner);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setClickable(true);
        tile.setFocusable(true);
        tile.setPadding(dp(16), dp(14), dp(16), dp(14));
        tile.setMinimumHeight(dp(96));

        LinearLayout topRow = new LinearLayout(owner);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);
        tile.addView(topRow, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout iconBadge = new FrameLayout(owner);
        iconBadge.setBackground(createRoundedDrawable(0x2E000000, 0x24FFFFFF, dp(1), dp(11)));
        topRow.addView(iconBadge, new LinearLayout.LayoutParams(dp(36), dp(36)));

        GlyphIconView iconView = new GlyphIconView(owner, GlyphType.CODE, COLOR_TEXT_PRIMARY);
        iconBadge.addView(iconView, new FrameLayout.LayoutParams(dp(19), dp(19), Gravity.CENTER));

        View spacer = new View(owner);
        topRow.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));

        TextView editBadge = new TextView(owner);
        editBadge.setText("Edit");
        editBadge.setTextColor(COLOR_ON_LIME);
        editBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        editBadge.setTypeface(mediumTypeface, Typeface.BOLD);
        editBadge.setPadding(dp(8), dp(3), dp(8), dp(3));
        editBadge.setBackground(createRoundedDrawable(COLOR_ACCENT_LIME, 0, 0, dp(999)));
        editBadge.setVisibility(View.GONE);
        topRow.addView(editBadge, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView titleView = new TextView(owner);
        titleView.setTextColor(COLOR_TEXT_PRIMARY);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        titleView.setTypeface(mediumTypeface, Typeface.BOLD);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        titleLp.topMargin = dp(14);
        tile.addView(titleView, titleLp);

        TextView subtitleView = new TextView(owner);
        subtitleView.setTextColor(0xCCFFFFFF);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        subtitleView.setSingleLine(true);
        subtitleView.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(2);
        tile.addView(subtitleView, subLp);

        TileHolder holder = new TileHolder(slotIndex, tile, iconView, editBadge, titleView, subtitleView, initialCommand);
        tile.setOnClickListener(v -> {
            if (editMode) {
                showTileAssignmentDialog(holder);
            } else {
                dispatchCommand(holder.command);
            }
        });
        bindTile(holder);
        return holder;
    }

    private void bindTile(TileHolder holder) {
        ShortcutSpec spec = findShortcutSpec(holder.command);
        if (spec == null) {
            spec = findShortcutSpec(DEFAULT_TILE_COMMANDS[holder.slotIndex]);
        }
        holder.command = spec.command;
        holder.iconView.setGlyph(spec.glyph);
        holder.titleView.setText(spec.label);
        holder.subtitleView.setText(editMode ? "Tap to reassign" : spec.subtitle);
        holder.subtitleView.setTextColor(editMode ? COLOR_ACCENT_LIME : 0xCCFFFFFF);
        holder.editBadgeView.setVisibility(editMode ? View.VISIBLE : View.GONE);
        holder.container.setContentDescription(editMode
                ? "Edit " + spec.label + " shortcut"
                : spec.label);

        GradientDrawable tileBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] { spec.bgStart, spec.bgEnd });
        tileBg.setCornerRadius(dp(18));
        tileBg.setStroke(editMode ? dp(2) : dp(1), editMode ? COLOR_ACCENT_LIME : spec.borderColor);
        holder.container.setBackground(createRippleDrawable(tileBg, COLOR_RIPPLE_LIGHT));
    }

    private void refreshEditModeUi() {
        editHintView.setVisibility(editMode ? View.VISIBLE : View.GONE);
        if (editMode) {
            editToggleView.setText("Done");
            editToggleView.setTextColor(COLOR_ON_LIME);
            editToggleView.setBackground(createRippleDrawable(
                    createRoundedDrawable(COLOR_ACCENT_LIME, 0, 0, dp(999)),
                    COLOR_RIPPLE_DARK));
        } else {
            editToggleView.setText("Edit");
            editToggleView.setTextColor(COLOR_TEXT_PRIMARY);
            editToggleView.setBackground(createRippleDrawable(
                    createRoundedDrawable(COLOR_CARD, COLOR_CARD_BORDER, dp(1), dp(999)),
                    COLOR_RIPPLE_LIGHT));
        }
        if (tileHolders != null) {
            for (TileHolder holder : tileHolders) {
                bindTile(holder);
            }
        }
    }

    private void showTileAssignmentDialog(TileHolder holder) {
        if (owner.isFinishing() || owner.isDestroyed()) {
            return;
        }
        if (activeDialog != null && activeDialog.isShowing()) {
            activeDialog.dismiss();
        }

        LinearLayout dialogRoot = new LinearLayout(owner);
        dialogRoot.setOrientation(LinearLayout.VERTICAL);
        dialogRoot.setPadding(dp(20), dp(20), dp(20), dp(14));
        dialogRoot.setBackground(createRoundedDrawable(COLOR_CARD, COLOR_CARD_BORDER, dp(1), dp(20)));

        TextView dialogTitle = new TextView(owner);
        dialogTitle.setText("Assign Shortcut");
        dialogTitle.setTextColor(COLOR_TEXT_PRIMARY);
        dialogTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        dialogTitle.setTypeface(mediumTypeface, Typeface.BOLD);
        dialogRoot.addView(dialogTitle);

        TextView dialogSub = new TextView(owner);
        dialogSub.setText("Choose a command for Tile " + (holder.slotIndex + 1));
        dialogSub.setTextColor(COLOR_TEXT_SECONDARY);
        dialogSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = dp(3);
        subLp.bottomMargin = dp(14);
        dialogRoot.addView(dialogSub, subLp);

        ScrollView listScroll = new ScrollView(owner);
        listScroll.setVerticalScrollBarEnabled(false);
        LinearLayout listContainer = new LinearLayout(owner);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(listContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int screenHeight = owner.getResources().getDisplayMetrics().heightPixels;
        int maxDialogHeight = (int) (screenHeight * 0.72f);
        int listMaxHeight = Math.max(dp(150), maxDialogHeight - dp(156));
        LinearLayout.LayoutParams scrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, listMaxHeight);
        dialogRoot.addView(listScroll, scrollLp);

        AlertDialog dialog = new AlertDialog.Builder(owner)
                .setView(dialogRoot)
                .create();

        for (int i = 0; i < SHORTCUT_SPECS.length; i++) {
            final ShortcutSpec spec = SHORTCUT_SPECS[i];
            boolean selected = spec.command.equals(holder.command);

            LinearLayout row = new LinearLayout(owner);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setClickable(true);
            row.setFocusable(true);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            GradientDrawable rowBg = createRoundedDrawable(
                    selected ? 0xFF283022 : COLOR_CARD_INNER,
                    selected ? COLOR_ACCENT_LIME : COLOR_CARD_BORDER,
                    dp(1), dp(13));
            row.setBackground(createRippleDrawable(rowBg, COLOR_RIPPLE_LIGHT));

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < SHORTCUT_SPECS.length - 1) {
                rowLp.bottomMargin = dp(8);
            }
            listContainer.addView(row, rowLp);

            FrameLayout swatch = new FrameLayout(owner);
            GradientDrawable swatchBg = new GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    new int[] { spec.bgStart, spec.bgEnd });
            swatchBg.setCornerRadius(dp(10));
            swatch.setBackground(swatchBg);
            LinearLayout.LayoutParams swatchLp = new LinearLayout.LayoutParams(dp(34), dp(34));
            swatchLp.rightMargin = dp(12);
            row.addView(swatch, swatchLp);

            GlyphIconView icon = new GlyphIconView(owner, spec.glyph, COLOR_TEXT_PRIMARY);
            swatch.addView(icon, new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.CENTER));

            LinearLayout textCol = new LinearLayout(owner);
            textCol.setOrientation(LinearLayout.VERTICAL);
            row.addView(textCol, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView nameView = new TextView(owner);
            nameView.setText(spec.label);
            nameView.setTextColor(COLOR_TEXT_PRIMARY);
            nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
            nameView.setTypeface(mediumTypeface, Typeface.BOLD);
            textCol.addView(nameView);

            TextView descView = new TextView(owner);
            descView.setText(spec.subtitle);
            descView.setTextColor(COLOR_TEXT_SECONDARY);
            descView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
            textCol.addView(descView);

            if (selected) {
                GlyphIconView check = new GlyphIconView(owner, GlyphType.CHECK, COLOR_ACCENT_LIME);
                row.addView(check, new LinearLayout.LayoutParams(dp(18), dp(18)));
            }

            row.setOnClickListener(v -> {
                holder.command = spec.command;
                saveTileCommand(holder.slotIndex, spec.command);
                bindTile(holder);
                dialog.dismiss();
            });
        }

        LinearLayout footer = new LinearLayout(owner);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.END);
        LinearLayout.LayoutParams footerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        footerLp.topMargin = dp(12);
        dialogRoot.addView(footer, footerLp);

        TextView cancelBtn = new TextView(owner);
        cancelBtn.setText("Cancel");
        cancelBtn.setTextColor(COLOR_TEXT_SECONDARY);
        cancelBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        cancelBtn.setTypeface(mediumTypeface, Typeface.BOLD);
        cancelBtn.setPadding(dp(16), dp(10), dp(16), dp(10));
        cancelBtn.setClickable(true);
        cancelBtn.setFocusable(true);
        cancelBtn.setBackground(createRippleDrawable(
                createRoundedDrawable(Color.TRANSPARENT, 0, 0, dp(10)),
                COLOR_RIPPLE_LIGHT));
        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        footer.addView(cancelBtn);

        dialog.setOnDismissListener(d -> {
            if (activeDialog == dialog) {
                activeDialog = null;
            }
        });
        activeDialog = dialog;
        dialog.show();

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int screenWidth = owner.getResources().getDisplayMetrics().widthPixels;
            int desiredWidth = Math.min(screenWidth - dp(32), dp(420));
            window.setLayout(desiredWidth, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private void updateControls(JSONObject data) {
        String title = readString(data, "title");
        String artist = readString(data, "artist");
        String player = readString(data, "player");
        boolean playing = readBoolean(data, "playing");
        double position = readNonNegativeDouble(data, "position");
        double duration = readNonNegativeDouble(data, "duration");

        boolean hasTrack = title != null || artist != null;

        if (title != null) {
            mediaTitleView.setText(title);
            mediaTitleView.setTextColor(COLOR_TEXT_PRIMARY);
        } else {
            mediaTitleView.setText("Nothing Playing");
            mediaTitleView.setTextColor(COLOR_TEXT_SECONDARY);
        }

        if (artist != null) {
            mediaArtistView.setText(artist);
            mediaArtistView.setTextColor(COLOR_TEXT_SECONDARY);
        } else {
            mediaArtistView.setText(hasTrack ? "Unknown Artist" : "Unavailable");
            mediaArtistView.setTextColor(COLOR_TEXT_MUTED);
        }

        if (player != null) {
            playerBadgeText.setText(player);
            playerBadgeText.setTextColor(playing ? COLOR_ACCENT_LIME : COLOR_TEXT_PRIMARY);
            playerDotView.setDotColor(playing ? COLOR_ACCENT_LIME : COLOR_TEXT_SECONDARY);
        } else {
            playerBadgeText.setText("Unavailable");
            playerBadgeText.setTextColor(COLOR_TEXT_MUTED);
            playerDotView.setDotColor(COLOR_TEXT_MUTED);
        }

        if (playing) {
            mediaStateView.setText("Playing");
            mediaStateView.setTextColor(COLOR_ACCENT_LIME);
        } else if (hasTrack || player != null) {
            mediaStateView.setText("Paused");
            mediaStateView.setTextColor(COLOR_TEXT_SECONDARY);
        } else {
            mediaStateView.setText("Idle");
            mediaStateView.setTextColor(COLOR_TEXT_MUTED);
        }

        albumArtView.setPlaying(playing);
        playPauseIconView.setGlyph(playing ? GlyphType.PAUSE : GlyphType.PLAY);
        playPauseButton.setContentDescription(playing ? "Pause" : "Play");

        boolean hasPos = !Double.isNaN(position);
        boolean hasDur = !Double.isNaN(duration) && duration > 0.0;
        mediaPositionView.setText(hasPos ? formatClock(position) : "--:--");
        mediaDurationView.setText(hasDur ? formatClock(duration) : "--:--");
        if (hasPos && hasDur) {
            float fraction = (float) Math.max(0.0, Math.min(1.0, position / duration));
            mediaProgressView.setProgress(fraction);
        } else {
            mediaProgressView.setUnavailable();
        }
    }

    // -------------------------------------------------------------------------
    // Command & Persistence Helpers
    // -------------------------------------------------------------------------

    private void dispatchCommand(String command) {
        if (send == null || command == null) {
            return;
        }
        if (findShortcutSpec(command) != null) {
            send.accept(command);
        }
    }

    private String loadTileCommand(int slotIndex) {
        String saved = prefs.getString(PREF_TILE_PREFIX + slotIndex, null);
        if (saved != null && findShortcutSpec(saved) != null) {
            return saved;
        }
        return DEFAULT_TILE_COMMANDS[slotIndex];
    }

    private void saveTileCommand(int slotIndex, String command) {
        if (findShortcutSpec(command) != null) {
            prefs.edit().putString(PREF_TILE_PREFIX + slotIndex, command).apply();
        }
    }

    private static ShortcutSpec findShortcutSpec(String command) {
        if (command == null) {
            return null;
        }
        for (ShortcutSpec spec : SHORTCUT_SPECS) {
            if (spec.command.equals(command)) {
                return spec;
            }
        }
        return null;
    }

    // -------------------------------------------------------------------------
    // UI & Formatting Helpers
    // -------------------------------------------------------------------------

    private LinearLayout createCardContainer() {
        LinearLayout card = new LinearLayout(owner);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        card.setBackground(createRoundedDrawable(COLOR_CARD, COLOR_CARD_BORDER, dp(1), dp(20)));
        return card;
    }

    private TextView createSectionLabel(String text) {
        TextView label = new TextView(owner);
        label.setText(text);
        label.setTextColor(COLOR_TEXT_SECONDARY);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        label.setLetterSpacing(0.11f);
        label.setTypeface(mediumTypeface, Typeface.BOLD);
        return label;
    }

    private LinearLayout.LayoutParams createSectionLabelParams(int bottomMarginPx) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = bottomMarginPx;
        return lp;
    }

    private GradientDrawable createRoundedDrawable(int fillColor, int strokeColor, int strokePx, int radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fillColor);
        d.setCornerRadius(radiusPx);
        if (strokePx > 0 && strokeColor != 0) {
            d.setStroke(strokePx, strokeColor);
        }
        return d;
    }

    private Drawable createRippleDrawable(Drawable content, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    private static double readPercent(JSONObject data, String key) {
        double v = readNonNegativeDouble(data, key);
        if (Double.isNaN(v)) {
            return Double.NaN;
        }
        return Math.min(100.0, v);
    }

    private static double readNonNegativeDouble(JSONObject data, String key) {
        if (data == null || !data.has(key) || data.isNull(key)) {
            return Double.NaN;
        }
        double v = data.optDouble(key, Double.NaN);
        if (Double.isNaN(v) || Double.isInfinite(v) || v < 0.0) {
            return Double.NaN;
        }
        return v;
    }

    private static String readString(JSONObject data, String key) {
        if (data == null || !data.has(key) || data.isNull(key)) {
            return null;
        }
        String raw = data.optString(key, "");
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean readBoolean(JSONObject data, String key) {
        if (data == null || !data.has(key) || data.isNull(key)) {
            return false;
        }
        return data.optBoolean(key, false);
    }

    private static int colorForPercent(double percent) {
        if (percent >= 92.0) {
            return COLOR_ACCENT_CRIT;
        }
        if (percent >= 80.0) {
            return COLOR_ACCENT_WARN;
        }
        return COLOR_ACCENT_LIME;
    }

    private static String formatPercent(double percent) {
        if (Math.abs(percent - Math.rint(percent)) < 0.05) {
            return String.format(Locale.US, "%.0f%%", Math.rint(percent));
        }
        return String.format(Locale.US, "%.1f%%", percent);
    }

    private static String formatSpeed(double bytesPerSec) {
        if (bytesPerSec < 1024.0) {
            return String.format(Locale.US, "%.0f B/s", bytesPerSec);
        }
        double kb = bytesPerSec / 1024.0;
        if (kb < 1024.0) {
            return String.format(Locale.US, "%.1f KB/s", kb);
        }
        double mb = kb / 1024.0;
        if (mb < 1024.0) {
            return String.format(Locale.US, "%.2f MB/s", mb);
        }
        double gb = mb / 1024.0;
        return String.format(Locale.US, "%.2f GB/s", gb);
    }

    private static String formatUptime(double seconds) {
        long total = Math.max(0L, (long) Math.floor(seconds));
        long days = total / 86400L;
        long hours = (total % 86400L) / 3600L;
        long minutes = (total % 3600L) / 60L;
        long secs = total % 60L;
        if (days > 0) {
            return String.format(Locale.US, "%dd %dh %dm", days, hours, minutes);
        }
        if (hours > 0) {
            return String.format(Locale.US, "%dh %dm %ds", hours, minutes, secs);
        }
        if (minutes > 0) {
            return String.format(Locale.US, "%dm %ds", minutes, secs);
        }
        return String.format(Locale.US, "%ds", secs);
    }

    private static String formatClock(double seconds) {
        long total = Math.max(0L, (long) Math.floor(seconds));
        long hours = total / 3600L;
        long minutes = (total % 3600L) / 60L;
        long secs = total % 60L;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs);
        }
        return String.format(Locale.US, "%d:%02d", minutes, secs);
    }

    // -------------------------------------------------------------------------
    // Data Holders
    // -------------------------------------------------------------------------

    private static final class ShortcutSpec {
        final String command;
        final String label;
        final String subtitle;
        final GlyphType glyph;
        final int bgStart;
        final int bgEnd;
        final int borderColor;

        ShortcutSpec(String command, String label, String subtitle, GlyphType glyph,
                     int bgStart, int bgEnd, int borderColor) {
            this.command = command;
            this.label = label;
            this.subtitle = subtitle;
            this.glyph = glyph;
            this.bgStart = bgStart;
            this.bgEnd = bgEnd;
            this.borderColor = borderColor;
        }
    }

    private static final class MetricRow {
        final LinearLayout root;
        final GlyphIconView iconView;
        final TextView valueView;
        final UsageBarView barView;

        MetricRow(LinearLayout root, GlyphIconView iconView, TextView valueView, UsageBarView barView) {
            this.root = root;
            this.iconView = iconView;
            this.valueView = valueView;
            this.barView = barView;
        }
    }

    private static final class TileHolder {
        final int slotIndex;
        final LinearLayout container;
        final GlyphIconView iconView;
        final TextView editBadgeView;
        final TextView titleView;
        final TextView subtitleView;
        String command;

        TileHolder(int slotIndex, LinearLayout container, GlyphIconView iconView,
                   TextView editBadgeView, TextView titleView, TextView subtitleView, String command) {
            this.slotIndex = slotIndex;
            this.container = container;
            this.iconView = iconView;
            this.editBadgeView = editBadgeView;
            this.titleView = titleView;
            this.subtitleView = subtitleView;
            this.command = command;
        }
    }

    private enum GlyphType {
        CPU, RAM, GPU, DISK, DOWNLOAD, UPLOAD, UPTIME,
        PREVIOUS, PLAY, PAUSE, NEXT,
        CODE, BROWSER, MUSIC, CAPTURE, MUTE, LOCK, FILES, CLIPBOARD, TRANSFER,
        CHECK
    }

    // -------------------------------------------------------------------------
    // Custom Views
    // -------------------------------------------------------------------------

    private static final class StatusDotView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        StatusDotView(Context context) {
            super(context);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(COLOR_TEXT_MUTED);
        }

        void setDotColor(int color) {
            if (paint.getColor() != color) {
                paint.setColor(color);
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float r = Math.min(getWidth(), getHeight()) * 0.5f;
            canvas.drawCircle(getWidth() * 0.5f, getHeight() * 0.5f, r, paint);
        }
    }

    private static final class UsageBarView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint stripePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF trackRect = new RectF();
        private final RectF fillRect = new RectF();
        private final Path clipPath = new Path();
        private final float stripeStep;
        private final float stripeWidth;

        private boolean available;
        private float targetFraction;
        private float displayFraction;
        private int cachedShaderWidth;
        private int cachedShaderColor;
        private ValueAnimator animator;

        UsageBarView(Context context) {
            super(context);
            float d = context.getResources().getDisplayMetrics().density;
            stripeStep = 10f * d;
            stripeWidth = 3f * d;
            trackPaint.setStyle(Paint.Style.FILL);
            stripePaint.setStyle(Paint.Style.STROKE);
            stripePaint.setStrokeWidth(stripeWidth);
            stripePaint.setColor(COLOR_TRACK_STRIPE);
            fillPaint.setStyle(Paint.Style.FILL);
        }

        void setUnavailable() {
            cancelAnimator();
            available = false;
            targetFraction = 0f;
            displayFraction = 0f;
            invalidate();
        }

        void setPercentage(float percent) {
            float clamped = Math.max(0f, Math.min(100f, percent));
            float nextFraction = clamped / 100f;
            boolean wasAvailable = available;
            available = true;
            targetFraction = nextFraction;

            if (wasAvailable && isAttachedToWindow() && getWidth() > 0
                    && Math.abs(displayFraction - nextFraction) > 0.002f) {
                cancelAnimator();
                animator = ValueAnimator.ofFloat(displayFraction, nextFraction);
                animator.setDuration(220L);
                animator.setInterpolator(new DecelerateInterpolator());
                animator.addUpdateListener(a -> {
                    displayFraction = (Float) a.getAnimatedValue();
                    invalidate();
                });
                animator.start();
            } else {
                cancelAnimator();
                displayFraction = nextFraction;
                invalidate();
            }
        }

        private void cancelAnimator() {
            if (animator != null) {
                animator.cancel();
                animator = null;
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            cancelAnimator();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            float radius = h * 0.5f;
            trackRect.set(0f, 0f, w, h);

            if (!available) {
                trackPaint.setColor(COLOR_TRACK_UNAVAILABLE);
                canvas.drawRoundRect(trackRect, radius, radius, trackPaint);

                clipPath.reset();
                clipPath.addRoundRect(trackRect, radius, radius, Path.Direction.CW);
                canvas.save();
                canvas.clipPath(clipPath);
                for (float x = -h; x < w + h; x += stripeStep) {
                    canvas.drawLine(x, h, x + h, 0f, stripePaint);
                }
                canvas.restore();
                return;
            }

            trackPaint.setColor(COLOR_TRACK);
            canvas.drawRoundRect(trackRect, radius, radius, trackPaint);

            if (displayFraction > 0.001f) {
                float fillWidth = Math.max(h, w * displayFraction);
                if (fillWidth > w) {
                    fillWidth = w;
                }
                fillRect.set(0f, 0f, fillWidth, h);
                float pct = targetFraction * 100f;
                int endColor = colorForPercent(pct);
                if (cachedShaderWidth != w || cachedShaderColor != endColor) {
                    int startColor = endColor == COLOR_ACCENT_LIME ? COLOR_ACCENT_LIME_DEEP : endColor;
                    fillPaint.setShader(new LinearGradient(
                            0f, 0f, w, 0f, startColor, endColor, Shader.TileMode.CLAMP));
                    cachedShaderWidth = w;
                    cachedShaderColor = endColor;
                }
                canvas.drawRoundRect(fillRect, radius, radius, fillPaint);
            }
        }
    }

    private static final class MediaProgressBarView extends View {
        private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF trackRect = new RectF();
        private final RectF fillRect = new RectF();
        private final float barHeight;
        private final float thumbRadius;

        private boolean available;
        private float progress;

        MediaProgressBarView(Context context) {
            super(context);
            float d = context.getResources().getDisplayMetrics().density;
            barHeight = 5f * d;
            thumbRadius = 5.5f * d;
            trackPaint.setStyle(Paint.Style.FILL);
            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(COLOR_ACCENT_LIME);
            thumbPaint.setStyle(Paint.Style.FILL);
            thumbPaint.setColor(COLOR_TEXT_PRIMARY);
        }

        void setUnavailable() {
            available = false;
            progress = 0f;
            invalidate();
        }

        void setProgress(float fraction) {
            available = true;
            progress = Math.max(0f, Math.min(1f, fraction));
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            float cy = h * 0.5f;
            float halfBar = barHeight * 0.5f;
            float inset = thumbRadius;
            float usableW = Math.max(0f, w - inset * 2f);
            float radius = halfBar;

            trackPaint.setColor(available ? COLOR_TRACK : COLOR_TRACK_UNAVAILABLE);
            trackRect.set(inset, cy - halfBar, inset + usableW, cy + halfBar);
            canvas.drawRoundRect(trackRect, radius, radius, trackPaint);

            if (available && usableW > 0f) {
                float fillEnd = inset + usableW * progress;
                if (progress > 0f) {
                    float right = Math.min(inset + usableW, Math.max(inset + barHeight, fillEnd));
                    fillRect.set(inset, cy - halfBar, right, cy + halfBar);
                    canvas.drawRoundRect(fillRect, radius, radius, fillPaint);
                }
                canvas.drawCircle(fillEnd, cy, thumbRadius, fillPaint);
                canvas.drawCircle(fillEnd, cy, thumbRadius * 0.45f, thumbPaint);
            }
        }
    }

    private static final class AlbumArtView extends View {
        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint glowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint discPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint notePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final Path clipPath = new Path();
        private final Path sheenPath = new Path();
        private final float cornerRadius;

        private boolean playing;

        AlbumArtView(Context context) {
            super(context);
            float d = context.getResources().getDisplayMetrics().density;
            cornerRadius = 16f * d;

            ringPaint.setStyle(Paint.Style.STROKE);
            ringPaint.setStrokeWidth(1.25f * d);
            ringPaint.setColor(0x38FFF1DC);

            sheenPaint.setStyle(Paint.Style.FILL);
            sheenPaint.setColor(0x22FFFFFF);

            discPaint.setStyle(Paint.Style.FILL);

            notePaint.setStyle(Paint.Style.FILL);
            notePaint.setColor(0xFFFFF6EA);

            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setStrokeWidth(1.5f * d);
        }

        void setPlaying(boolean isPlaying) {
            if (playing != isPlaying) {
                playing = isPlaying;
                invalidate();
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            if (w <= 0 || h <= 0) {
                return;
            }
            bounds.set(0f, 0f, w, h);
            clipPath.reset();
            clipPath.addRoundRect(bounds, cornerRadius, cornerRadius, Path.Direction.CW);

            bgPaint.setShader(new LinearGradient(
                    0f, 0f, w, h,
                    new int[] { 0xFFFFAE42, 0xFFF25E18, 0xFFAC260E },
                    new float[] { 0f, 0.55f, 1f },
                    Shader.TileMode.CLAMP));

            glowPaint.setShader(new RadialGradient(
                    w * 0.30f, h * 0.28f, w * 0.72f,
                    0x66FFE2A8, 0x00FF7B24,
                    Shader.TileMode.CLAMP));

            sheenPath.reset();
            sheenPath.moveTo(0f, 0f);
            sheenPath.lineTo(w * 0.68f, 0f);
            sheenPath.lineTo(w * 0.24f, h);
            sheenPath.lineTo(0f, h);
            sheenPath.close();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            float cx = w * 0.5f;
            float cy = h * 0.5f;
            float minDim = Math.min(w, h);

            canvas.save();
            canvas.clipPath(clipPath);

            canvas.drawRect(bounds, bgPaint);
            canvas.drawRect(bounds, glowPaint);
            canvas.drawPath(sheenPath, sheenPaint);

            // Stylized vinyl grooves
            canvas.drawCircle(cx, cy, minDim * 0.41f, ringPaint);
            canvas.drawCircle(cx, cy, minDim * 0.31f, ringPaint);

            // Dark translucent center disc
            discPaint.setColor(0x523B0E06);
            canvas.drawCircle(cx, cy, minDim * 0.24f, discPaint);

            // Stylized double-beam music note
            float s = minDim / 76f;
            notePaint.setStyle(Paint.Style.FILL);
            // Left and right note heads
            canvas.drawCircle(cx - 7.5f * s, cy + 8.5f * s, 4.2f * s, notePaint);
            canvas.drawCircle(cx + 6.5f * s, cy + 5.5f * s, 4.2f * s, notePaint);
            // Stems and top beam
            notePaint.setStyle(Paint.Style.STROKE);
            notePaint.setStrokeWidth(2.6f * s);
            notePaint.setStrokeCap(Paint.Cap.ROUND);
            notePaint.setStrokeJoin(Paint.Join.ROUND);
            canvas.drawLine(cx - 4.3f * s, cy + 8.0f * s, cx - 4.3f * s, cy - 8.5f * s, notePaint);
            canvas.drawLine(cx + 9.7f * s, cy + 5.0f * s, cx + 9.7f * s, cy - 11.5f * s, notePaint);
            notePaint.setStrokeWidth(3.4f * s);
            canvas.drawLine(cx - 4.3f * s, cy - 8.5f * s, cx + 9.7f * s, cy - 11.5f * s, notePaint);

            canvas.restore();

            // Subtle outer rim (highlighted when playing)
            borderPaint.setColor(playing ? 0xAAC4FA71 : 0x44FFD099);
            float halfStroke = borderPaint.getStrokeWidth() * 0.5f;
            canvas.drawRoundRect(
                    halfStroke, halfStroke, w - halfStroke, h - halfStroke,
                    cornerRadius - halfStroke, cornerRadius - halfStroke, borderPaint);
        }
    }

    private static final class GlyphIconView extends View {
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private GlyphType glyph;

        GlyphIconView(Context context, GlyphType glyph, int color) {
            super(context);
            this.glyph = glyph;
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeCap(Paint.Cap.ROUND);
            strokePaint.setStrokeJoin(Paint.Join.ROUND);
            strokePaint.setStrokeWidth(2.1f);
            strokePaint.setColor(color);

            fillPaint.setStyle(Paint.Style.FILL);
            fillPaint.setColor(color);
        }

        void setGlyph(GlyphType type) {
            if (glyph != type) {
                glyph = type;
                invalidate();
            }
        }

        void setTint(int color) {
            if (strokePaint.getColor() != color) {
                strokePaint.setColor(color);
                fillPaint.setColor(color);
                invalidate();
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0 || glyph == null) {
                return;
            }
            float size = Math.min(w, h);
            float scale = size / 24f;
            float dx = (w - size) * 0.5f;
            float dy = (h - size) * 0.5f;

            canvas.save();
            canvas.translate(dx, dy);
            canvas.scale(scale, scale);

            switch (glyph) {
                case CPU:
                    rect.set(6f, 6f, 18f, 18f);
                    canvas.drawRoundRect(rect, 2.5f, 2.5f, strokePaint);
                    rect.set(9.5f, 9.5f, 14.5f, 14.5f);
                    canvas.drawRoundRect(rect, 1f, 1f, fillPaint);
                    canvas.drawLine(9f, 2.5f, 9f, 5.5f, strokePaint);
                    canvas.drawLine(15f, 2.5f, 15f, 5.5f, strokePaint);
                    canvas.drawLine(9f, 18.5f, 9f, 21.5f, strokePaint);
                    canvas.drawLine(15f, 18.5f, 15f, 21.5f, strokePaint);
                    canvas.drawLine(2.5f, 9f, 5.5f, 9f, strokePaint);
                    canvas.drawLine(2.5f, 15f, 5.5f, 15f, strokePaint);
                    canvas.drawLine(18.5f, 9f, 21.5f, 9f, strokePaint);
                    canvas.drawLine(18.5f, 15f, 21.5f, 15f, strokePaint);
                    break;
                case RAM:
                    rect.set(3f, 7f, 21f, 16f);
                    canvas.drawRoundRect(rect, 2f, 2f, strokePaint);
                    canvas.drawLine(7f, 10f, 7f, 13f, strokePaint);
                    canvas.drawLine(12f, 10f, 12f, 13f, strokePaint);
                    canvas.drawLine(17f, 10f, 17f, 13f, strokePaint);
                    canvas.drawLine(6f, 16f, 6f, 19.5f, strokePaint);
                    canvas.drawLine(10f, 16f, 10f, 19.5f, strokePaint);
                    canvas.drawLine(14f, 16f, 14f, 19.5f, strokePaint);
                    canvas.drawLine(18f, 16f, 18f, 19.5f, strokePaint);
                    break;
                case GPU:
                    rect.set(3f, 6f, 21f, 18f);
                    canvas.drawRoundRect(rect, 2.5f, 2.5f, strokePaint);
                    canvas.drawCircle(9.5f, 12f, 3.2f, strokePaint);
                    canvas.drawCircle(9.5f, 12f, 1.1f, fillPaint);
                    canvas.drawLine(15.5f, 9.5f, 18f, 9.5f, strokePaint);
                    canvas.drawLine(15.5f, 12f, 18f, 12f, strokePaint);
                    canvas.drawLine(15.5f, 14.5f, 18f, 14.5f, strokePaint);
                    break;
                case DISK:
                    rect.set(4f, 4f, 20f, 20f);
                    canvas.drawRoundRect(rect, 3f, 3f, strokePaint);
                    canvas.drawCircle(12f, 10.5f, 4f, strokePaint);
                    canvas.drawCircle(12f, 10.5f, 1.2f, fillPaint);
                    canvas.drawLine(7.5f, 17f, 16.5f, 17f, strokePaint);
                    break;
                case DOWNLOAD:
                    canvas.drawLine(12f, 4f, 12f, 16.5f, strokePaint);
                    path.reset();
                    path.moveTo(7f, 12f);
                    path.lineTo(12f, 17.5f);
                    path.lineTo(17f, 12f);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawLine(5f, 20f, 19f, 20f, strokePaint);
                    break;
                case UPLOAD:
                    canvas.drawLine(12f, 17.5f, 12f, 5f, strokePaint);
                    path.reset();
                    path.moveTo(7f, 9.5f);
                    path.lineTo(12f, 4f);
                    path.lineTo(17f, 9.5f);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawLine(5f, 20f, 19f, 20f, strokePaint);
                    break;
                case UPTIME:
                    canvas.drawCircle(12f, 12f, 8.5f, strokePaint);
                    canvas.drawLine(12f, 7f, 12f, 12f, strokePaint);
                    canvas.drawLine(12f, 12f, 15.8f, 14.2f, strokePaint);
                    break;
                case PREVIOUS:
                    rect.set(5f, 6f, 7.6f, 18f);
                    canvas.drawRoundRect(rect, 1.2f, 1.2f, fillPaint);
                    path.reset();
                    path.moveTo(18.5f, 6.2f);
                    path.lineTo(9.2f, 12f);
                    path.lineTo(18.5f, 17.8f);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    break;
                case NEXT:
                    path.reset();
                    path.moveTo(5.5f, 6.2f);
                    path.lineTo(14.8f, 12f);
                    path.lineTo(5.5f, 17.8f);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    rect.set(16.4f, 6f, 19f, 18f);
                    canvas.drawRoundRect(rect, 1.2f, 1.2f, fillPaint);
                    break;
                case PLAY:
                    path.reset();
                    path.moveTo(7.5f, 5.2f);
                    path.lineTo(19f, 12f);
                    path.lineTo(7.5f, 18.8f);
                    path.close();
                    canvas.drawPath(path, fillPaint);
                    break;
                case PAUSE:
                    rect.set(6.5f, 5.5f, 10.3f, 18.5f);
                    canvas.drawRoundRect(rect, 1.4f, 1.4f, fillPaint);
                    rect.set(13.7f, 5.5f, 17.5f, 18.5f);
                    canvas.drawRoundRect(rect, 1.4f, 1.4f, fillPaint);
                    break;
                case CODE:
                    path.reset();
                    path.moveTo(8.5f, 7.5f);
                    path.lineTo(4f, 12f);
                    path.lineTo(8.5f, 16.5f);
                    canvas.drawPath(path, strokePaint);
                    path.reset();
                    path.moveTo(15.5f, 7.5f);
                    path.lineTo(20f, 12f);
                    path.lineTo(15.5f, 16.5f);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawLine(13.5f, 6f, 10.5f, 18f, strokePaint);
                    break;
                case BROWSER:
                    canvas.drawCircle(12f, 12f, 8.5f, strokePaint);
                    canvas.drawLine(3.8f, 12f, 20.2f, 12f, strokePaint);
                    rect.set(8.2f, 3.5f, 15.8f, 20.5f);
                    canvas.drawOval(rect, strokePaint);
                    break;
                case MUSIC:
                    canvas.drawCircle(8f, 17.2f, 2.6f, fillPaint);
                    canvas.drawCircle(16.8f, 15.2f, 2.6f, fillPaint);
                    canvas.drawLine(10.1f, 17f, 10.1f, 6.8f, strokePaint);
                    canvas.drawLine(18.9f, 15f, 18.9f, 5f, strokePaint);
                    canvas.drawLine(10.1f, 6.8f, 18.9f, 5f, strokePaint);
                    break;
                case CAPTURE:
                    rect.set(3.5f, 7f, 20.5f, 19f);
                    canvas.drawRoundRect(rect, 2.5f, 2.5f, strokePaint);
                    path.reset();
                    path.moveTo(8f, 7f);
                    path.lineTo(9.5f, 4.5f);
                    path.lineTo(14.5f, 4.5f);
                    path.lineTo(16f, 7f);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawCircle(12f, 13f, 3.2f, strokePaint);
                    break;
                case MUTE:
                    path.reset();
                    path.moveTo(4f, 9.5f);
                    path.lineTo(7.5f, 9.5f);
                    path.lineTo(12f, 6f);
                    path.lineTo(12f, 18f);
                    path.lineTo(7.5f, 14.5f);
                    path.lineTo(4f, 14.5f);
                    path.close();
                    canvas.drawPath(path, strokePaint);
                    canvas.drawLine(15.5f, 9.5f, 20f, 14.5f, strokePaint);
                    canvas.drawLine(20f, 9.5f, 15.5f, 14.5f, strokePaint);
                    break;
                case LOCK:
                    rect.set(5.5f, 10.5f, 18.5f, 20f);
                    canvas.drawRoundRect(rect, 2.5f, 2.5f, strokePaint);
                    rect.set(8.5f, 4.5f, 15.5f, 11.5f);
                    canvas.drawArc(rect, 180f, 180f, false, strokePaint);
                    canvas.drawLine(8.5f, 8f, 8.5f, 10.5f, strokePaint);
                    canvas.drawLine(15.5f, 8f, 15.5f, 10.5f, strokePaint);
                    canvas.drawCircle(12f, 15.2f, 1.4f, fillPaint);
                    break;
                case FILES:
                    path.reset();
                    path.moveTo(3.5f, 7f);
                    path.lineTo(9.5f, 7f);
                    path.lineTo(11.5f, 9.2f);
                    path.lineTo(20.5f, 9.2f);
                    path.lineTo(20.5f, 18.5f);
                    path.lineTo(3.5f, 18.5f);
                    path.close();
                    canvas.drawPath(path, strokePaint);
                    break;
                case CLIPBOARD:
                    rect.set(5.5f, 5.5f, 18.5f, 20.5f);
                    canvas.drawRoundRect(rect, 2.2f, 2.2f, strokePaint);
                    rect.set(9f, 3.5f, 15f, 7f);
                    canvas.drawRoundRect(rect, 1.2f, 1.2f, strokePaint);
                    canvas.drawLine(9f, 12f, 15f, 12f, strokePaint);
                    canvas.drawLine(9f, 15.5f, 13.5f, 15.5f, strokePaint);
                    break;
                case TRANSFER:
                    canvas.drawLine(4.5f, 8.5f, 19.5f, 8.5f, strokePaint);
                    path.reset();
                    path.moveTo(15.5f, 5f);
                    path.lineTo(19.5f, 8.5f);
                    path.lineTo(15.5f, 12f);
                    canvas.drawPath(path, strokePaint);
                    canvas.drawLine(19.5f, 15.5f, 4.5f, 15.5f, strokePaint);
                    path.reset();
                    path.moveTo(8.5f, 12f);
                    path.lineTo(4.5f, 15.5f);
                    path.lineTo(8.5f, 19f);
                    canvas.drawPath(path, strokePaint);
                    break;
                case CHECK:
                    path.reset();
                    path.moveTo(5f, 12.5f);
                    path.lineTo(9.8f, 17.2f);
                    path.lineTo(19f, 7.5f);
                    canvas.drawPath(path, strokePaint);
                    break;
            }

            canvas.restore();
        }
    }
}
