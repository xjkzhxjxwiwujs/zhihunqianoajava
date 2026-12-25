package com.example.oareimbursejava;

import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.example.oareimbursejava.data.AppStore;
import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.model.Models.DemoAccount;
import com.example.oareimbursejava.model.Models.NotifyItem;
import com.example.oareimbursejava.model.Models.User;
import com.example.oareimbursejava.ocr.OcrModuleActivity;
import com.example.oareimbursejava.ocr.QrScanActivity;
import com.example.oareimbursejava.ui.ClaimDetailDrawer;
import com.example.oareimbursejava.ui.DashboardPage;
import com.example.oareimbursejava.ui.FaqPage;
import com.example.oareimbursejava.ui.Host;
import com.example.oareimbursejava.ui.IconFactory;
import com.example.oareimbursejava.ui.ListPages;
import com.example.oareimbursejava.ui.LoginView;
import com.example.oareimbursejava.ui.NoticeDrawer;
import com.example.oareimbursejava.ui.TourOverlay;
import com.example.oareimbursejava.ui.UiKit;
import com.example.oareimbursejava.ui.UiMotion;
import com.example.oareimbursejava.ui.WizardPage;

import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 纯原生 Android Java 实现的「校园智能报销审批平台」主入口。
 * 完整 1:1 复刻 index.html + styles.css + icons.js + app.js 全部页面、配色、文案与业务闭环。
 */
public class MainActivity extends ComponentActivity implements Host {

    private static final int REQUEST_PICK_FILE = 109;
    private static final int REQUEST_QR_SCAN = 110;

    private AppStore appStore;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private FilePickCallback pendingFileCallback;
    private QrScanCallback pendingQrCallback;

    // 顶层容器
    private FrameLayout rootFrame;
    private FrameLayout loginLayer;
    private View librarySplash;
    private LinearLayout welcomeContent;
    private LoginView loginView;
    private FrameLayout appShell;

    // 顶部栏控件
    private View menuBtn;
    private View shieldBtn;
    private View bellBtn;
    private TextView bellBadge;
    private EditText topSearchEt;
    private TextView topAvatarTv;
    private TextView topNameTv;
    private TextView topRoleTv;

    // 左侧导航抽屉
    private FrameLayout sidebarOverlay;
    private View sidebarMask;
    private View sidebarPanel;
    private int sidebarGen;
    private LinearLayout sidebarNavList;
    private final Map<String, LinearLayout> navItems = new LinkedHashMap<>();
    private TextView navTodoBadge;

    // 角色切换下拉弹窗
    private FrameLayout roleMenuOverlay;
    private View roleMenuPanel;
    private int roleMenuGen;

    // 主内容滚动区与 8 个业务页
    private ScrollView contentScroll;
    private FrameLayout pageHost;
    private DashboardPage dashboardPage;
    private WizardPage wizardPage;
    private ListPages.MinePage minePage;
    private ListPages.ApprovalPage approvalPage;
    private ListPages.FinancePage financePage;
    private ListPages.FinanceAllPage financeAllPage;
    private ListPages.OcrDebugPage ocrDebugPage;
    private FaqPage faqPage;

    // 右侧抽屉 / 引导 / Toast
    private ClaimDetailDrawer claimDrawer;
    private NoticeDrawer noticeDrawer;
    private TourOverlay tourOverlay;
    private LinearLayout toastBar;
    private ImageView toastIcon;
    private TextView toastText;
    private Runnable hideToastTask;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        appStore = new AppStore(this);

        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(Models.BG);
        setContentView(rootFrame);

        buildLoginLayer();
        buildAppLayer();
        buildToastLayer();
        applySafeInsets();

        if (appStore.restoreSession()) {
            showAppShell();
            applyUserChrome();
            go("dashboard");
        } else {
            showLogin();
        }

