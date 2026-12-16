package com.example.oareimbursejava.ui;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BackgroundColorSpan;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.oareimbursejava.model.Models;
import com.example.oareimbursejava.model.Models.FaqCategory;
import com.example.oareimbursejava.model.Models.FaqItem;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 1:1 复刻 index.html [data-page="faq"] 与 app.js App.faq（含 2-4 gram 相关性评分、<mark> 高亮、AI 检索提示、分类浏览）。
 */
public class FaqPage extends LinearLayout {

    private final Host host;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final EditText searchInput;
    private final LinearLayout defaultView;
    private final LinearLayout searchingView;
    private final LinearLayout thinkingView;
    private final LinearLayout resultMetaBox;
    private final LinearLayout resultListBox;
    private final LinearLayout recommendBox;

    public FaqPage(Context ctx, Host host) {
        super(ctx);
        this.host = host;
        setOrientation(LinearLayout.VERTICAL);

        addView(UiKit.serifHeading(ctx, "帮助中心", 21f));
        TextView sub = UiKit.text(ctx, "AI 智能问答 · 关键词搜答案 · 24h 在线", 12.5f, Models.INK_3, false);
        LayoutParams slp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        slp.topMargin = UiKit.dp(ctx, 3);
        slp.bottomMargin = UiKit.dp(ctx, 14);
        addView(sub, slp);

        // 搜索面板
        LinearLayout searchPanel = UiKit.panel(ctx);
        LinearLayout sBox = new LinearLayout(ctx);
        sBox.setOrientation(LinearLayout.HORIZONTAL);
        sBox.setGravity(Gravity.CENTER_VERTICAL);
        sBox.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE_2, 1.5f, 10f));
        sBox.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 4), UiKit.dp(ctx, 5), UiKit.dp(ctx, 4));
        sBox.addView(IconFactory.iconView(ctx, "search", 17, Models.INK_3));

        searchInput = new EditText(ctx);
        searchInput.setHint("输入你的问题，比如：发票怎么验真？大额报销需要谁审批？");
        searchInput.setHintTextColor(Models.INK_3);
        searchInput.setTextColor(Models.INK);
        searchInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        searchInput.setSingleLine(true);
        searchInput.setBackground(null);
        searchInput.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchInput.setPadding(UiKit.dp(ctx, 8), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8), UiKit.dp(ctx, 8));
        searchInput.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                doSearch();
                return true;
            }
            return false;
        });
        sBox.addView(searchInput, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        TextView sBtn = UiKit.btnPrimary(ctx, "搜索", true);
        sBtn.setOnClickListener(v -> doSearch());
        sBox.addView(sBtn);
        searchPanel.addView(sBox);

        // 热门搜索标签
        HorizontalScrollView hotScroll = new HorizontalScrollView(ctx);
        hotScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout hotRow = new LinearLayout(ctx);
        hotRow.setOrientation(LinearLayout.HORIZONTAL);
        hotRow.setGravity(Gravity.CENTER_VERTICAL);
        hotRow.addView(IconFactory.iconView(ctx, "fire", 14, Models.ORANGE));
        TextView hl = UiKit.text(ctx, "热门搜索：", 12f, Models.INK_3, false);
        LayoutParams hlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        hlp.leftMargin = UiKit.dp(ctx, 4);
        hotRow.addView(hl, hlp);
        for (String tag : Models.FAQ_HOT_TAGS) {
            TextView tv = UiKit.text(ctx, tag, 12f, Models.INK_2, false);
            tv.setBackground(UiKit.roundBg(ctx, Models.CARD, Models.LINE_2, 1f, 16f));
            tv.setPadding(UiKit.dp(ctx, 11), UiKit.dp(ctx, 4), UiKit.dp(ctx, 11), UiKit.dp(ctx, 4));
            tv.setClickable(true);
            tv.setOnClickListener(v -> quickSearch(tag));
            LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            tlp.leftMargin = UiKit.dp(ctx, 6);
            hotRow.addView(tv, tlp);
        }
        hotScroll.addView(hotRow);
        LayoutParams hsLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        hsLp.topMargin = UiKit.dp(ctx, 13);
        searchPanel.addView(hotScroll, hsLp);
        addView(searchPanel);

        // 结果面板
        LinearLayout resPanel = UiKit.panel(ctx);
        LayoutParams rpLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        rpLp.topMargin = UiKit.dp(ctx, 14);

        // 默认态：分类浏览
        defaultView = new LinearLayout(ctx);
        defaultView.setOrientation(LinearLayout.VERTICAL);
        LinearLayout dh = new LinearLayout(ctx);
        dh.setOrientation(LinearLayout.HORIZONTAL);
        dh.setGravity(Gravity.CENTER_VERTICAL);
        dh.addView(IconFactory.iconView(ctx, "book", 18, Models.ORANGE));
        TextView dhTitle = UiKit.text(ctx, "按分类浏览", 15f, Models.INK, true);
        LayoutParams dtlp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        dtlp.leftMargin = UiKit.dp(ctx, 6);
        dh.addView(dhTitle, dtlp);
        TextView guideBtn = UiKit.btnGhost(ctx, "▶ 新手引导（30秒）", true, Models.PRIMARY, 0xFFCBDCD4);
        guideBtn.setOnClickListener(v -> host.startTour());
        dh.addView(guideBtn);
        defaultView.addView(dh);

        LinearLayout catsBox = new LinearLayout(ctx);
        catsBox.setOrientation(LinearLayout.VERTICAL);
        LayoutParams cblp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        cblp.topMargin = UiKit.dp(ctx, 12);
        for (int i = 0; i < Models.FAQ_CATEGORIES.size(); i++) {
            FaqCategory c = Models.FAQ_CATEGORIES.get(i);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 10f));
            card.setPadding(UiKit.dp(ctx, 15), UiKit.dp(ctx, 14), UiKit.dp(ctx, 15), UiKit.dp(ctx, 14));
            card.setClickable(true);
            card.setOnClickListener(v -> searchByCat(c.name));

            LinearLayout top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(IconFactory.iconView(ctx, c.icon, 20, Models.PRIMARY));
            TextView cn = UiKit.text(ctx, c.name, 14f, Models.INK, true);
            LayoutParams clp = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            clp.leftMargin = UiKit.dp(ctx, 8);
            top.addView(cn, clp);
            top.addView(UiKit.text(ctx, c.count + " 条问答", 11.5f, Models.INK_3, false));
            card.addView(top);

            TextView desc = UiKit.text(ctx, c.desc, 12f, Models.INK_2, false);
            LayoutParams dlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            dlp.topMargin = UiKit.dp(ctx, 6);
            card.addView(desc, dlp);

            LayoutParams cardLp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) cardLp.topMargin = UiKit.dp(ctx, 10);
            catsBox.addView(card, cardLp);
        }
        defaultView.addView(catsBox, cblp);
        resPanel.addView(defaultView);

        // 搜索态
        searchingView = new LinearLayout(ctx);
        searchingView.setOrientation(LinearLayout.VERTICAL);
        searchingView.setVisibility(View.GONE);

        thinkingView = new LinearLayout(ctx);
        thinkingView.setOrientation(LinearLayout.HORIZONTAL);
        thinkingView.setGravity(Gravity.CENTER_VERTICAL);
        thinkingView.setBackground(UiKit.roundBg(ctx, Models.PRIMARY_L, 0, 0, 8f));
        thinkingView.setPadding(UiKit.dp(ctx, 14), UiKit.dp(ctx, 10), UiKit.dp(ctx, 14), UiKit.dp(ctx, 10));
        thinkingView.addView(UiKit.text(ctx, "● ● ●  AI 正在为你检索最佳答案…", 13f, Models.PRIMARY, true));
        thinkingView.setVisibility(View.GONE);
        searchingView.addView(thinkingView);

        resultMetaBox = new LinearLayout(ctx);
        resultMetaBox.setOrientation(LinearLayout.HORIZONTAL);
        resultMetaBox.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams rmlp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        rmlp.bottomMargin = UiKit.dp(ctx, 12);
        searchingView.addView(resultMetaBox, rmlp);

        resultListBox = new LinearLayout(ctx);
        resultListBox.setOrientation(LinearLayout.VERTICAL);
        searchingView.addView(resultListBox);

        recommendBox = new LinearLayout(ctx);
        recommendBox.setOrientation(LinearLayout.VERTICAL);
        recommendBox.setVisibility(View.GONE);
        searchingView.addView(recommendBox);

        resPanel.addView(searchingView);
        addView(resPanel, rpLp);
    }

    public void quickSearch(String kw) {
        searchInput.setText(kw);
        doSearch();
    }

    public void showDefault() {
        defaultView.setVisibility(View.VISIBLE);
        searchingView.setVisibility(View.GONE);
        searchInput.setText("");
    }

    private void searchByCat(String catName) {
        List<ScoredFaq> items = new ArrayList<>();
        for (FaqItem f : Models.FAQ_KNOWLEDGE) {
            if (catName.equals(f.cat)) items.add(new ScoredFaq(f, null, Collections.singletonList(catName)));
        }
        showResults(catName + "（共 " + items.size() + " 条）", items, false);
    }

    private void doSearch() {
        String kw = searchInput.getText().toString().trim();
        if (kw.isEmpty()) { showDefault(); return; }
        defaultView.setVisibility(View.GONE);
        searchingView.setVisibility(View.VISIBLE);
        thinkingView.setVisibility(View.VISIBLE);
        resultMetaBox.removeAllViews();
        resultListBox.removeAllViews();
        recommendBox.setVisibility(View.GONE);
        handler.postDelayed(() -> {
            thinkingView.setVisibility(View.GONE);
            runSearch(kw);
        }, 400);
    }

    private void runSearch(String kw) {
        Set<String> terms = new LinkedHashSet<>();
        terms.add(kw);
        for (int len = 2; len <= Math.min(4, kw.length()); len++) {
            for (int i = 0; i <= kw.length() - len; i++) terms.add(kw.substring(i, i + len));
        }
        List<String> termArr = new ArrayList<>();
        for (String t : terms) if (t.length() >= 2) termArr.add(t);

        List<ScoredFaq> scored = new ArrayList<>();
        for (FaqItem f : Models.FAQ_KNOWLEDGE) {
            double score = 0;
            Set<String> hits = new LinkedHashSet<>();
            for (String t : termArr) {
                if (f.q.contains(t)) { score += t.length() * 3.0; hits.add(t); }
                if (f.a.contains(t)) { score += t.length() * 1.5; hits.add(t); }
                for (String k : f.kw) {
                    if (k.contains(t) || t.contains(k)) { score += t.length() * 4.0; hits.add(t); break; }
                }
            }
            if (f.q.contains(kw)) score += 10;
            if (f.a.contains(kw)) score += 5;
            if (f.kw.contains(kw)) score += 12;
            double rounded = Math.round(score * 10.0) / 10.0;
            if (rounded > 0) scored.add(new ScoredFaq(f, rounded, new ArrayList<>(hits)));
        }
        Collections.sort(scored, (a, b) -> Double.compare(b.score, a.score));

        if (scored.isEmpty()) {
            showNoResult(kw);
            return;
        }
        showResults("✓ 找到 " + scored.size() + " 条与 \"" + kw + "\" 相关的问答，按相关度排序", scored, true);
    }

    private void showNoResult(String kw) {
        Context ctx = getContext();
        resultMetaBox.removeAllViews();
        addBackButton(ctx);
        resultMetaBox.addView(UiKit.text(ctx, "未找到与 \"" + kw + "\" 相关的结果", 12.5f, Models.RED, true));
        resultListBox.removeAllViews();
        recommendBox.removeAllViews();
        recommendBox.setVisibility(View.VISIBLE);
        recommendBox.addView(UiKit.text(ctx, "你可能想问这些：", 13.5f, Models.INK_2, true));
        int max = Math.min(4, Models.FAQ_KNOWLEDGE.size());
        for (int i = 0; i < max; i++) {
            FaqItem r = Models.FAQ_KNOWLEDGE.get(i);
            TextView tv = UiKit.text(ctx, r.q, 12.5f, Models.INK_2, false);
            tv.setBackground(UiKit.roundBg(ctx, 0xFFF7F5EE, 0, 0, 7f));
            tv.setPadding(UiKit.dp(ctx, 12), UiKit.dp(ctx, 9), UiKit.dp(ctx, 12), UiKit.dp(ctx, 9));
            tv.setClickable(true);
            tv.setOnClickListener(v -> quickSearch(r.q.substring(0, Math.min(10, r.q.length()))));
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            lp.topMargin = UiKit.dp(ctx, 7);
            recommendBox.addView(tv, lp);
        }
    }

    private void showResults(String metaText, List<ScoredFaq> results, boolean greenMeta) {
        Context ctx = getContext();
        defaultView.setVisibility(View.GONE);
        searchingView.setVisibility(View.VISIBLE);
        thinkingView.setVisibility(View.GONE);
        recommendBox.setVisibility(View.GONE);

        resultMetaBox.removeAllViews();
        addBackButton(ctx);
        resultMetaBox.addView(UiKit.text(ctx, metaText, 12.5f, greenMeta ? Models.GREEN : Models.INK_2, greenMeta));

        resultListBox.removeAllViews();
        for (int i = 0; i < results.size(); i++) {
            ScoredFaq sf = results.get(i);
            LinearLayout card = new LinearLayout(ctx);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(UiKit.roundBg(ctx, Models.SUBTLE, Models.LINE, 1f, 10f));
            card.setPadding(UiKit.dp(ctx, 15), UiKit.dp(ctx, 14), UiKit.dp(ctx, 15), UiKit.dp(ctx, 14));

            LinearLayout qRow = new LinearLayout(ctx);
            qRow.setOrientation(LinearLayout.HORIZONTAL);
            TextView qTv = UiKit.text(ctx, "", 14f, Models.INK, true);
            qTv.setText(highlight("Q：" + sf.item.q, sf.hits));
            qRow.addView(qTv, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            if (sf.score != null) {
                TextView sc = UiKit.tag(ctx, "相关度 " + sf.score, "blue");
                LayoutParams sclp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                sclp.leftMargin = UiKit.dp(ctx, 8);
                qRow.addView(sc, sclp);
            }
            card.addView(qRow);

            TextView aTv = UiKit.text(ctx, "", 13f, Models.INK_2, false);
            aTv.setLineSpacing(UiKit.dp(ctx, 3), 1f);
            aTv.setText(highlight("A：" + sf.item.a, sf.hits));
            LayoutParams alp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            alp.topMargin = UiKit.dp(ctx, 8);
            alp.bottomMargin = UiKit.dp(ctx, 9);
            card.addView(aTv, alp);

            LinearLayout tagsRow = new LinearLayout(ctx);
            tagsRow.setOrientation(LinearLayout.HORIZONTAL);
            Set<String> tags = new LinkedHashSet<>();
            tags.add(sf.item.cat);
            for (int k = 0; k < Math.min(3, sf.item.kw.size()); k++) tags.add(sf.item.kw.get(k));
            int ti = 0;
            for (String tg : tags) {
                TextView t = UiKit.text(ctx, tg, 11f, ti == 0 ? Models.PRIMARY : Models.INK_3, ti == 0);
                t.setBackground(UiKit.roundBg(ctx, ti == 0 ? Models.PRIMARY_L : Models.MUTED, 0, 0, 9f));
                t.setPadding(UiKit.dp(ctx, 9), UiKit.dp(ctx, 2), UiKit.dp(ctx, 9), UiKit.dp(ctx, 2));
                LayoutParams tlp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
                if (ti++ > 0) tlp.leftMargin = UiKit.dp(ctx, 6);
                tagsRow.addView(t, tlp);
            }
            card.addView(tagsRow);

            LayoutParams clp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            if (i > 0) clp.topMargin = UiKit.dp(ctx, 10);
            resultListBox.addView(card, clp);
        }
    }

    private void addBackButton(Context ctx) {
        TextView back = UiKit.text(ctx, "← 返回分类", 12.5f, Models.GREEN, true);
        back.setClickable(true);
        back.setOnClickListener(v -> showDefault());
        LayoutParams blp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        blp.rightMargin = UiKit.dp(ctx, 12);
        resultMetaBox.addView(back, blp);
    }

    private CharSequence highlight(String src, List<String> terms) {
        SpannableStringBuilder ssb = new SpannableStringBuilder(src);
        if (terms == null) return ssb;
        for (String t : terms) {
            if (t == null || t.isEmpty()) continue;
            int idx = 0;
            while ((idx = src.indexOf(t, idx)) >= 0) {
                ssb.setSpan(new BackgroundColorSpan(Models.MARK_BG), idx, idx + t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ssb.setSpan(new ForegroundColorSpan(Models.MARK_FG), idx, idx + t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                idx += t.length();
            }
        }
        return ssb;
    }

    private static class ScoredFaq {
        final FaqItem item;
        final Double score;
        final List<String> hits;
        ScoredFaq(FaqItem item, Double score, List<String> hits) {
            this.item = item;
            this.score = score;
            this.hits = hits;
        }
    }
}
