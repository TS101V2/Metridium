package com.metridium.panel;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;

/**
 * Metridium Control Panel: the whole Metridium configuration in a standalone app.
 * The switches mirror the patched-Instagram extension key for key, so the exported
 * JSON documents the exact state a Metridium-patched Instagram would run with, and
 * the Admin page carries the same PIN gate as the in-app settings.
 */
public class PanelActivity extends Activity {

    private static final int BG = 0xFF0E0E0E;
    private static final int CARD = 0xFF1B1B1B;
    private static final int CARD_HIGH = 0xFF262626;
    private static final int TEXT = 0xFFF4F4F4;
    private static final int SUB = 0xFF9E9E9E;
    private static final int ACCENT = 0xFF7FB3E8;
    private static final int ERROR = 0xFFE57373;
    private static final int RIPPLE = 0x22FFFFFF;

    private static final int PIN_VERIFY = 0, PIN_SET_FIRST = 1, PIN_SET_CONFIRM = 2;
    private static final int REQUEST_IMPORT = 41;

    private static final String[] LANDING_VALUES = {"home", "search", "direct", "profile"};
    private static final String[] LANDING_LABELS = {"Home feed", "Search", "Direct messages", "Profile"};
    private static final int[] COOLDOWN_HOURS = {1, 6, 24, 48, 72};