        // 返回键统一走 OnBackPressedDispatcher（targetSdk 33+ 推荐，替代已废弃的 onBackPressed()）
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (handleBack()) return;
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
                setEnabled(true);
            }
        });
    }

    private void buildLoginLayer() {
        loginLayer = new FrameLayout(this);
        loginView = new LoginView(this, this);
        loginLayer.addView(loginView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout splash = buildWelcomeSplash();
        splash.setOnClickListener(v -> {
            if (splash.getVisibility() != View.VISIBLE) return;
            UiMotion.fadeOut(splash, null);
            UiMotion.fadeIn(loginView);
        });
        loginLayer.addView(splash, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        librarySplash = splash;

        rootFrame.addView(loginLayer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    /** 把顶栏和登录表单让出状态栏与挖孔，避免前置摄像头挡住点击。 */
    private void applySafeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(rootFrame, (v, insets) -> {
            int types = WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout();
            Insets bars = insets.getInsets(types);
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());
            int bottom = Math.max(bars.bottom, ime.bottom);
            appShell.setPadding(bars.left, bars.top, bars.right, bottom);
            loginView.setPadding(bars.left, bars.top, bars.right, bottom);
            if (welcomeContent != null) {
                welcomeContent.setPadding(UiKit.dp(this, 24), bars.top + UiKit.dp(this, 88),
                        UiKit.dp(this, 24), UiKit.dp(this, 28));
            }
            return insets;
        });
        ViewCompat.requestApplyInsets(rootFrame);
    }

    /** 首次进入登录前的全屏欢迎页：校园图 +「欢迎进入智汇签」+ 原介绍文案。 */
    private FrameLayout buildWelcomeSplash() {
        FrameLayout splash = new FrameLayout(this);
        ImageView bg = new ImageView(this);
        bg.setImageResource(R.drawable.login_campus);
        bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
        splash.addView(bg, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View overlay = new View(this);
        android.graphics.drawable.GradientDrawable grad = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                new int[]{0xD112241E, 0xDB17352C, 0xEB0E1C18});
        overlay.setBackground(grad);
        splash.addView(overlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        welcomeContent = new LinearLayout(this);
        welcomeContent.setOrientation(LinearLayout.VERTICAL);
        welcomeContent.setPadding(UiKit.dp(this, 24), UiKit.dp(this, 108), UiKit.dp(this, 24), UiKit.dp(this, 28));

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setOrientation(LinearLayout.HORIZONTAL);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams brandLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        LinearLayout logoBox = new LinearLayout(this);
        logoBox.setGravity(Gravity.CENTER);
        logoBox.setBackground(UiKit.roundBg(this, 0x14FFFFFF, 0x8CFFFFFF, 1.5f, 12f));
        logoBox.addView(IconFactory.iconView(this, "brand", 32, Color.WHITE));
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(UiKit.dp(this, 58), UiKit.dp(this, 58));
        logoLp.rightMargin = UiKit.dp(this, 14);
        brandRow.addView(logoBox, logoLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView h1 = UiKit.serifHeading(this, "欢迎进入智汇签", 24f);
        h1.setTextColor(Color.WHITE);
        h1.setLetterSpacing(0f);
        h1.setMaxLines(2);
        titleCol.addView(h1);
        TextView sub = UiKit.text(this, "让每一笔报销清晰可溯", 15.5f, 0xD9FFFFFF, false);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subLp.topMargin = UiKit.dp(this, 4);
        titleCol.addView(sub, subLp);
        brandRow.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        welcomeContent.addView(brandRow, brandLp);

        LinearLayout sloganWrap = new LinearLayout(this);
        sloganWrap.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams slLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slLp.topMargin = UiKit.dp(this, 26);
        View leftBar = new View(this);
        leftBar.setBackgroundColor(0x47FFFFFF);
        sloganWrap.addView(leftBar, new LinearLayout.LayoutParams(UiKit.dp(this, 2), ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout sloganList = new LinearLayout(this);
        sloganList.setOrientation(LinearLayout.VERTICAL);
        sloganList.setPadding(UiKit.dp(this, 14), 0, 0, 0);
        String[][] items = {
                {"线上提交", "票据拍照 OCR 识别，告别纸质打印"},
                {"自动流转", "按报销类型智能路由审批人"},
                {"全程可查", "进度实时追踪，超时自动催办"}
        };
        for (int i = 0; i < items.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView b = UiKit.text(this, items[i][0], 14f, Color.WHITE, true);
            b.setBackground(UiKit.roundBg(this, Color.TRANSPARENT, 0x66FFFFFF, 1f, 6f));
            b.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 3), UiKit.dp(this, 8), UiKit.dp(this, 3));
            row.addView(b);
            TextView desc = UiKit.text(this, items[i][1], 15f, 0xEBFFFFFF, false);
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            dlp.leftMargin = UiKit.dp(this, 9);
            row.addView(desc, dlp);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rlp.topMargin = UiKit.dp(this, 14);
            sloganList.addView(row, rlp);
        }
        sloganWrap.addView(sloganList, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        welcomeContent.addView(sloganWrap, slLp);

        TextView hint = UiKit.text(this, "轻触屏幕进入登录", 15f, 0xCCFFFFFF, false);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hintLp.topMargin = UiKit.dp(this, 36);
        welcomeContent.addView(hint, hintLp);

        splash.addView(welcomeContent, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        splash.setClickable(true);
        return splash;
    }

    private void buildAppLayer() {
        appShell = new FrameLayout(this);
        appShell.setVisibility(View.GONE);
        rootFrame.addView(appShell, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout mainCol = new LinearLayout(this);
        mainCol.setOrientation(LinearLayout.VERTICAL);
        mainCol.setBackgroundColor(Models.BG);
        appShell.addView(mainCol, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 1. Topbar（58dp 高，白底细边）
        LinearLayout topbar = new LinearLayout(this);
        topbar.setOrientation(LinearLayout.HORIZONTAL);
        topbar.setGravity(Gravity.CENTER_VERTICAL);
        topbar.setBackgroundColor(Models.CARD);
        topbar.setPadding(UiKit.dp(this, 4), 0, UiKit.dp(this, 6), 0);
        topbar.setElevation(UiKit.dp(this, 3));
        topbar.setClickable(true);
        mainCol.addView(topbar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(this, 56)));
        mainCol.addView(UiKit.divider(this));

        menuBtn = makeTopIconBtn("menu", Models.INK_2, v -> openSidebar());
        topbar.addView(menuBtn);

        // 顶栏搜索框（回车搜索跳我的单据）
        LinearLayout searchBox = new LinearLayout(this);
        searchBox.setOrientation(LinearLayout.HORIZONTAL);
        searchBox.setGravity(Gravity.CENTER_VERTICAL);
        searchBox.setBackground(UiKit.roundBg(this, Models.BG, Models.LINE, 1f, 8f));
        searchBox.setPadding(UiKit.dp(this, 9), 0, UiKit.dp(this, 8), 0);
        searchBox.addView(IconFactory.iconView(this, "search", 15, Models.INK_3));

        topSearchEt = new EditText(this);
        topSearchEt.setHint("搜索单号 / 事由");
        topSearchEt.setHintTextColor(Models.INK_3);
        topSearchEt.setTextColor(Models.INK);
        topSearchEt.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        topSearchEt.setSingleLine(true);
        topSearchEt.setMinWidth(0);
        topSearchEt.setMinimumWidth(0);
        topSearchEt.setBackground(null);
        topSearchEt.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        topSearchEt.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 4), UiKit.dp(this, 6));
        topSearchEt.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                doTopSearch(topSearchEt.getText().toString());
                return true;
            }
            return false;
        });
        searchBox.addView(topSearchEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(0, UiKit.dp(this, 36), 1f);
        sblp.leftMargin = UiKit.dp(this, 6);
        sblp.rightMargin = UiKit.dp(this, 6);
        topbar.addView(searchBox, sblp);

        // 盾牌（新手引导）
        shieldBtn = makeTopIconBtn("shield", Models.INK_2, v -> startTour());
        topbar.addView(shieldBtn);

        // 铃铛（消息通知 + 红色未读角标）
        FrameLayout bellWrap = new FrameLayout(this);
        bellWrap.setClickable(true);
        bellWrap.setOnClickListener(v -> openNoticeDrawer());
        ImageView bellIv = IconFactory.iconView(this, "bell", 19, Models.INK_2);
        FrameLayout.LayoutParams bivLp = new FrameLayout.LayoutParams(UiKit.dp(this, 19), UiKit.dp(this, 19));
        bivLp.gravity = Gravity.CENTER;
        bellWrap.addView(bellIv, bivLp);
        bellBadge = new TextView(this);
        bellBadge.setTextColor(Color.WHITE);
        bellBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        bellBadge.setTypeface(Typeface.DEFAULT_BOLD);
        bellBadge.setGravity(Gravity.CENTER);
        bellBadge.setBackground(UiKit.roundBg(this, Models.RED, 0, 0, 8f));
        bellBadge.setPadding(UiKit.dp(this, 4), 0, UiKit.dp(this, 4), 0);
        FrameLayout.LayoutParams bbLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, UiKit.dp(this, 15));
        bbLp.gravity = Gravity.TOP | Gravity.END;
        bbLp.topMargin = UiKit.dp(this, 3);
        bbLp.rightMargin = UiKit.dp(this, 2);
        bellWrap.addView(bellBadge, bbLp);
        bellBtn = bellWrap;
        topbar.addView(bellWrap, new LinearLayout.LayoutParams(UiKit.dp(this, 40), UiKit.dp(this, 40)));

        // 右上角角色切换按钮
        LinearLayout roleBtn = new LinearLayout(this);
        roleBtn.setOrientation(LinearLayout.HORIZONTAL);
        roleBtn.setGravity(Gravity.CENTER_VERTICAL);
        roleBtn.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 4), UiKit.dp(this, 4), UiKit.dp(this, 4));
        roleBtn.setClickable(true);
        roleBtn.setOnClickListener(v -> openRoleMenu());
        topAvatarTv = UiKit.avatar(this, "张", Models.PRIMARY, 32);
        roleBtn.addView(topAvatarTv);
        LinearLayout roleMeta = new LinearLayout(this);
        roleMeta.setOrientation(LinearLayout.VERTICAL);
        topNameTv = UiKit.text(this, "张同学", 12f, Models.INK, true);
        topRoleTv = UiKit.text(this, "申请人", 10f, Models.INK_3, false);
        topNameTv.setSingleLine(true);
        topRoleTv.setSingleLine(true);
        roleMeta.addView(topNameTv);
        roleMeta.addView(topRoleTv);
        LinearLayout.LayoutParams rmlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rmlp.leftMargin = UiKit.dp(this, 6);
        rmlp.rightMargin = UiKit.dp(this, 2);
        roleBtn.addView(roleMeta, rmlp);
        roleBtn.addView(IconFactory.iconView(this, "down", 12, Models.INK_3));
        topbar.addView(roleBtn);

        // 2. 主内容区（ScrollView + 8 页切换）
        contentScroll = new ScrollView(this);
        contentScroll.setFillViewport(true);
        pageHost = new FrameLayout(this);
        int pad = UiKit.dp(this, 14);
        pageHost.setPadding(pad, UiKit.dp(this, 16), pad, UiKit.dp(this, 36));
        contentScroll.addView(pageHost, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        mainCol.addView(contentScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        dashboardPage = new DashboardPage(this, this);
        wizardPage = new WizardPage(this, this);
        minePage = new ListPages.MinePage(this, this);
        approvalPage = new ListPages.ApprovalPage(this, this);
        financePage = new ListPages.FinancePage(this, this);
        financeAllPage = new ListPages.FinanceAllPage(this, this);
        ocrDebugPage = new ListPages.OcrDebugPage(this, this);
        faqPage = new FaqPage(this, this);

        View[] allPages = {dashboardPage, wizardPage, minePage, approvalPage, financePage, financeAllPage, ocrDebugPage, faqPage};
        for (View p : allPages) {
            p.setVisibility(View.GONE);
            pageHost.addView(p, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        // 3. 左侧导航抽屉
        buildSidebarOverlay();

        // 4. 角色切换下拉层
        buildRoleMenuOverlay();

        // 5. 右侧单据详情抽屉 + 通知抽屉 + 新手引导
        claimDrawer = new ClaimDetailDrawer(this, this);
        appShell.addView(claimDrawer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        noticeDrawer = new NoticeDrawer(this, this);
        appShell.addView(noticeDrawer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        tourOverlay = new TourOverlay(this, this);
        appShell.addView(tourOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildSidebarOverlay() {
        sidebarOverlay = new FrameLayout(this);
        sidebarOverlay.setVisibility(View.GONE);
        sidebarOverlay.setClickable(true);

        sidebarMask = new View(this);
        sidebarMask.setBackgroundColor(0x5518221D);
        sidebarMask.setOnClickListener(v -> closeSidebar());
        sidebarOverlay.addView(sidebarMask, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout sidebar = new LinearLayout(this);
        sidebar.setOrientation(LinearLayout.VERTICAL);
        sidebar.setBackgroundColor(Models.CARD);
        sidebar.setElevation(UiKit.dp(this, 10));
        sidebar.setClickable(true);

        // 品牌头
        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.HORIZONTAL);
        brand.setGravity(Gravity.CENTER_VERTICAL);
        brand.setPadding(UiKit.dp(this, 18), UiKit.dp(this, 20), UiKit.dp(this, 18), UiKit.dp(this, 16));
        LinearLayout logo = new LinearLayout(this);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(UiKit.roundBg(this, Models.PRIMARY, 0, 0, 9f));
        logo.addView(IconFactory.iconView(this, "brand", 21, Color.WHITE));
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(UiKit.dp(this, 36), UiKit.dp(this, 36));
        llp.rightMargin = UiKit.dp(this, 11);
        brand.addView(logo, llp);

        LinearLayout bText = new LinearLayout(this);
        bText.setOrientation(LinearLayout.VERTICAL);
        bText.addView(UiKit.serifHeading(this, "校园智能报销", 16.5f));
        bText.addView(UiKit.text(this, "审批平台", 10.5f, Models.INK_3, false));
        brand.addView(bText);
        sidebar.addView(brand);
        sidebar.addView(UiKit.divider(this));

        sidebarNavList = new LinearLayout(this);
        sidebarNavList.setOrientation(LinearLayout.VERTICAL);
        sidebarNavList.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 10), UiKit.dp(this, 12), UiKit.dp(this, 10));
        sidebar.addView(sidebarNavList, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        String[][] items = {
                {"dashboard", "dashboard", "工作台"},
                {"create",    "plus",      "发起报销"},
                {"mine",      "doc",       "我的单据"},
                {"cc",        "doc",       "抄送我的"},
                {"approval",  "approval_nav", "审批中心"},
                {"finance",   "chart",     "财务看板"},
                {"ocr-debug", "ocr",       "OCR 调试台"},
                {"ocr-scan",  "ocr",       "票据识别"},
                {"faq",       "help",      "帮助中心"}
        };
        for (String[] it : items) {
            final String pageKey = it[0];
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(UiKit.dp(this, 12), UiKit.dp(this, 11), UiKit.dp(this, 12), UiKit.dp(this, 11));
            row.setClickable(true);
            row.setOnClickListener(v -> {
                closeSidebar();
                if ("create".equals(pageKey)) startCreate(null, null);
                else if ("ocr-scan".equals(pageKey)) openOcrLab();
                else if ("cc".equals(pageKey)) {
                    // 申请人没有审批中心入口，单独给一个"抄送我的"捷径，直接落到 cc tab
                    appStore.approvalTab = "cc";
                    go("approval");
                } else go(pageKey);
            });
            ImageView iv = IconFactory.iconView(this, it[1], 19, Models.INK_2);
            iv.setTag("icon");
            row.addView(iv);
            TextView tv = UiKit.text(this, it[2], 14f, Models.INK_2, false);
            tv.setTag("label");
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = UiKit.dp(this, 11);
            row.addView(tv, tlp);

            if ("approval".equals(pageKey)) {
                navTodoBadge = new TextView(this);
                navTodoBadge.setTextColor(Color.WHITE);
                navTodoBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
                navTodoBadge.setTypeface(Typeface.DEFAULT_BOLD);
                navTodoBadge.setGravity(Gravity.CENTER);
                navTodoBadge.setBackground(UiKit.roundBg(this, Models.RED, 0, 0, 10f));
                navTodoBadge.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 1), UiKit.dp(this, 6), UiKit.dp(this, 1));
                row.addView(navTodoBadge);
            }
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = UiKit.dp(this, 3);
            sidebarNavList.addView(row, rlp);
            navItems.put(pageKey, row);
        }

        // 重置测试数据快捷入口（与 app.js App.resetMockData 对应）
        LinearLayout foot = new LinearLayout(this);
        foot.setOrientation(LinearLayout.VERTICAL);
        foot.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 10), UiKit.dp(this, 14), UiKit.dp(this, 16));
        TextView resetBtn = UiKit.btnGhost(this, "重置演示数据", true);
        resetBtn.setOnClickListener(v -> {
            appStore.resetMockData();
            closeSidebar();
            applyUserChrome();
            go(appStore.page);
            toast("测试数据已重置为 14 条种子单据", false);
        });
        foot.addView(resetBtn, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sidebar.addView(foot);

        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(UiKit.dp(this, 240), ViewGroup.LayoutParams.MATCH_PARENT);
        slp.gravity = Gravity.START;
        sidebarPanel = sidebar;
        sidebarOverlay.addView(sidebar, slp);
        appShell.addView(sidebarOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildRoleMenuOverlay() {
        roleMenuOverlay = new FrameLayout(this);
        roleMenuOverlay.setVisibility(View.GONE);
        roleMenuOverlay.setClickable(true);
        roleMenuOverlay.setOnClickListener(v -> closeRoleMenu());

        LinearLayout menu = new LinearLayout(this);
        menu.setOrientation(LinearLayout.VERTICAL);
        menu.setBackground(UiKit.roundBg(this, Models.CARD, Models.LINE, 1f, 10f));
        menu.setElevation(UiKit.dp(this, 12));
        menu.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 8), UiKit.dp(this, 8), UiKit.dp(this, 8));
        menu.setClickable(true);

        TextView head = UiKit.text(this, "切换演示角色（一键切换）", 11.5f, Models.INK_3, false);
        head.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 6), UiKit.dp(this, 10), UiKit.dp(this, 6));
        menu.addView(head);

        int[] avColors = {Models.PRIMARY, Models.GREEN, Models.ORANGE, Models.CYAN, Models.PURPLE, Models.INK};
        for (int i = 0; i < Models.DEMO_ACCOUNTS.size(); i++) {
            DemoAccount acc = Models.DEMO_ACCOUNTS.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 8), UiKit.dp(this, 10), UiKit.dp(this, 8));
            row.setClickable(true);
            row.setOnClickListener(v -> {
                closeRoleMenu();
                switchUser(acc.u);
            });
            row.addView(UiKit.avatar(this, acc.name.substring(0, 1), avColors[i % avColors.length], 26));
            TextView name = UiKit.text(this, acc.name, 13f, Models.INK, true);
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            nlp.leftMargin = UiKit.dp(this, 9);
            row.addView(name, nlp);
            row.addView(UiKit.text(this, acc.desc, 11f, Models.INK_3, false));
            menu.addView(row);
        }

        View div = UiKit.divider(this);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, UiKit.dp(this, 1)));
        dlp.topMargin = UiKit.dp(this, 5);
        dlp.bottomMargin = UiKit.dp(this, 5);
        menu.addView(div, dlp);

        LinearLayout logoutRow = new LinearLayout(this);
        logoutRow.setOrientation(LinearLayout.HORIZONTAL);
        logoutRow.setGravity(Gravity.CENTER_VERTICAL);
        logoutRow.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 9), UiKit.dp(this, 10), UiKit.dp(this, 9));
        logoutRow.setClickable(true);
        logoutRow.setOnClickListener(v -> {
            closeRoleMenu();
            logout();
        });
        logoutRow.addView(IconFactory.iconView(this, "logout", 16, Models.RED));
        TextView loTv = UiKit.text(this, "退出登录", 13f, Models.RED, true);
        LinearLayout.LayoutParams lolp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lolp.leftMargin = UiKit.dp(this, 9);
        logoutRow.addView(loTv, lolp);
        menu.addView(logoutRow);

        FrameLayout.LayoutParams mlp = new FrameLayout.LayoutParams(UiKit.dp(this, 260), ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.gravity = Gravity.TOP | Gravity.END;
        mlp.topMargin = UiKit.dp(this, 56);
        mlp.rightMargin = UiKit.dp(this, 10);
        roleMenuPanel = menu;
        roleMenuOverlay.addView(menu, mlp);
        appShell.addView(roleMenuOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void buildToastLayer() {
        toastBar = new LinearLayout(this);
        toastBar.setOrientation(LinearLayout.HORIZONTAL);
        toastBar.setGravity(Gravity.CENTER_VERTICAL);
        toastBar.setBackground(UiKit.roundBg(this, Models.TOAST_BG, 0, 0, 9f));
        toastBar.setElevation(UiKit.dp(this, 16));
        toastBar.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 10), UiKit.dp(this, 16), UiKit.dp(this, 10));
        toastBar.setVisibility(View.GONE);

        toastIcon = IconFactory.iconView(this, "approved", 17, Models.GREEN);
        toastBar.addView(toastIcon);
        toastText = UiKit.text(this, "", 13f, Color.WHITE, false);
        toastText.setMaxLines(5);
        toastText.setMaxWidth(UiKit.dp(this, 300));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.leftMargin = UiKit.dp(this, 8);
        toastBar.addView(toastText, tlp);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        lp.topMargin = UiKit.dp(this, 68);
        lp.leftMargin = UiKit.dp(this, 16);
        lp.rightMargin = UiKit.dp(this, 16);
        rootFrame.addView(toastBar, lp);
    }

    private View makeTopIconBtn(String icon, int color, View.OnClickListener onClick) {
        FrameLayout box = new FrameLayout(this);
        box.setClickable(true);
        box.setOnClickListener(onClick);
        ImageView iv = IconFactory.iconView(this, icon, 19, color);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(UiKit.dp(this, 19), UiKit.dp(this, 19));
        lp.gravity = Gravity.CENTER;
        box.addView(iv, lp);
        box.setLayoutParams(new LinearLayout.LayoutParams(UiKit.dp(this, 40), UiKit.dp(this, 40)));
        return box;
    }

    private void showLogin() {
        appShell.setVisibility(View.GONE);
        loginLayer.setAlpha(1f);
        loginLayer.setVisibility(View.VISIBLE);
        loginView.setAlpha(1f);
        loginView.setVisibility(View.VISIBLE);
        librarySplash.setAlpha(1f);
        librarySplash.setVisibility(View.VISIBLE);
        loginView.resetCaptcha();
    }

    private void showAppShell() {
        UiMotion.fadeIn(appShell);
        UiMotion.fadeOut(loginLayer, null);
    }

    private void openSidebar() {
        sidebarGen++;
        sidebarOverlay.setVisibility(View.VISIBLE);
        UiMotion.slideInStart(sidebarMask, sidebarPanel);
    }

    private void closeSidebar() {
        if (sidebarOverlay.getVisibility() != View.VISIBLE) return;
        final int gen = ++sidebarGen;
        UiMotion.slideOutStart(sidebarMask, sidebarPanel, () -> {
            if (gen == sidebarGen) sidebarOverlay.setVisibility(View.GONE);
        });
    }

    private void openRoleMenu() {
        roleMenuGen++;
        roleMenuOverlay.setVisibility(View.VISIBLE);
        UiMotion.popIn(roleMenuPanel);
    }

    private void closeRoleMenu() {
        if (roleMenuOverlay.getVisibility() != View.VISIBLE) return;
        final int gen = ++roleMenuGen;
        UiMotion.popOut(roleMenuPanel, () -> {
            if (gen == roleMenuGen) roleMenuOverlay.setVisibility(View.GONE);
        });
    }

    private void applyUserChrome() {
        User u = appStore.user;
        if (u == null) return;
        topNameTv.setText(u.realName);
        String roleShort = u.roleShort();
        topRoleTv.setText(roleShort);
        topAvatarTv.setText(u.realName.substring(0, 1));
        int avColor = u.hasRole("FINANCE", "ADMIN") ? Models.PURPLE
                : u.hasRole("APPROVER", "COLLEGE") ? Models.ORANGE : Models.PRIMARY;
        topAvatarTv.setBackground(UiKit.roundBg(this, avColor, 0, 0, 8f));

        // 角色导航权限（注意：王老师作为学生单据指导老师有待办时也允许进入审批中心）
        boolean canApproval = u.isApprover() || !appStore.todoRows.isEmpty();
        boolean canFinance = u.isFinance();
        boolean canOcr = u.hasRole("ADMIN");
        setNavVisible("approval", canApproval);
        // 能进审批中心的人从里面的 tab 看抄送；进不去的（申请人）保留独立入口
        setNavVisible("cc", !canApproval);
        setNavVisible("finance", canFinance);
        setNavVisible("ocr-debug", canOcr);

        updateBadges();
        if (appStore.mineKw == null && topSearchEt != null && topSearchEt.getText().length() > 0) {
            topSearchEt.setText("");
        }
    }

    private void setNavVisible(String key, boolean show) {
        LinearLayout row = navItems.get(key);
        if (row != null) row.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void updateBadges() {
        int todoN = appStore.todoRows.size();
        if (navTodoBadge != null) {
            navTodoBadge.setText(todoN > 99 ? "99+" : String.valueOf(todoN));
            navTodoBadge.setVisibility(todoN > 0 ? View.VISIBLE : View.GONE);
        }
        int unread = 0;
        for (NotifyItem n : appStore.notifies) if (!n.readFlag) unread++;
        if (bellBadge != null) {
            bellBadge.setText(unread > 99 ? "99+" : String.valueOf(unread));
            bellBadge.setVisibility(unread > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void updateNavHighlight(String activePage) {
        for (Map.Entry<String, LinearLayout> e : navItems.entrySet()) {
            boolean on = e.getKey().equals(activePage) || ("financeAll".equals(activePage) && "finance".equals(e.getKey()));
            LinearLayout row = e.getValue();
            row.setBackground(on ? UiKit.roundBg(this, Models.PRIMARY_L, 0, 0, 8f) : null);
            TextView tv = row.findViewWithTag("label");
            if (tv != null) {
                tv.setTextColor(on ? Models.PRIMARY : Models.INK_2);
                tv.setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
            }
        }
    }

    private void doTopSearch(String raw) {
        String kw = raw == null ? "" : raw.trim();
        if (kw.isEmpty()) {
            toast("请输入单号 / 事由 / 项目编号关键词", true);
            return;
        }
        appStore.mineKw = kw;
        appStore.mineTab = "all";
        appStore.pgMine = 1;
        go("mine");
    }

    /* ---------------- Host 接口实现 ---------------- */
    @Override public AppStore store() { return appStore; }

    @Override
    public void toast(String msg, boolean isError) {
        toastIcon.setImageDrawable(IconFactory.create(isError ? "close" : "approved", isError ? Models.RED : Models.GREEN));
        toastText.setText(msg);
        UiMotion.toastIn(toastBar);
        if (hideToastTask != null) handler.removeCallbacks(hideToastTask);
        hideToastTask = () -> UiMotion.toastOut(toastBar);
        handler.postDelayed(hideToastTask, 3200);
    }

    @Override
    public void go(String page) {
        appStore.page = page;
        updateNavHighlight(page);
        View[] pages = {dashboardPage, wizardPage, minePage, approvalPage, financePage, financeAllPage, ocrDebugPage, faqPage};
        for (View p : pages) p.setVisibility(View.GONE);

        View shown;
        switch (page) {
            case "create":
                shown = wizardPage;
                break;
            case "mine":
                minePage.render();
                shown = minePage;
                break;
            case "approval":
                approvalPage.render();
                shown = approvalPage;
                break;
            case "finance":
                financePage.render();
                shown = financePage;
                break;
            case "financeAll":
                financeAllPage.resetAndRender();
                shown = financeAllPage;
                break;
            case "ocr-debug":
                ocrDebugPage.render();
                shown = ocrDebugPage;
                break;
            case "faq":
                shown = faqPage;
                break;
            case "dashboard":
            default:
                appStore.page = "dashboard";
                dashboardPage.render();
                shown = dashboardPage;
                break;
        }
        UiMotion.riseIn(shown);
        contentScroll.scrollTo(0, 0);
    }

    @Override
    public void goMine(String tab) {
        if (tab != null) appStore.mineTab = tab;
        appStore.pgMine = 1;
        go("mine");
    }

    @Override
    public void startCreate(String type, Long editId) {
        appStore.page = "create";
        updateNavHighlight("create");
        View[] pages = {dashboardPage, wizardPage, minePage, approvalPage, financePage, financeAllPage, ocrDebugPage, faqPage};
        for (View p : pages) p.setVisibility(View.GONE);
        UiMotion.riseIn(wizardPage);
        wizardPage.start(type, editId);
        contentScroll.scrollTo(0, 0);
    }

    @Override public void openClaimDrawer(long claimId) { claimDrawer.openClaim(claimId); }
    @Override public void openTodoDrawer(long todoId) { claimDrawer.openTodo(todoId); }

    @Override public void ensureFooterVisible() {
        if (contentScroll == null) return;
        contentScroll.postDelayed(() -> contentScroll.fullScroll(View.FOCUS_DOWN), 120);
    }
    @Override public void openNoticeDrawer() { noticeDrawer.open(); }
    @Override public void startTour() { tourOverlay.start(); }

    @Override
    public void onLoginSuccess() {
        showAppShell();
        applyUserChrome();
        go("dashboard");
        handler.postDelayed(() -> tourOverlay.maybeStart(), 450);
    }

    @Override
    public void switchUser(String username) {
        DemoAccount acc = null;
        for (DemoAccount a : Models.DEMO_ACCOUNTS) if (a.u.equals(username)) { acc = a; break; }
        User target = Models.MOCK_USERS.get(username);
        if (acc == null || target == null) return;
        if (appStore.user != null && username.equals(appStore.user.username)) {
            toast("当前已登录为 " + acc.name, false);
            return;
        }
        appStore.user = target;
        appStore.mineTab = "all";
        appStore.approvalTab = "todo";
        appStore.pbFilter = "current";
        appStore.mineKw = null;
        claimDrawer.close();
        noticeDrawer.close();
        appStore.loadMockData();
        appStore.saveSession();
        applyUserChrome();
        go("dashboard");
        handler.postDelayed(() -> tourOverlay.maybeStart(), 450);
        toast("已切换账号：" + acc.name + "（" + acc.desc + "）", false);
    }

    @Override
    public void logout() {
        appStore.clearSession();
        appStore.user = null;
        claimDrawer.close();
        noticeDrawer.close();
        tourOverlay.finish();
        showLogin();
    }

    @Override
    public void refreshChrome() {
        applyUserChrome();
    }

    @Override
    public void requestPickFile(String mimeType, FilePickCallback callback) {
        this.pendingFileCallback = callback;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(mimeType == null ? "*/*" : mimeType);
        try {
            startActivityForResult(intent, REQUEST_PICK_FILE);
        } catch (Exception e) {
            // 模拟器若无文档选择器，直接回退一个虚拟发票附件，保证流程不中断
            if (pendingFileCallback != null) {
                pendingFileCallback.onPicked(null, "电子发票_" + (System.currentTimeMillis() % 10000) + ".pdf");
                pendingFileCallback = null;
            }
        }
    }

    @Override
    public View findTourTarget(String key) {
        switch (key) {
            case "processBoard": return dashboardPage.processBoard;
            case "dashStats": return dashboardPage.dashStatsBox;
            case "bell": return bellBtn;
            case "shield": return shieldBtn;
            case "menu": return menuBtn;
            default: return null;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_PICK_FILE && pendingFileCallback != null) {
            FilePickCallback cb = pendingFileCallback;
            pendingFileCallback = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                Uri uri = data.getData();
                String name = resolveDisplayName(uri);
                cb.onPicked(uri, name);
            }
        } else if (requestCode == REQUEST_QR_SCAN && pendingQrCallback != null) {
            QrScanCallback cb = pendingQrCallback;
            pendingQrCallback = null;
            if (resultCode == RESULT_OK && data != null) {
                cb.onResult(data.getStringExtra(QrScanActivity.EXTRA_QR_RAW), null);
            } else if (data != null && data.getStringExtra(QrScanActivity.EXTRA_QR_ERROR) != null) {
                cb.onResult(null, data.getStringExtra(QrScanActivity.EXTRA_QR_ERROR));
            } else {
                cb.onResult(null, "已取消扫码");
            }
        }
    }

    @Override
    public void scanInvoiceQr(QrScanCallback callback) {
        this.pendingQrCallback = callback;
        Intent intent = new Intent(this, QrScanActivity.class);
        try {
            startActivityForResult(intent, REQUEST_QR_SCAN);
        } catch (Exception e) {
            pendingQrCallback = null;
            if (callback != null) callback.onResult(null, "当前设备无法打开扫码页：" + e.getMessage());
        }
    }

    /** 打开票据识别实验室（密钥配置 / 单张试识别 / 识别记录）。 */
    private void openOcrLab() {
        try {
            startActivity(new Intent(this, OcrModuleActivity.class));
        } catch (Exception e) {
            toast("无法打开票据识别页：" + e.getMessage(), true);
        }
    }

    private String resolveDisplayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (idx >= 0) return c.getString(idx);
            }
        } catch (Exception ignored) {}
        return "发票附件";
    }

    /** 返回键处理：true = 已被页面消费（关抽屉/回首页），false = 交给系统（退出 App）。 */
    private boolean handleBack() {
        if (tourOverlay != null && tourOverlay.isOpen()) { tourOverlay.finish(); return true; }
        if (claimDrawer != null && claimDrawer.isOpen()) { claimDrawer.close(); return true; }
        if (noticeDrawer != null && noticeDrawer.isOpen()) { noticeDrawer.close(); return true; }
        if (roleMenuOverlay != null && roleMenuOverlay.getVisibility() == View.VISIBLE) { closeRoleMenu(); return true; }
        if (sidebarOverlay != null && sidebarOverlay.getVisibility() == View.VISIBLE) { closeSidebar(); return true; }
        if (appShell != null && appShell.getVisibility() == View.VISIBLE && !"dashboard".equals(appStore.page)) {
            go("dashboard");
            return true;
        }
        return false;
    }
}
