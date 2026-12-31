package com.dopinder.g10ir;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int REQ_BT_PERM = 101;

    private static final int COL_BG        = 0xFF0F172A;
    private static final int COL_CARD      = 0xFF1E293B;
    private static final int COL_CARD_SEL  = 0xFF263549;
    private static final int COL_ACCENT    = 0xFF38BDF8;
    private static final int COL_ACCENT_DK = 0xFF0284C7;
    private static final int COL_GOLD      = 0xFFFBBF24;
    private static final int COL_TEXT      = 0xFFF1F5F9;
    private static final int COL_MUTED     = 0xFF94A3B8;
    private static final int COL_OK        = 0xFF4ADE80;
    private static final int COL_ERR       = 0xFFF87171;

    private final ExecutorService ioPool = Executors.newSingleThreadExecutor();
    private final G10BleFlasher flasher = new G10BleFlasher();
    private final IrdbClient irdb = new IrdbClient();

    private EdidDetector.TvInfo tvInfo;
    private List<TvPresets.Preset> builtInPresets;
    private final List<BluetoothDevice> bondedDevices = new ArrayList<>();
    private final boolean[] buttonEnabled = new boolean[]{true, true, true, true, true};
    private final Button[] toggleChips = new Button[5];

    private TvPresets.Preset currentPreset;
    private int selectedDeviceIdx = -1;
    private boolean busy = false;
    private boolean onlineMode = false;
    private boolean irdbTvAudioOnly = true;
    private String irdbSelectedBrand = null;
    private Map<String, List<IrdbClient.CodeEntry>> irdbIndex = null;

    private TextView subtitleLabel;
    private Button tabBuiltInBtn;
    private Button tabOnlineBtn;
    private Button switchRemoteBtn;
    private LinearLayout leftListContainer;
    private ScrollView leftScroll;

    private TextView detailTitle;
    private TextView detailProto;
    private TextView detailNotes;
    private Button flashBtn;
    private Button clearBtn;
    private TextView statusBadge;
    private TextView logText;
    private ScrollView logScroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        tvInfo = EdidDetector.detect(this);
        builtInPresets = TvPresets.builtIn(tvInfo.brand);
        buildUi();
        checkPermissionAndLoadDevices();
        renderBuiltInList();
        if (!builtInPresets.isEmpty()) {
            showPreset(builtInPresets.get(0));
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        flasher.close();
        ioPool.shutdownNow();
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private StateListDrawable makeCardSelector(int normalColor, int strokeColor, int radiusDp) {
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(COL_CARD_SEL);
        focused.setCornerRadius(dp(radiusDp));
        focused.setStroke(dp(3), strokeColor);

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(normalColor);
        normal.setCornerRadius(dp(radiusDp));
        normal.setStroke(dp(1), 0xFF334155);

        GradientDrawable disabled = new GradientDrawable();
        disabled.setColor(0xFF131B2E);
        disabled.setCornerRadius(dp(radiusDp));
        disabled.setStroke(dp(1), 0xFF1E293B);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{-android.R.attr.state_enabled}, disabled);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{android.R.attr.state_pressed}, focused);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    private StateListDrawable makePrimaryButtonSelector() {
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(COL_ACCENT);
        focused.setCornerRadius(dp(10));
        focused.setStroke(dp(3), Color.WHITE);

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(COL_ACCENT_DK);
        normal.setCornerRadius(dp(10));

        GradientDrawable disabled = new GradientDrawable();
        disabled.setColor(0xFF334155);
        disabled.setCornerRadius(dp(10));

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{-android.R.attr.state_enabled}, disabled);
        sld.addState(new int[]{android.R.attr.state_focused}, focused);
        sld.addState(new int[]{android.R.attr.state_pressed}, focused);
        sld.addState(new int[]{}, normal);
        return sld;
    }

    private Button makeHeaderButton(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(COL_TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setBackground(makeCardSelector(COL_CARD, COL_ACCENT, 8));
        b.setPadding(dp(14), dp(7), dp(14), dp(7));
        b.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(8);
        b.setLayoutParams(lp);
        return b;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COL_BG);
        root.setPadding(dp(36), dp(22), dp(36), dp(22));

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(14));

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView appTitle = new TextView(this);
        appTitle.setText("G10 IR Programmer");
        appTitle.setTextColor(COL_TEXT);
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        appTitle.setTypeface(Typeface.DEFAULT_BOLD);
        titleBox.addView(appTitle);

        subtitleLabel = new TextView(this);
        subtitleLabel.setTextColor(COL_ACCENT);
        subtitleLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        subtitleLabel.setSingleLine(true);
        subtitleLabel.setEllipsize(TextUtils.TruncateAt.END);
        titleBox.addView(subtitleLabel);

        header.addView(titleBox);

        tabBuiltInBtn = makeHeaderButton("Built-in");
        tabBuiltInBtn.setOnClickListener(v -> {
            onlineMode = false;
            updateTabStyles();
            renderBuiltInList();
        });
        header.addView(tabBuiltInBtn);

        tabOnlineBtn = makeHeaderButton("Online IRDB");
        tabOnlineBtn.setOnClickListener(v -> {
            onlineMode = true;
            updateTabStyles();
            openOnlineIrdb();
        });
        header.addView(tabOnlineBtn);

        switchRemoteBtn = makeHeaderButton("Switch Remote");
        switchRemoteBtn.setOnClickListener(v -> cycleRemote());
        header.addView(switchRemoteBtn);

        root.addView(header);

        // Main 2-pane layout
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Left pane
        leftScroll = new ScrollView(this);
        LinearLayout.LayoutParams leftLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.42f);
        leftLp.rightMargin = dp(20);
        leftScroll.setLayoutParams(leftLp);
        leftScroll.setVerticalScrollBarEnabled(true);

        leftListContainer = new LinearLayout(this);
        leftListContainer.setOrientation(LinearLayout.VERTICAL);
        leftListContainer.setPadding(dp(2), dp(2), dp(6), dp(2));
        leftScroll.addView(leftListContainer);
        content.addView(leftScroll);

        // Right pane
        LinearLayout rightPane = new LinearLayout(this);
        rightPane.setOrientation(LinearLayout.VERTICAL);
        rightPane.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 0.58f));
        GradientDrawable rightBg = new GradientDrawable();
        rightBg.setColor(COL_CARD);
        rightBg.setCornerRadius(dp(12));
        rightBg.setStroke(dp(1), 0xFF334155);
        rightPane.setBackground(rightBg);
        rightPane.setPadding(dp(22), dp(18), dp(22), dp(18));

        detailTitle = new TextView(this);
        detailTitle.setTextColor(COL_TEXT);
        detailTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        detailTitle.setTypeface(Typeface.DEFAULT_BOLD);
        detailTitle.setSingleLine(true);
        detailTitle.setEllipsize(TextUtils.TruncateAt.END);
        rightPane.addView(detailTitle);

        detailProto = new TextView(this);
        detailProto.setTextColor(COL_ACCENT);
        detailProto.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        detailProto.setPadding(0, dp(3), 0, dp(6));
        rightPane.addView(detailProto);

        detailNotes = new TextView(this);
        detailNotes.setTextColor(COL_MUTED);
        detailNotes.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        detailNotes.setPadding(0, 0, 0, dp(10));
        rightPane.addView(detailNotes);

        // Per-button toggle chips
        TextView btnHeader = new TextView(this);
        btnHeader.setText("Buttons to program (toggle to keep/skip):");
        btnHeader.setTextColor(COL_MUTED);
        btnHeader.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        btnHeader.setPadding(0, 0, 0, dp(6));
        rightPane.addView(btnHeader);

        LinearLayout chipRow = new LinearLayout(this);
        chipRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        crLp.bottomMargin = dp(12);
        chipRow.setLayoutParams(crLp);

        for (int i = 0; i < 5; i++) {
            final int idx = i;
            Button chip = new Button(this);
            chip.setAllCaps(false);
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            chip.setPadding(dp(6), dp(8), dp(6), dp(8));
            chip.setFocusable(true);
            chip.setSingleLine(true);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i < 4) clp.rightMargin = dp(6);
            chip.setLayoutParams(clp);
            chip.setOnClickListener(v -> {
                buttonEnabled[idx] = !buttonEnabled[idx];
                refreshButtonChips();
            });
            toggleChips[i] = chip;
            chipRow.addView(chip);
        }
        rightPane.addView(chipRow);

        // Action row: Program + Clear Selected
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams arLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        arLp.bottomMargin = dp(10);
        actionRow.setLayoutParams(arLp);

        flashBtn = new Button(this);
        flashBtn.setText("Program Selected");
        flashBtn.setAllCaps(false);
        flashBtn.setTextColor(Color.WHITE);
        flashBtn.setTypeface(Typeface.DEFAULT_BOLD);
        flashBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        flashBtn.setBackground(makePrimaryButtonSelector());
        flashBtn.setPadding(dp(18), dp(11), dp(18), dp(11));
        flashBtn.setFocusable(true);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.6f);
        flp.rightMargin = dp(10);
        flashBtn.setLayoutParams(flp);
        flashBtn.setOnClickListener(v -> startProgramming(false));
        actionRow.addView(flashBtn);

        clearBtn = new Button(this);
        clearBtn.setText("Clear Selected");
        clearBtn.setAllCaps(false);
        clearBtn.setTextColor(COL_ERR);
        clearBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        clearBtn.setBackground(makeCardSelector(0xFF172033, COL_ERR, 10));
        clearBtn.setPadding(dp(12), dp(11), dp(12), dp(11));
        clearBtn.setFocusable(true);
        clearBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        clearBtn.setOnClickListener(v -> startProgramming(true));
        actionRow.addView(clearBtn);

        rightPane.addView(actionRow);

        statusBadge = new TextView(this);
        statusBadge.setText("Pick a preset or browse Online IRDB, then press Program Selected.");
        statusBadge.setTextColor(COL_MUTED);
        statusBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        statusBadge.setTypeface(Typeface.DEFAULT_BOLD);
        statusBadge.setPadding(0, 0, 0, dp(8));
        rightPane.addView(statusBadge);

        logScroll = new ScrollView(this);
        logScroll.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        GradientDrawable logBg = new GradientDrawable();
        logBg.setColor(0xFF0B1120);
        logBg.setCornerRadius(dp(8));
        logScroll.setBackground(logBg);
        logScroll.setPadding(dp(12), dp(8), dp(12), dp(8));

        logText = new TextView(this);
        logText.setTextColor(0xFFCBD5E1);
        logText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        logText.setTypeface(Typeface.MONOSPACE);
        logText.setText("Ready.\n");
        logScroll.addView(logText);
        rightPane.addView(logScroll);

        content.addView(rightPane);
        root.addView(content);

        setContentView(root);
        updateTabStyles();
        updateSubtitle();
    }

    private void updateTabStyles() {
        tabBuiltInBtn.setTextColor(!onlineMode ? COL_ACCENT : COL_TEXT);
        tabOnlineBtn.setTextColor(onlineMode ? COL_ACCENT : COL_TEXT);
    }

    private Button makeListButton(String text, boolean highlight) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        b.setTextColor(highlight ? COL_GOLD : COL_TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setPadding(dp(14), dp(10), dp(14), dp(10));
        b.setBackground(makeCardSelector(COL_CARD, COL_ACCENT, 8));
        b.setFocusable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(7);
        b.setLayoutParams(lp);
        return b;
    }

    private void renderBuiltInList() {
        leftListContainer.removeAllViews();
        Button firstBtn = null;
        for (TvPresets.Preset p : builtInPresets) {
            String label = p.suggested ? ("★ " + p.name) : p.name;
            Button b = makeListButton(label, p.suggested);
            b.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus) showPreset(p);
            });
            b.setOnClickListener(v -> {
                showPreset(p);
                flashBtn.requestFocus();
            });
            leftListContainer.addView(b);
            if (firstBtn == null) firstBtn = b;
        }
        leftScroll.scrollTo(0, 0);
        if (firstBtn != null) firstBtn.requestFocus();
    }

    private void openOnlineIrdb() {
        if (irdbIndex != null) {
            if (irdbSelectedBrand != null) {
                renderIrdbBrandEntries(irdbSelectedBrand);
            } else {
                renderIrdbBrandList();
            }
            return;
        }
        leftListContainer.removeAllViews();
        TextView loading = new TextView(this);
        loading.setText("Loading probonopd/irdb index from GitHub...");
        loading.setTextColor(COL_ACCENT);
        loading.setPadding(dp(12), dp(16), dp(12), dp(16));
        leftListContainer.addView(loading);
        setStatus("Fetching online IRDB index...", COL_ACCENT);

        ioPool.execute(() -> {
            try {
                Map<String, List<IrdbClient.CodeEntry>> idx = irdb.loadIndex();
                runOnUiThread(() -> {
                    irdbIndex = idx;
                    setStatus("Loaded " + idx.size() + " brands from probonopd/irdb.", COL_OK);
                    if (onlineMode) renderIrdbBrandList();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setStatus("Failed to load IRDB: " + e.getMessage(), COL_ERR);
                    leftListContainer.removeAllViews();
                    Button retry = makeListButton("↻ Retry loading Online IRDB", false);
                    retry.setOnClickListener(v -> openOnlineIrdb());
                    leftListContainer.addView(retry);
                    retry.requestFocus();
                });
            }
        });
    }

    private void renderIrdbBrandList() {
        irdbSelectedBrand = null;
        leftListContainer.removeAllViews();
        if (irdbIndex == null) return;

        Button filterBtn = makeListButton(
            irdbTvAudioOnly ? "Filter: TV & Audio only  (click for All)" : "Filter: All devices  (click for TV & Audio)",
            false
        );
        filterBtn.setTextColor(COL_ACCENT);
        filterBtn.setOnClickListener(v -> {
            irdbTvAudioOnly = !irdbTvAudioOnly;
            renderIrdbBrandList();
        });
        leftListContainer.addView(filterBtn);

        List<String> brands = new ArrayList<>();
        String detectedBrandMatch = null;
        for (Map.Entry<String, List<IrdbClient.CodeEntry>> e : irdbIndex.entrySet()) {
            boolean hasTvAudio = false;
            if (irdbTvAudioOnly) {
                for (IrdbClient.CodeEntry ce : e.getValue()) {
                    if (ce.isTvOrAudio()) { hasTvAudio = true; break; }
                }
                if (!hasTvAudio) continue;
            }
            if (tvInfo.brand != null && e.getKey().equalsIgnoreCase(tvInfo.brand)) {
                detectedBrandMatch = e.getKey();
            } else {
                brands.add(e.getKey());
            }
        }
        Collections.sort(brands, String::compareToIgnoreCase);

        Button firstFocus = null;
        if (detectedBrandMatch != null) {
            final String bName = detectedBrandMatch;
            int cnt = countEntries(bName);
            Button b = makeListButton("★ " + bName + " (" + cnt + " sets)", true);
            b.setOnClickListener(v -> renderIrdbBrandEntries(bName));
            leftListContainer.addView(b);
            firstFocus = b;
        }

        for (String brand : brands) {
            int cnt = countEntries(brand);
            Button b = makeListButton(brand + " (" + cnt + ")", false);
            b.setOnClickListener(v -> renderIrdbBrandEntries(brand));
            leftListContainer.addView(b);
            if (firstFocus == null) firstFocus = b;
        }

        leftScroll.scrollTo(0, 0);
        if (firstFocus != null) firstFocus.requestFocus();
    }

    private int countEntries(String brand) {
        List<IrdbClient.CodeEntry> all = irdbIndex.get(brand);
        if (all == null) return 0;
        if (!irdbTvAudioOnly) return all.size();
        int c = 0;
        for (IrdbClient.CodeEntry ce : all) if (ce.isTvOrAudio()) c++;
        return c;
    }

    private void renderIrdbBrandEntries(String brand) {
        irdbSelectedBrand = brand;
        leftListContainer.removeAllViews();

        Button backBtn = makeListButton("← Back to Brands", false);
        backBtn.setTextColor(COL_ACCENT);
        backBtn.setOnClickListener(v -> renderIrdbBrandList());
        leftListContainer.addView(backBtn);

        List<IrdbClient.CodeEntry> all = irdbIndex.get(brand);
        Button firstEntry = null;
        if (all != null) {
            for (IrdbClient.CodeEntry ce : all) {
                if (irdbTvAudioOnly && !ce.isTvOrAudio()) continue;
                Button b = makeListButton(ce.displayLabel(), false);
                b.setOnClickListener(v -> fetchIrdbCodeSet(ce));
                leftListContainer.addView(b);
                if (firstEntry == null) firstEntry = b;
            }
        }
        leftScroll.scrollTo(0, 0);
        if (firstEntry != null) firstEntry.requestFocus();
        else backBtn.requestFocus();
    }

    private void fetchIrdbCodeSet(IrdbClient.CodeEntry entry) {
        setStatus("Downloading " + entry.brand + " " + entry.displayLabel() + "...", COL_ACCENT);
        ioPool.execute(() -> {
            try {
                TvPresets.Preset p = irdb.loadPreset(entry);
                runOnUiThread(() -> {
                    showPreset(p);
                    setStatus("Loaded " + p.name + ". Press Program Selected to flash.", COL_OK);
                    flashBtn.requestFocus();
                });
            } catch (Exception e) {
                runOnUiThread(() -> setStatus("Download failed: " + e.getMessage(), COL_ERR));
            }
        });
    }

    private void showPreset(TvPresets.Preset p) {
        currentPreset = p;
        detailTitle.setText(p.suggested ? ("★ " + p.name + "  (Suggested)") : p.name);
        detailProto.setText(p.protocolInfo);
        detailNotes.setText(p.notes);
        refreshButtonChips();
    }

    private void refreshButtonChips() {
        for (int i = 0; i < 5; i++) {
            Button chip = toggleChips[i];
            boolean available = currentPreset != null && currentPreset.buttons.get(i).payload != null;
            boolean checked = buttonEnabled[i] && available;
            String lbl = TvPresets.ALL_KEY_LABELS[i];
            if (!available) {
                chip.setText("— " + lbl);
                chip.setTextColor(0xFF475569);
                chip.setBackground(makeCardSelector(0xFF131B2E, 0xFF475569, 8));
            } else if (checked) {
                chip.setText("✓ " + lbl);
                chip.setTextColor(COL_OK);
                chip.setBackground(makeCardSelector(0xFF132A24, COL_ACCENT, 8));
            } else {
                chip.setText("○ " + lbl);
                chip.setTextColor(COL_MUTED);
                chip.setBackground(makeCardSelector(0xFF161F31, COL_ACCENT, 8));
            }
        }
    }

    private void checkPermissionAndLoadDevices() {
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT}, REQ_BT_PERM);
            updateSubtitle();
            return;
        }
        loadBondedDevices();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_BT_PERM) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                loadBondedDevices();
            } else {
                setStatus("Grant Bluetooth / Nearby Devices permission to program your remote.", COL_ERR);
                updateSubtitle();
            }
        }
    }

    private void loadBondedDevices() {
        bondedDevices.clear();
        selectedDeviceIdx = -1;
        BluetoothManager bm = (BluetoothManager) getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm != null ? bm.getAdapter() : null;
        if (adapter == null || !adapter.isEnabled()) {
            updateSubtitle();
            return;
        }
        try {
            Set<BluetoothDevice> set = adapter.getBondedDevices();
            if (set != null) bondedDevices.addAll(set);
            for (int i = 0; i < bondedDevices.size(); i++) {
                String n = bondedDevices.get(i).getName();
                if (n != null) {
                    String nl = n.toLowerCase(Locale.US);
                    if (nl.contains("g10") || nl.contains("g20") || nl.contains("onn")
                            || nl.contains("remote") || nl.contains("chromecast")) {
                        selectedDeviceIdx = i;
                        break;
                    }
                }
            }
            if (selectedDeviceIdx < 0 && !bondedDevices.isEmpty()) selectedDeviceIdx = 0;
        } catch (SecurityException ignored) {}
        updateSubtitle();
    }

    private void cycleRemote() {
        if (bondedDevices.isEmpty()) {
            checkPermissionAndLoadDevices();
            return;
        }
        selectedDeviceIdx = (selectedDeviceIdx + 1) % bondedDevices.size();
        updateSubtitle();
    }

    private void updateSubtitle() {
        String remoteStr;
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            remoteStr = "Bluetooth permission required";
        } else if (selectedDeviceIdx < 0 || selectedDeviceIdx >= bondedDevices.size()) {
            remoteStr = "No remote paired";
        } else {
            BluetoothDevice d = bondedDevices.get(selectedDeviceIdx);
            String n = "Remote";
            try { if (d.getName() != null) n = d.getName(); } catch (SecurityException ignored) {}
            remoteStr = n + " (" + d.getAddress() + ")";
        }
        subtitleLabel.setText("Remote: " + remoteStr + "   •   TV: " + tvInfo.summary());
    }

    private void startProgramming(boolean clearOnly) {
        if (busy) return;
        if (checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            checkPermissionAndLoadDevices();
            return;
        }
        if (selectedDeviceIdx < 0 || selectedDeviceIdx >= bondedDevices.size()) {
            loadBondedDevices();
        }
        if (selectedDeviceIdx < 0 || selectedDeviceIdx >= bondedDevices.size()) {
            setStatus("No paired Bluetooth remote found.", COL_ERR);
            return;
        }

        List<TvPresets.ButtonCode> toWrite = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            if (!buttonEnabled[i]) continue;
            if (clearOnly) {
                toWrite.add(new TvPresets.ButtonCode(TvPresets.ALL_KEYS[i], TvPresets.ALL_KEY_LABELS[i], new byte[0]));
            } else if (currentPreset != null && currentPreset.buttons.get(i).payload != null) {
                toWrite.add(currentPreset.buttons.get(i));
            }
        }
        if (toWrite.isEmpty()) {
            setStatus("Select at least one available button to " + (clearOnly ? "clear." : "program."), COL_ERR);
            return;
        }

        BluetoothDevice dev = bondedDevices.get(selectedDeviceIdx);
        String title = clearOnly
            ? ("Cleared " + toWrite.size() + " button(s) back to Bluetooth/CEC.")
            : ("Programmed " + toWrite.size() + " button(s) for " + currentPreset.name + ".");

        busy = true;
        flashBtn.setEnabled(false);
        clearBtn.setEnabled(false);
        logText.setText("");
        setStatus(clearOnly ? "Clearing selected buttons..." : ("Programming " + currentPreset.name + "..."), COL_ACCENT);

        flasher.flashButtons(this, dev, title, toWrite, new G10BleFlasher.Listener() {
            @Override
            public void onLog(String message) {
                runOnUiThread(() -> {
                    logText.append(message + "\n");
                    logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
                });
            }

            @Override
            public void onComplete(boolean success, String summary) {
                runOnUiThread(() -> {
                    busy = false;
                    flashBtn.setEnabled(true);
                    clearBtn.setEnabled(true);
                    setStatus(summary, success ? COL_OK : COL_ERR);
                });
            }
        });
    }

    private void setStatus(String text, int color) {
        statusBadge.setText(text);
        statusBadge.setTextColor(color);
    }
}