    private ScrollView scroll;
    private LinearLayout column;
    private TextView titleView, subtitleView;
    private ImageView back;
    private String page = "home";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(24), dp(18), dp(24), dp(6));
        root.addView(header);

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        ImageView mark = new ImageView(this);
        mark.setImageResource(R.drawable.ic_anemone_fg);
        mark.setColorFilter(TEXT);
        mark.setPadding(dp(0), dp(0), dp(14), dp(0));
        brandRow.addView(mark, new LinearLayout.LayoutParams(dp(40), dp(40)));

        TextView brand = new TextView(this);
        brand.setText("Metridium");
        brand.setTextColor(TEXT);
        brand.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f);
        brand.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        brand.setLetterSpacing(-0.02f);
        brandRow.addView(brand);
        header.addView(brandRow);

        back = new ImageView(this);
        back.setImageResource(android.R.drawable.ic_menu_revert);
        back.setColorFilter(SUB);
        back.setContentDescription("Back");
        back.setBackground(ripple(ovalTransparent()));
        back.setVisibility(View.GONE);
        back.setOnClickListener(v -> open("home"));
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(dp(44), dp(44));
        backLp.setMargins(-dp(10), dp(4), 0, dp(4));
        header.addView(back, backLp);

        titleView = new TextView(this);
        titleView.setTextColor(TEXT);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(titleView);

        subtitleView = new TextView(this);
        subtitleView.setTextColor(SUB);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        subtitleView.setLineSpacing(0f, 1.15f);
        subtitleView.setPadding(0, dp(6), 0, 0);
        header.addView(subtitleView);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(20), dp(8), dp(20), dp(28));
        scroll.addView(column);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        open("home");
    }

    // --- navigation --------------------------------------------------------------

    private void open(String name) {
        page = name;
        column.removeAllViews();
        boolean home = "home".equals(name);
        back.setVisibility(home ? View.GONE : View.VISIBLE);
        titleView.setText(home ? "Instagram, anchored." : pageTitle(name));
        switch (name) {
            case "home":
                subtitleView.setText(statusSummary());
                buildHome();
                break;
            case "chats":
                subtitleView.setText("What the other side sees, and what Instagram sees.");
                buildChats();
                break;
            case "surfaces":
                subtitleView.setText("Hide parts of Instagram.");
                buildSurfaces();
                break;
            case "keep":
                subtitleView.setText("Save what matters, leave no trace.");
                buildKeep();
                break;
            case "display":
                subtitleView.setText("How Instagram looks and talks to you.");
                buildDisplay();
                break;
            case "lock":
                subtitleView.setText("Slow yourself down before undoing a block.");
                buildLock();
                break;
            case "admin":
                subtitleView.setText("The PIN that keeps the lock locked.");
                buildAdmin();
                break;
            case "about":
                subtitleView.setText("What this panel is, and how it reaches Instagram.");
                buildAbout();
                break;
        }
        scroll.scrollTo(0, 0);
    }

    private String pageStatusSuffix;

    private String pageTitle(String name) {
        switch (name) {
            case "chats": return "Chats";
            case "surfaces": return "Blocked surfaces";
            case "keep": return "Keep and privacy";
            case "display": return "Display and popups";
            case "lock": return "Lock";
            case "admin": return "Admin";
            default: return "Metridium";
        }
    }

    private String statusSummary() {
        int hidden = 0;
        for (String key : Config.BLOCK_KEYS) {
            if (Config.get(this, key, Config.blockDefault(key))) hidden++;
        }
        int ghost = (get("ghost_story_seen") ? 1 : 0) + (get("ghost_dm_seen") ? 1 : 0)
                + (get("ghost_typing") ? 1 : 0) + (get("ghost_screenshot") ? 1 : 0);
        return hidden + " of " + Config.BLOCK_KEYS.length + " surfaces hidden"
                + (ghost == 0 ? "" : " · ghost mode " + ghost + "/4")
                + (Config.isAdminLockEnabled(this) ? " · admin lock on" : "");
    }

    // --- shared row builders -------------------------------------------------------

    private boolean get(String key) {
        return Config.get(this, key, false);
    }

    private LinearLayout card(Context context) {
        LinearLayout card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(24));
        card.setBackground(ripple(bg));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(14), 0, 0);
        addView(card, lp);
        return card;
    }

    private LinearLayout addView(View v, ViewGroup.LayoutParams lp) {
        column.addView(v, lp);
        return null;
    }

    private void sectionLabel(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        label.setTextColor(SUB);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        label.setPadding(dp(8), dp(22), dp(8), dp(8));
        column.addView(label);
    }

    private LinearLayout row(LinearLayout parent, String label, String support) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(14), dp(20), dp(14));
        row.setMinimumHeight(dp(60));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        l.setTextColor(TEXT);
        texts.addView(l);
        if (support != null) {
            TextView s = new TextView(this);
            s.setText(support);
            s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            s.setTextColor(SUB);
            s.setLineSpacing(0f, 1.15f);
            s.setPadding(0, dp(2), 0, 0);
            texts.addView(s);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private Switch switchWidget(LinearLayout row, String label, boolean checked) {
        Switch toggle = new Switch(this);
        toggle.setChecked(checked);
        toggle.setContentDescription(label);
        ColorStateList thumb = new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{ACCENT, 0xFF4A4A4A});
        toggle.setThumbTintList(thumb);
        toggle.setTrackTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{0x557FB3E8, 0xFF333333}));
        row.addView(toggle);
        return toggle;
    }

    private void toggleRow(LinearLayout parent, String label, String support,
                           final String key, boolean def) {
        LinearLayout row = row(parent, label, support);
        boolean value = Config.get(this, key, def);
        Switch toggle = switchWidget(row, label, value);
        boolean[] reverting = {false};
        toggle.setOnCheckedChangeListener((btn, isChecked) -> {
            if (reverting[0]) return;
            if (Config.isAdminGated(this, key)) {
                reverting[0] = true;
                toggle.setChecked(!isChecked);
                reverting[0] = false;
                runGated(() -> {
                    Config.set(this, key, isChecked);
                    refresh();
                });
                return;
            }
            Config.set(this, key, isChecked);
            refresh();
        });
        row.setOnClickListener(v -> toggle.toggle());
    }

    private void refresh() {
        open(page);
    }

    private void radioRow(LinearLayout parent, String label, final String value,
                          final String[] values, final String[] labels, final String setting) {
        LinearLayout row = row(parent, label, null);
        RadioButton mark = new RadioButton(this);
        mark.setClickable(false);
        mark.setFocusable(false);
        mark.setButtonTintList(new ColorStateList(
                new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{ACCENT, 0xFF4A4A4A}));
        mark.setChecked(value.equals(Config.getString(this, setting, values[0])));
        row.addView(mark);
        row.setOnClickListener(v -> {
            if (Config.isAdminGated(this, setting)) {
                runGated(() -> {
                    Config.setString(this, setting, value);
                    refresh();
                });
                return;
            }
            Config.setString(this, setting, value);
            refresh();
        });
    }

    private Button pillButton(LinearLayout parent, String text, boolean filled, int topDp) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(filled ? BG : TEXT);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setStateListAnimator(null);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(filled ? ACCENT : Color.TRANSPARENT);
        bg.setCornerRadius(dp(200));
        if (!filled) bg.setStroke(dp(1), 0xFF3A3A3A);
        b.setBackground(ripple(bg));
        b.setMinHeight(dp(52));
        b.setPadding(dp(20), 0, dp(20), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(topDp), 0, 0);
        parent.addView(lp == null ? null : b, lp);
        return b;
    }

    // --- pages ---------------------------------------------------------------------

    private void buildHome() {
        sectionLabel("Content");
        cardRow("Blocked surfaces", surfacesSummary(), "surfaces");
        cardRow("Chats", chatsSummary(), "chats");
        cardRow("Keep and privacy", keepSummary(), "keep");
        cardRow("Display and popups", displaySummary(), "display");

        sectionLabel("Discipline");
        cardRow("Lock", lockSummary(), "lock");
        cardRow("Admin", adminSummary(), "admin");

        sectionLabel("About");
        cardRow("About this panel", "What it is, export and import", "about");
    }

    private String surfacesSummary() {
        int hidden = 0;
        for (String key : Config.BLOCK_KEYS) {
            if (Config.get(this, key, Config.blockDefault(key))) hidden++;
        }
        return hidden + " of " + Config.BLOCK_KEYS.length + " hidden";
    }

    private String chatsSummary() {
        int ghost = (get("ghost_story_seen") ? 1 : 0) + (get("ghost_dm_seen") ? 1 : 0)
                + (get("ghost_typing") ? 1 : 0) + (get("ghost_screenshot") ? 1 : 0);
        return (ghost == 0 ? "Ghost mode off" : "Ghost mode " + ghost + "/4")
                + (get("ghost_inbox_bold") ? " · inbox bold" : "");
    }

    private String keepSummary() {
        return (get("download_enabled") ? "Downloads on" : "Downloads off")
                + (get("clean_links") ? " · links cleaned" : "");
    }

    private String displaySummary() {
        return (get("force_sdr") ? "Force dark on" : "Force dark off")
                + (get("hide_toasts") ? " · popups hidden" : "");
    }

    private String lockSummary() {
        if (get("hardcore_mode")) return "Permanent lock on";
        return get("cooldown_enabled") ? "Cooldown " + Config.getString(this, "cooldown_hours", "24") + " h"
                : "Off";
    }

    private String adminSummary() {
        if (!Config.isAdminLockEnabled(this)) return Config.hasAdminPin(this) ? "PIN set, lock off" : "No PIN";
        return "PIN lock on";
    }

    private void cardRow(String label, String summary, final String target) {
        LinearLayout card = card(this);
        LinearLayout row = row(card, label, summary);
        row.setOnClickListener(v -> runGatedIfNeeded(target));
        // a chevron-ish affordance
        TextView chev = new TextView(this);
        chev.setText("›");
        chev.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        chev.setTextColor(SUB);
        row.addView(chev);
    }

    private void runGatedIfNeeded(String target) {
        if ("lock".equals(target) || "admin".equals(target)) {
            runGated(() -> open(target));
            return;
        }
        open(target);
    }

    private void buildChats() {
        sectionLabel("Ghost mode");
        LinearLayout card = card(this);
        toggleRow(card, "Don't mark stories as seen",
                "Watch stories without appearing in the viewer list.", "ghost_story_seen", false);
        toggleRow(card, "Don't send read receipts",
                "Chats you open stay unread for the sender. They clear for you.", "ghost_dm_seen", false);
        toggleRow(card, "Read chats stay bold",
                "Chats read in ghost mode still show unread in the inbox list.", "ghost_inbox_bold", false);
        toggleRow(card, "Don't show typing",
                "Others don't see “typing…” while you write.", "ghost_typing", false);
        toggleRow(card, "Long-press New message shortcut",
                "Hold New message in the inbox to switch the ghost switches together.",
                "ghost_shortcut", true);
        seal(card);

        sectionLabel("Screenshots");
        LinearLayout shots = card(this);
        toggleRow(shots, "Hide screenshots",
                "Don't tell people when you screenshot their disappearing photo or video.",
                "ghost_screenshot", false);
        toggleRow(shots, "Allow screenshots everywhere",
                "Instagram stops blacking out in screenshots and recordings everywhere.",
                "lift_secure", false);
        seal(shots);
    }

    private void buildSurfaces() {
        sectionLabel("Hidden surfaces");
        LinearLayout card = card(this);
        String[] labels = {"Home feed", "Explore", "Reels", "Friends in Reels", "Stories",
                "Instants", "Notes", "Suggested accounts", "Ads", "Meta AI and Muse",
                "Notifications button", "Comments", "Endless scrolling", "Story swipe-up"};
        String[] supports = {"The ranked home feed.", "Search's explore grid.",
                "Reels content, everywhere it opens.", "The Friends tab in the Reels header.",
                "The stories tray and viewer.", "Instants broadcasts.", "Notes bubbles.",
                "Suggested accounts in the feed.", "Sponsored posts, dropped at parse time.",
                "Meta AI and Muse surfaces.", "The notifications (heart) button in the header.",
                "Comment buttons and comment sheets.", "A reel stays one reel; no endless swipes.",
                "The story swipe-up gesture does nothing."};
        for (int i = 0; i < Config.BLOCK_KEYS.length; i++) {
            toggleRow(card, labels[i], supports[i], Config.BLOCK_KEYS[i],
                    Config.blockDefault(Config.BLOCK_KEYS[i]));
        }
        seal(card);

        sectionLabel("Feed shape");
        LinearLayout feed = card(this);
        toggleRow(feed, "Following feed only",
                "Show only accounts you follow instead of the ranked feed.",
                "limit_following_feed", false);
        seal(feed);

        sectionLabel("Navigation bar icons");
        LinearLayout nav = card(this);
        String[] navLabels = {"Home", "Search", "Reels", "Create", "Messages", "Profile"};
        for (int i = 0; i < Config.NAV_KEYS.length; i++) {
            toggleRow(nav, navLabels[i], "Show this icon in the bottom bar.",
                    Config.NAV_KEYS[i], Config.navDefault(Config.NAV_KEYS[i]));
        }
        seal(nav);

        sectionLabel("Landing page");
        LinearLayout landing = card(this);
        for (int i = 0; i < LANDING_VALUES.length; i++) {
            radioRow(landing, LANDING_LABELS[i], LANDING_VALUES[i], LANDING_VALUES,
                    LANDING_LABELS, "landing_page");
        }
        seal(landing);
    }

    private void buildKeep() {
        sectionLabel("Keep");
        LinearLayout card = card(this);
        toggleRow(card, "Downloads", "Download in ⋯ menus; long-press a profile picture for HD.",
                "download_enabled", true);
        toggleRow(card, "Copy caption", "Copy caption in the ⋯ menu of posts and reels.",
                "copy_caption", true);
        toggleRow(card, "Download all slides",
                "Carousels save every slide, not just the one on screen.",
                "download_all_slides", false);
        toggleRow(card, "Clean shared links",
                "Remove tracking (igsh, utm) from links you copy or share.",
                "clean_links", true);
        seal(card);
    }

    private void buildDisplay() {
        sectionLabel("Display");
        LinearLayout card = card(this);
        toggleRow(card, "Force dark (disable HDR)",
                "Keep blacks deep by stopping Instagram forcing HDR on the UI.",
                "force_sdr", true);
        toggleRow(card, "Hide Instagram popups",
                "Hide every Instagram popup, including “couldn't refresh feed”.",
                "hide_toasts", true);
        seal(card);

        sectionLabel("Updates");
        LinearLayout updates = card(this);
        toggleRow(updates, "Automatic update check",
                "The patched app checks your GitHub releases on launch.",
                "auto_update", true);
        seal(updates);
    }

    private void buildLock() {
        if (Config.isAdminGated(this, "hardcore_mode")) {
            // runGatedIfNeeded already asked for the PIN; nothing extra to do here
        }
        if (get("hardcore_mode")) {
            LinearLayout card = card(this);
            row(card, "Permanent lock is on",
                    "It wins over the cooldown: blocks can be tightened, never loosened. "
                            + "Reinstall to unlock.");
            seal(card);
            return;
        }
        sectionLabel("Cooldown");
        LinearLayout card = card(this);
        LinearLayout row = row(card, "Cooldown",
                "Loosening a block or showing a hidden icon starts a wait; you confirm when it ends.");
        Switch toggle = switchWidget(row, "Cooldown", get("cooldown_enabled"));
        toggle.setOnCheckedChangeListener((btn, isChecked) -> {
            if (Config.isAdminGated(this, "cooldown_enabled")) {
                btn.setChecked(!isChecked);
                runGated(() -> {
                    Config.set(this, "cooldown_enabled", isChecked);
                    refresh();
                });
                return;
            }
            Config.set(this, "cooldown_enabled", isChecked);
            refresh();
        });
        row.setOnClickListener(v -> toggle.toggle());
        seal(card);

        sectionLabel("Wait");
        LinearLayout hours = card(this);
        int current = 24;
        try {
            current = Integer.parseInt(Config.getString(this, "cooldown_hours", "24"));
        } catch (NumberFormatException ignored) {
        }
        for (int h : COOLDOWN_HOURS) {
            radioRow(hours, h == 1 ? "1 hour" : h + " hours", String.valueOf(h),
                    new String[]{"1", "6", "24", "48", "72"},
                    new String[]{"1 hour", "6 hours", "24 hours", "48 hours", "72 hours"},
                    "cooldown_hours");
        }
        seal(hours);

        sectionLabel("Permanent lock");
        LinearLayout perm = card(this);
        row(perm, "Permanent lock",
                "Blocks can be tightened, never loosened, until reinstall. The Admin lock "
                        + "(if on) asks for the PIN before this button works.");
        Button enable = pillButton(perm, "Enable permanent lock", false, 4);
        enable.setOnClickListener(v -> runGated(this::confirmHardcore));
        seal(perm);
    }

    private void confirmHardcore() {
        confirm("Enable permanent lock?",
                "This is permanent for this installation. You will no longer be able to "
                        + "re-enable Home feed, Explore, Reels or Stories, or turn off Following feed "
                        + "only, without reinstalling the app.",
                "Enable lock", () -> {
                    Config.set(this, "hardcore_mode", true);
                    refresh();
                });
    }

    private void buildAdmin() {
        sectionLabel("What the gate protects");
        LinearLayout info = card(this);
        row(info, "The Admin lock",
                "The Lock page, the Permanent lock button and this page ask for the PIN while "
                        + "the gate is on. Closing the panel re-arms it. This panel mirrors the "
                        + "patched app: its Admin gate works the same way.");
        seal(info);

        sectionLabel("Gate");
        LinearLayout gate = card(this);
        LinearLayout row = row(gate, "Admin lock",
                Config.hasAdminPin(this)
                        ? "Ask for the PIN before the lock can be changed."
                        : "Switching this on sets a PIN first: the gate needs one.");
        Switch toggle = switchWidget(row, "Admin lock", Config.isAdminLockEnabled(this));
        toggle.setOnCheckedChangeListener((btn, on) -> {
            if (on) {
                if (Config.hasAdminPin(this)) {
                    Config.set(this, "admin_lock", true);
                    refresh();
                } else {
                    btn.setChecked(false);
                    showPinDialog("Set the Admin PIN",
                            "4-8 digits. Changing or removing the lock asks for it.", true,
                            () -> {
                                Config.set(this, "admin_lock", true);
                                refresh();
                            });
                }
            } else {
                btn.setChecked(true);
                runGated(() -> {
                    Config.set(this, "admin_lock", false);
                    Toast.makeText(this, "Admin lock off", Toast.LENGTH_SHORT).show();
                    refresh();
                });
            }
        });
        row.setOnClickListener(v -> toggle.toggle());
        seal(gate);

        sectionLabel("PIN");
        LinearLayout pin = card(this);
        LinearLayout changeRow = row(pin, Config.hasAdminPin(this) ? "Change PIN" : "Set PIN",
                "The PIN never leaves this phone; only its salted hash is stored.");
        changeRow.setOnClickListener(v -> runGated(() ->
                showPinDialog(Config.hasAdminPin(this) ? "Change the Admin PIN" : "Set the Admin PIN",
                        "4-8 digits, entered twice.", true, null)));
        if (Config.hasAdminPin(this)) {
            LinearLayout removeRow = row(pin, "Remove PIN",
                    "Removes the PIN and turns the Admin lock off with it.");
            removeRow.setOnClickListener(v -> runGated(() ->
                    confirm("Remove the Admin PIN?",
                            "The Admin lock turns off with it. Everything the gate protected can be "
                                    + "changed again without a PIN.",
                            "Remove", () -> {
                                Config.clearAdminPin(this);
                                refresh();
                            })));
        }
        seal(pin);
    }

    private void buildAbout() {
        sectionLabel("This panel");
        LinearLayout about = card(this);
        row(about, "Metridium Panel v1.0.0",
                "A standalone manager for the Metridium configuration: the same switches, the "
                        + "same Admin PIN scheme, the same keys, as the settings inside a "
                        + "Metridium-patched Instagram. The actual patching runs through Morphe "
                        + "Manager with the Metridium patch source.");
        seal(about);

        sectionLabel("Configuration");
        LinearLayout io = card(this);
        Button export = pillButton(io, "Export configuration as JSON", false, 4);
        export.setOnClickListener(v -> exportConfig());
        Button importBtn = pillButton(io, "Import configuration from JSON", false, 10);
        importBtn.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            try {
                startActivityForResult(intent, REQUEST_IMPORT);
            } catch (Throwable t) {
                Toast.makeText(this, "No file picker available", Toast.LENGTH_LONG).show();
            }
        });
        seal(io);
    }

    // --- export / import -------------------------------------------------------------

    private static final String[] ALL_BOOLEAN_KEYS = {
            "block_feed", "block_explore", "block_reels", "block_friends_lane", "block_stories",
            "block_instants", "block_notes", "block_suggested", "block_ads", "block_meta_ai",
            "block_notifications", "block_comments", "block_endless_scroll", "block_story_swipe_up",
            "limit_following_feed", "nav_show_home", "nav_show_search", "nav_show_reels",
            "nav_show_create", "nav_show_direct", "nav_show_profile", "download_enabled",
            "copy_caption", "download_all_slides", "clean_links", "ghost_story_seen",
            "ghost_dm_seen", "ghost_inbox_bold", "ghost_typing", "ghost_shortcut",
            "ghost_screenshot", "lift_secure", "force_sdr", "hide_toasts", "auto_update",
            "hardcore_mode", "cooldown_enabled", "admin_lock",
    };

    private JSONObject exportJson() {
        JSONObject out = new JSONObject();
        try {
            out.put("_format", "metridium-config");
            out.put("_version", 1);
            for (String key : ALL_BOOLEAN_KEYS) out.put(key, Config.get(this, key, false));
            out.put("landing_page", Config.getString(this, "landing_page", "home"));
            out.put("cooldown_hours", Config.getString(this, "cooldown_hours", "24"));
        } catch (Throwable ignored) {
        }
        return out;
    }

    private void exportConfig() {
        try {
            String json = exportJson().toString(2);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/json");
            send.putExtra(Intent.EXTRA_TEXT, json);
            send.putExtra(Intent.EXTRA_TITLE, "metridium-config.json");
            startActivity(Intent.createChooser(send, "Export Metridium configuration"));
        } catch (Throwable t) {
            Toast.makeText(this, "Couldn't build the export", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_IMPORT || resultCode != RESULT_OK || data == null
                || data.getData() == null) return;
        try (InputStream in = getContentResolver().openInputStream(data.getData());
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
            JSONObject json = new JSONObject(sb.toString());
            if (!"metridium-config".equals(json.optString("_format"))) {
                Toast.makeText(this, "Not a Metridium configuration file", Toast.LENGTH_LONG).show();
                return;
            }
            int applied = 0;
            for (String key : ALL_BOOLEAN_KEYS) {
                if (json.has(key)) {
                    Config.set(this, key, json.getBoolean(key));
                    applied++;
                }
            }
            if (json.has("landing_page")) Config.setString(this, "landing_page", json.getString("landing_page"));
            if (json.has("cooldown_hours")) Config.setString(this, "cooldown_hours", json.getString("cooldown_hours"));
            Toast.makeText(this, "Imported " + applied + " switches", Toast.LENGTH_SHORT).show();
            refresh();
        } catch (Throwable t) {
            Toast.makeText(this, "Couldn't read that file", Toast.LENGTH_LONG).show();
        }
    }

    // --- the Admin gate + PIN card ------------------------------------------------------

    private void runGated(Runnable onClick) {
        if (Config.isAdminAreaUnlocked(this)) {
            onClick.run();
            return;
        }
        showPinDialog("Enter the Admin PIN", "This area is protected by the Admin lock.", false, onClick);
    }

    public void showPinDialog(String titleText, String bodyText, boolean setting, Runnable onVerified) {
        try {
            Dialog dialog = new Dialog(this);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            FrameLayout frame = new FrameLayout(this);
            int pad = dp(20);
            frame.setPadding(pad, pad, pad, pad);
            frame.setBackgroundColor(0xB3000000);

            LinearLayout cardView = new LinearLayout(this);
            cardView.setOrientation(LinearLayout.VERTICAL);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(CARD_HIGH);
            bg.setCornerRadius(dp(28));
            cardView.setBackground(bg);
            int pad2 = dp(24);
            cardView.setPadding(pad2, pad2, pad2, pad2);

            TextView title = new TextView(this);
            title.setText(titleText);
            title.setTextColor(TEXT);
            title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
            title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            cardView.addView(title);

            TextView bodyView = new TextView(this);
            bodyView.setText(bodyText);
            bodyView.setTextColor(SUB);
            bodyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            bodyView.setPadding(0, dp(8), 0, 0);
            cardView.addView(bodyView);

            EditText field = new EditText(this);
            field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
            field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(8)});
            field.setMaxLines(1);
            field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
            field.setLetterSpacing(0.35f);
            field.setTextColor(TEXT);
            field.setHint("····");
            field.setHintTextColor(SUB);
            GradientDrawable fieldBg = new GradientDrawable();
            fieldBg.setColor(CARD);
            fieldBg.setCornerRadius(dp(24));
            field.setBackground(fieldBg);
            field.setPadding(dp(16), dp(14), dp(16), dp(14));
            LinearLayout.LayoutParams fieldLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            fieldLp.setMargins(0, dp(16), 0, 0);
            cardView.addView(field, fieldLp);

            TextView error = new TextView(this);
            error.setTextColor(ERROR);
            error.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
            error.setPadding(0, dp(8), 0, 0);
            cardView.addView(error);

            LinearLayout buttons = new LinearLayout(this);
            buttons.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            buttonsLp.setMargins(0, dp(24), 0, 0);
            cardView.addView(buttons, buttonsLp);

            Button cancel = new Button(this);
            cancel.setText("Cancel");
            cancel.setAllCaps(false);
            cancel.setTextColor(TEXT);
            GradientDrawable cbg = new GradientDrawable();
            cbg.setColor(Color.TRANSPARENT);
            cbg.setCornerRadius(dp(200));
            cbg.setStroke(dp(1), 0xFF3A3A3A);
            cancel.setBackground(ripple(cbg));
            cancel.setOnClickListener(v -> dialog.dismiss());
            buttons.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button confirm = new Button(this);
            confirm.setText(setting ? "Next" : "Unlock");
            confirm.setAllCaps(false);
            confirm.setTextColor(BG);
            GradientDrawable abg = new GradientDrawable();
            abg.setColor(ACCENT);
            abg.setCornerRadius(dp(200));
            confirm.setBackground(ripple(abg));
            buttons.addView(confirm, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            final int[] state = {setting ? PIN_SET_FIRST : PIN_VERIFY};
            final String[] first = {null};
            Runnable[] attempt = new Runnable[1];
            attempt[0] = () -> {
                String pin = field.getText().toString();
                error.setText("");
                if (state[0] == PIN_VERIFY) {
                    if (Config.verifyAdminPin(this, pin)) {
                        Config.unlockAdminArea();
                        dialog.dismiss();
                        if (onVerified != null) onVerified.run();
                    } else {
                        error.setText("Wrong PIN. Try again.");
                        field.setText("");
                    }
                } else if (!Config.isValidPin(pin)) {
                    error.setText("Use 4-8 digits.");
                } else if (state[0] == PIN_SET_FIRST) {
                    first[0] = pin;
                    state[0] = PIN_SET_CONFIRM;
                    field.setText("");
                    bodyView.setText("Repeat the PIN to confirm.");
                    confirm.setText("Confirm");
                } else if (pin.equals(first[0]) && Config.setAdminPin(this, pin)) {
                    Config.unlockAdminArea();
                    dialog.dismiss();
                    Toast.makeText(this, "Admin PIN set", Toast.LENGTH_SHORT).show();
                    if (onVerified != null) onVerified.run();
                } else {
                    error.setText("PINs didn't match. Start again.");
                    first[0] = null;
                    state[0] = PIN_SET_FIRST;
                    field.setText("");
                    bodyView.setText("4-8 digits, entered twice.");
                    confirm.setText("Next");
                }
            };
            confirm.setOnClickListener(v -> attempt[0].run());
            field.setOnEditorActionListener((v, actionId, event) -> {
                attempt[0].run();
                return true;
            });

            frame.addView(cardView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER));
            dialog.setContentView(frame);
            dialog.setCanceledOnTouchOutside(true);
            dialog.show();
            field.requestFocus();
            dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        } catch (Throwable t) {
            Toast.makeText(this, "Unable to open PIN entry", Toast.LENGTH_LONG).show();
        }
    }

    private void confirm(String title, String body, String action, Runnable onConfirm) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        FrameLayout frame = new FrameLayout(this);
        int pad = dp(20);
        frame.setPadding(pad, pad, pad, pad);
        frame.setBackgroundColor(0xB3000000);
        LinearLayout cardView = new LinearLayout(this);
        cardView.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD_HIGH);
        bg.setCornerRadius(dp(28));
        cardView.setBackground(bg);
        int pad2 = dp(24);
        cardView.setPadding(pad2, pad2, pad2, pad2);
        TextView titleV = new TextView(this);
        titleV.setText(title);
        titleV.setTextColor(TEXT);
        titleV.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        titleV.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        cardView.addView(titleV);
        TextView bodyV = new TextView(this);
        bodyV.setText(body);
        bodyV.setTextColor(SUB);
        bodyV.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        bodyV.setLineSpacing(0f, 1.15f);
        bodyV.setPadding(0, dp(10), 0, 0);
        cardView.addView(bodyV);
        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams buttonsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonsLp.setMargins(0, dp(24), 0, 0);
        cardView.addView(buttons, buttonsLp);
        Button cancel = new Button(this);
        cancel.setText("Cancel");
        cancel.setAllCaps(false);
        cancel.setTextColor(TEXT);
        GradientDrawable cbg = new GradientDrawable();
        cbg.setColor(Color.TRANSPARENT);
        cbg.setCornerRadius(dp(200));
        cbg.setStroke(dp(1), 0xFF3A3A3A);
        cancel.setBackground(ripple(cbg));
        cancel.setOnClickListener(v -> dialog.dismiss());
        buttons.addView(cancel, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button go = new Button(this);
        go.setText(action);
        go.setAllCaps(false);
        go.setTextColor(BG);
        GradientDrawable abg = new GradientDrawable();
        abg.setColor(ERROR);
        abg.setCornerRadius(dp(200));
        go.setBackground(ripple(abg));
        go.setOnClickListener(v -> {
            dialog.dismiss();
            onConfirm.run();
        });
        buttons.addView(go, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        frame.addView(cardView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        dialog.setContentView(frame);
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();
    }

    // --- shaping helpers ------------------------------------------------------------

    /** Rounded bottom corners only — cards read as connected stacks per card section. */
    private void seal(LinearLayout card) {
        // no-op: rows share the card background; kept for structure parity with the extension
    }

    private RippleDrawable ripple(GradientDrawable content) {
        return new RippleDrawable(ColorStateList.valueOf(RIPPLE), content, null);
    }

    private GradientDrawable ovalTransparent() {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(Color.TRANSPARENT);
        return d;
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    public void onBackPressed() {
        if (!"home".equals(page)) {
            Config.lockAdminArea();
            open("home");
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        Config.lockAdminArea();
    }
}
