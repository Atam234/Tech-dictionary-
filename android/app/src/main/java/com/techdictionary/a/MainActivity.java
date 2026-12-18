package com.techdictionary.a;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Flashcard game: 80 Software Engineering terms (letter A) sa Tagalog, may larawan bawat card. */
public class MainActivity extends Activity {

    // Kulay
    static final int BG = 0xFF0A2540, DEEP = 0xFF071A2E, PANEL = 0xFF12345A, SKY = 0xFF8FD3FF,
            PINK = 0xFFFF5C8A, WHITE = 0xFFFFFFFF, MUTE = 0xFFB9D3EA, OK = 0xFF5FE0A8,
            GOOD = 0xFF1E5A45, BAD = 0xFF5A2236;

    static class Card {
        String id, t, d, h, k, c, fit, src, l;
        List<String> p = new ArrayList<>();
    }

    final List<Card> cards = new ArrayList<>();
    final Map<String, Card> byId = new HashMap<>();
    final Set<String> known = new HashSet<>();
    final List<String> order = new ArrayList<>();
    final Random rnd = new Random();
    SharedPreferences prefs;
    String letter = "A";
    final String[] LETTERS = {"A", "B", "Lahat"};
    final Button[] letterBtns = new Button[3];
    int idx = 0, mode = 0, best = 0, score = 0, streak = 0, qtype = 0;
    boolean rev = false, only = false, flipped = false, flipping = false;

    final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    final ExecutorService pool = Executors.newFixedThreadPool(2);
    final Handler ui = new Handler(Looper.getMainLooper());

    // Views
    LinearLayout root;
    FrameLayout content;
    final Button[] tabs = new Button[3];
    View vCards, vQuiz, vList;
    FrameLayout cardFrame;
    LinearLayout front;
    ScrollView back;
    TextView counter, knownTxt;
    ProgressBar progress;
    Button btnRev, btnOnly;
    // quiz
    Card qAns;
    List<Card> qOpts = new ArrayList<>();
    boolean qDone;
    ImageView qImg;
    TextView qText, qFb, qScore, qStreak, qBest;
    final Button[] qBtns = new Button[4];
    // list
    GridView grid;
    EditText search;
    final List<Card> filtered = new ArrayList<>();
    BaseAdapter gridAdapter;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        loadCards();
        prefs = getSharedPreferences("progress", MODE_PRIVATE);
        loadProgress();

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            v.setPadding(ins.getSystemWindowInsetLeft(), ins.getSystemWindowInsetTop(),
                    ins.getSystemWindowInsetRight(), ins.getSystemWindowInsetBottom());
            return ins.consumeSystemWindowInsets();
        });

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(16), dp(12), dp(16), dp(6));
        SpannableStringBuilder title = new SpannableStringBuilder("Software Engineering Dictionary");
        title.setSpan(new ForegroundColorSpan(SKY), 21, 31, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        title.setSpan(new StyleSpan(Typeface.BOLD), 21, 31, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView h1 = text(title, 26, WHITE);
        h1.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        header.addView(h1);
        LinearLayout tabRow = new LinearLayout(this);
        tabRow.setBackground(round(DEEP, 14));
        tabRow.setPadding(dp(4), dp(4), dp(4), dp(4));
        String[] names = {"Flashcards", "Quiz", "Lahat"};
        for (int i = 0; i < 3; i++) {
            final int m = i;
            tabs[i] = button(names[i], DEEP, WHITE);
            tabs[i].setOnClickListener(v -> setMode(m));
            tabRow.addView(tabs[i], new LinearLayout.LayoutParams(0, dp(44), 1));
        }
        LinearLayout.LayoutParams trp = new LinearLayout.LayoutParams(-1, -2);
        trp.topMargin = dp(8);
        header.addView(tabRow, trp);
        LinearLayout lrow = new LinearLayout(this);
        lrow.setGravity(Gravity.CENTER_VERTICAL);
        lrow.addView(text("Letra:", 14, MUTE), gap(-2, -2));
        for (int i = 0; i < LETTERS.length; i++) {
            final String L = LETTERS[i];
            letterBtns[i] = button(L, PANEL, WHITE);
            letterBtns[i].setOnClickListener(v -> setLetter(L));
            lrow.addView(letterBtns[i], gap(i == 2 ? dp(84) : dp(52), dp(40)));
        }
        header.addView(lrow, margins(-1, -2, 0, dp(8), 0, 0));
        root.addView(header);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        vCards = buildCards();
        vQuiz = buildQuiz();
        vList = buildList();
        content.addView(vCards);
        content.addView(vQuiz);
        content.addView(vList);

        setContentView(root);
        mode = prefs.getInt("mode", 0);
        setLetter(letter);
    }

    // ---------- data ----------
    void loadCards() {
        try {
            InputStream in = getAssets().open("cards.json");
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bo.write(buf, 0, n);
            in.close();
            JSONArray arr = new JSONArray(bo.toString("UTF-8"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                Card c = new Card();
                c.id = o.getString("id"); c.t = o.getString("t"); c.d = o.getString("d");
                c.h = o.getString("h"); c.k = o.getString("k"); c.c = o.getString("c");
                c.fit = o.optString("fit", "cover"); c.src = o.optString("src", ""); c.l = o.optString("l", "A");
                JSONArray p = o.getJSONArray("p");
                for (int j = 0; j < p.length(); j++) c.p.add(p.getString(j));
                cards.add(c);
                byId.put(c.id, c);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    void loadProgress() {
        String k = prefs.getString("known", "");
        for (String s : k.split(",")) if (byId.containsKey(s)) known.add(s);
        String o = prefs.getString("order", "");
        for (String s : o.split(",")) if (byId.containsKey(s) && !order.contains(s)) order.add(s);
        for (Card c : cards) if (!order.contains(c.id)) order.add(c.id);
        idx = prefs.getInt("idx", 0);
        rev = prefs.getBoolean("rev", false);
        only = prefs.getBoolean("only", false);
        best = prefs.getInt("best", 0);
        qtype = prefs.getInt("qtype", 0);
        letter = prefs.getString("letter", "A");
    }

    void save() {
        prefs.edit().putString("known", join(known)).putString("order", join(order))
                .putInt("idx", idx).putBoolean("rev", rev).putBoolean("only", only)
                .putInt("best", best).putInt("qtype", qtype).putInt("mode", mode).putString("letter", letter).apply();
    }

    static String join(Iterable<String> it) {
        StringBuilder sb = new StringBuilder();
        for (String s : it) { if (sb.length() > 0) sb.append(','); sb.append(s); }
        return sb.toString();
    }

    boolean inLetter(Card c) { return "Lahat".equals(letter) || letter.equals(c.l); }

    List<Card> letterCards() {
        List<Card> r = new ArrayList<>();
        for (Card c : cards) if (inLetter(c)) r.add(c);
        return r;
    }

    List<String> deck() {
        List<String> d = new ArrayList<>();
        for (String id : order) if (inLetter(byId.get(id)) && (!only || !known.contains(id))) d.add(id);
        return d;
    }

    void setLetter(String L) {
        if (!L.equals(letter)) { letter = L; idx = 0; qAns = null; }
        for (int i = 0; i < LETTERS.length; i++) {
            boolean on = LETTERS[i].equals(letter);
            letterBtns[i].setBackground(round(on ? PINK : PANEL, 12));
            letterBtns[i].setTypeface(on ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        }
        setMode(mode);
    }

    // ---------- flashcards ----------
    View buildCards() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16), dp(4), dp(16), dp(8));

        HorizontalScrollView hs = new HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        Button sh = button("Shuffle", PANEL, WHITE);
        sh.setOnClickListener(x -> { Collections.shuffle(order, rnd); idx = 0; drawCard(); });
        btnRev = button("Baliktad", PANEL, WHITE);
        btnRev.setOnClickListener(x -> { rev = !rev; drawCard(); });
        btnOnly = button("Hindi pa alam lang", PANEL, WHITE);
        btnOnly.setOnClickListener(x -> { only = !only; idx = 0; drawCard(); });
        Button reset = button("Reset", PANEL, WHITE);
        reset.setOnClickListener(x -> {
            known.clear(); order.clear();
            for (Card c : cards) order.add(c.id);
            idx = 0; drawCard();
        });
        for (Button b : new Button[]{sh, btnRev, btnOnly, reset}) bar.addView(b, gap(-2, dp(44)));
        hs.addView(bar);
        v.addView(hs);

        knownTxt = text("", 14, MUTE);
        v.addView(knownTxt, margins(-1, -2, 0, dp(6), 0, dp(4)));
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(cards.size());
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(OK));
        progress.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(DEEP));
        v.addView(progress, margins(-1, dp(8), 0, 0, 0, dp(10)));

        cardFrame = new FrameLayout(this);
        cardFrame.setCameraDistance(12000 * getResources().getDisplayMetrics().density);
        cardFrame.setElevation(dp(6));
        v.addView(cardFrame, new LinearLayout.LayoutParams(-1, 0, 1));
        final GestureDetector gd = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent e) { flip(); return true; }
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null) return false;
                float dx = b.getX() - a.getX();
                if (Math.abs(dx) > dp(60) && Math.abs(vx) > Math.abs(vy)) { go(dx < 0 ? 1 : -1); return true; }
                return false;
            }
        });
        cardFrame.setOnTouchListener((x, e) -> gd.onTouchEvent(e));

        LinearLayout row1 = new LinearLayout(this);
        Button again = button("Ulitin pa", BAD, WHITE);
        again.setOnClickListener(x -> mark(false));
        Button know = button("Alam ko na ✓", GOOD, WHITE);
        know.setOnClickListener(x -> mark(true));
        row1.addView(again, weight(1));
        row1.addView(know, weight(1));
        v.addView(row1, margins(-1, -2, 0, dp(10), 0, 0));

        LinearLayout row2 = new LinearLayout(this);
        Button prev = button("←", PANEL, WHITE);
        prev.setOnClickListener(x -> go(-1));
        Button fl = button("Baliktarin", SKY, BG);
        fl.setTypeface(Typeface.DEFAULT_BOLD);
        fl.setOnClickListener(x -> flip());
        Button next = button("→", PANEL, WHITE);
        next.setOnClickListener(x -> go(1));
        row2.addView(prev, new LinearLayout.LayoutParams(dp(64), dp(48)));
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(0, dp(48), 1);
        fp.leftMargin = dp(8); fp.rightMargin = dp(8);
        row2.addView(fl, fp);
        row2.addView(next, new LinearLayout.LayoutParams(dp(64), dp(48)));
        v.addView(row2, margins(-1, -2, 0, dp(8), 0, 0));

        counter = text("", 14, MUTE);
        counter.setGravity(Gravity.CENTER);
        v.addView(counter, margins(-1, -2, 0, dp(6), 0, 0));
        return v;
    }

    void drawCard() {
        List<String> d = deck();
        cardFrame.removeAllViews();
        cardFrame.setRotationY(0);
        flipped = false;
        List<Card> lc = letterCards();
        int kn = 0;
        for (Card c : lc) if (known.contains(c.id)) kn++;
        knownTxt.setText((letter.equals("Lahat") ? "Lahat" : "Letter " + letter) + " · Alam na: " + kn + " / " + lc.size() + "  ·  swipe ← →");
        progress.setMax(Math.max(1, lc.size()));
        progress.setProgress(kn);
        toggleStyle(btnRev, rev);
        toggleStyle(btnOnly, only);
        if (d.isEmpty()) {
            LinearLayout done = new LinearLayout(this);
            done.setOrientation(LinearLayout.VERTICAL);
            done.setGravity(Gravity.CENTER);
            done.setPadding(dp(24), dp(24), dp(24), dp(24));
            done.setBackground(round(WHITE, 22));
            TextView t = text("Kabisado mo na lahat! 🎉", 30, BG);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            t.setGravity(Gravity.CENTER);
            done.addView(t);
            TextView s = text("Pindutin ang \"Hindi pa alam lang\" o Reset para umulit.", 16, 0xFF46607A);
            s.setGravity(Gravity.CENTER);
            done.addView(s);
            cardFrame.addView(done);
            counter.setText("");
            save();
            return;
        }
        if (idx >= d.size()) idx = 0;
        if (idx < 0) idx = d.size() - 1;
        Card c = byId.get(d.get(idx));

        // FRONT
        front = new LinearLayout(this);
        front.setOrientation(LinearLayout.VERTICAL);
        front.setClipToOutline(true);
        ImageView img = image(c, 900);
        if (rev) {
            front.setBackground(round(SKY, 22));
            TextView q = text("", 18, BG);
            SpannableStringBuilder sb = new SpannableStringBuilder("Anong term ito?\n\n");
            sb.setSpan(new ForegroundColorSpan(0xFF244B70), 0, 15, 0);
            sb.append(c.d);
            q.setText(sb);
            q.setPadding(dp(20), dp(18), dp(20), dp(12));
            q.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            ScrollView qs = new ScrollView(this);
            qs.addView(q);
            final GestureDetector gq = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
                @Override public boolean onSingleTapUp(MotionEvent e) { flip(); return true; }
            });
            qs.setOnTouchListener((x, e) -> { gq.onTouchEvent(e); return false; });
            front.addView(qs, new LinearLayout.LayoutParams(-1, 0, 1.1f));
            front.addView(img, new LinearLayout.LayoutParams(-1, 0, 1));
        } else {
            front.setBackground(round(WHITE, 22));
            front.addView(img, new LinearLayout.LayoutParams(-1, 0, 1));
            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(20), dp(14), dp(20), dp(16));
            body.setBackgroundColor(WHITE);
            TextView t = text(c.t, 30, BG);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            body.addView(t);
            body.addView(text(c.c + " · i-tap para baliktarin", 14, 0xFF46607A));
            front.addView(body);
        }

        // BACK
        back = new ScrollView(this);
        back.setBackground(roundStroke(DEEP, PANEL, 22));
        back.setClipToOutline(true);
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(20), dp(18), dp(20), dp(20));
        LinearLayout top = new LinearLayout(this);
        LinearLayout tcol = new LinearLayout(this);
        tcol.setOrientation(LinearLayout.VERTICAL);
        TextView bt = text(c.t, 24, SKY);
        bt.setTypeface(Typeface.DEFAULT_BOLD);
        tcol.addView(bt);
        tcol.addView(text(c.d, 16, WHITE), margins(-1, -2, 0, dp(6), 0, 0));
        top.addView(tcol, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView th = image(c, 300);
        th.setClipToOutline(true);
        th.setBackground(round(WHITE, 12));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(dp(88), dp(88));
        tp.leftMargin = dp(12);
        top.addView(th, tp);
        b.addView(top);
        b.addView(label("Paliwanag"));
        for (String s : c.p) b.addView(text("•  " + s, 15, MUTE), margins(-1, -2, 0, dp(3), 0, 0));
        b.addView(label("Halimbawa sa totoong buhay"));
        b.addView(text(c.h, 15, MUTE));
        TextView take = text(c.k, 16, BG);
        take.setTypeface(Typeface.DEFAULT_BOLD);
        take.setBackground(round(SKY, 12));
        take.setPadding(dp(14), dp(12), dp(14), dp(12));
        b.addView(take, margins(-1, -2, 0, dp(14), 0, 0));
        if (c.src.length() > 0) {
            String credit = c.src.startsWith("Iginuhit") ? "Larawan: " + c.src : "Larawan: Wikipedia — " + c.src;
            b.addView(text(credit, 12, MUTE), margins(-1, -2, 0, dp(10), 0, 0));
        }
        back.addView(b);
        back.setVisibility(View.GONE);
        // pinapasa ang tap/swipe sa likod din
        final GestureDetector gd2 = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onSingleTapUp(MotionEvent e) { flip(); return true; }
        });
        back.setOnTouchListener((x, e) -> { gd2.onTouchEvent(e); return false; });

        cardFrame.addView(front, new FrameLayout.LayoutParams(-1, -1));
        cardFrame.addView(back, new FrameLayout.LayoutParams(-1, -1));
        counter.setText("Card " + (idx + 1) + " / " + d.size() + (known.contains(c.id) ? "  ·  alam mo na ito ✓" : ""));
        save();
    }

    void flip() {
        if (flipping || front == null || back == null) return;
        flipping = true;
        ObjectAnimator a = ObjectAnimator.ofFloat(cardFrame, "rotationY", 0f, 90f);
        a.setDuration(160);
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator an) {
                flipped = !flipped;
                front.setVisibility(flipped ? View.GONE : View.VISIBLE);
                back.setVisibility(flipped ? View.VISIBLE : View.GONE);
                if (flipped) back.scrollTo(0, 0);
                ObjectAnimator b = ObjectAnimator.ofFloat(cardFrame, "rotationY", -90f, 0f);
                b.setDuration(160);
                b.addListener(new AnimatorListenerAdapter() {
                    @Override public void onAnimationEnd(Animator x) { flipping = false; }
                });
                b.start();
            }
        });
        a.start();
    }

    void go(int n) {
        idx += n;
        drawCard();
        cardFrame.setTranslationX(n * dp(40));
        cardFrame.setAlpha(0.3f);
        cardFrame.animate().translationX(0).alpha(1).setDuration(180).start();
    }

    void mark(boolean ok) {
        List<String> d = deck();
        if (d.isEmpty()) return;
        String id = d.get(idx);
        if (ok) {
            known.add(id);
            if (!only) idx++;
        } else {
            known.remove(id);
            // ibalik sa deck makalipas ang ~3 card para maulit agad
            order.remove(id);
            int pos = Math.min(order.indexOf(d.get(Math.min(idx + 1, d.size() - 1))) + 3, order.size());
            if (pos < 0) pos = order.size();
            order.add(pos, id);
            if (!only) idx++;
        }
        go(0);
    }

    // ---------- quiz ----------
    View buildQuiz() {
        ScrollView sv = new ScrollView(this);
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16), dp(4), dp(16), dp(16));

        Spinner sp = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_item,
                new String[]{"Larawan + halimbawa → Term", "Definition → Term", "Term → Main takeaway"}) {
            @Override public View getView(int pos, View cv, ViewGroup parent) {
                TextView t = (TextView) super.getView(pos, cv, parent);
                t.setTextColor(WHITE); t.setTextSize(16);
                return t;
            }
        };
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sp.setAdapter(ad);
        sp.setBackground(roundStroke(DEEP, PANEL, 12));
        sp.setPadding(dp(12), 0, dp(12), 0);
        sp.setSelection(qtype);
        sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View view, int pos, long id) {
                if (pos != qtype) { qtype = pos; save(); newQ(); }
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
        v.addView(sp, new LinearLayout.LayoutParams(-1, dp(48)));

        LinearLayout sc = new LinearLayout(this);
        qScore = stat(sc, "Score");
        qStreak = stat(sc, "Streak");
        qBest = stat(sc, "Best streak");
        v.addView(sc, margins(-1, -2, 0, dp(10), 0, dp(10)));

        LinearLayout qc = new LinearLayout(this);
        qc.setOrientation(LinearLayout.VERTICAL);
        qc.setBackground(round(WHITE, 20));
        qc.setClipToOutline(true);
        qImg = new ImageView(this);
        qc.addView(qImg, new LinearLayout.LayoutParams(-1, dp(210)));
        qText = text("", 16, BG);
        qText.setPadding(dp(16), dp(12), dp(16), dp(14));
        qc.addView(qText);
        v.addView(qc);

        for (int i = 0; i < 4; i++) {
            final int k = i;
            qBtns[i] = button("", PANEL, WHITE);
            qBtns[i].setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            qBtns[i].setPadding(dp(16), dp(10), dp(16), dp(10));
            qBtns[i].setTypeface(Typeface.DEFAULT_BOLD);
            qBtns[i].setMinHeight(dp(52));
            qBtns[i].setOnClickListener(x -> answer(k));
            v.addView(qBtns[i], margins(-1, -2, 0, dp(10), 0, 0));
        }
        qFb = text("", 15, MUTE);
        v.addView(qFb, margins(-1, -2, 0, dp(10), 0, 0));

        LinearLayout row = new LinearLayout(this);
        Button nx = button("Susunod na tanong →", SKY, BG);
        nx.setTypeface(Typeface.DEFAULT_BOLD);
        nx.setOnClickListener(x -> newQ());
        Button op = button("Tingnan ang card", PANEL, WHITE);
        op.setOnClickListener(x -> openCard(qAns.id));
        row.addView(nx, weight(1.3f));
        row.addView(op, weight(1));
        v.addView(row, margins(-1, -2, 0, dp(12), 0, 0));
        sv.addView(v);
        return sv;
    }

    TextView stat(LinearLayout parent, String name) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(round(DEEP, 14));
        box.setPadding(dp(14), dp(8), dp(14), dp(8));
        box.addView(text(name, 13, MUTE));
        TextView n = text("0", 26, SKY);
        n.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(n);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.rightMargin = dp(8);
        parent.addView(box, lp);
        return n;
    }

    void newQ() {
        List<Card> pool = new ArrayList<>();
        List<Card> lc = letterCards();
        for (Card c : lc) if (!only || !known.contains(c.id)) pool.add(c);
        if (pool.isEmpty()) pool.addAll(lc);
        qAns = pool.get(rnd.nextInt(pool.size()));
        List<Card> others = new ArrayList<>(lc);
        others.remove(qAns);
        Collections.shuffle(others, rnd);
        qOpts = new ArrayList<>(others.subList(0, 3));
        qOpts.add(qAns);
        Collections.shuffle(qOpts, rnd);
        qDone = false;

        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (qtype == 1) {
            qImg.setVisibility(View.GONE);
            bold(sb, "Definition:\n");
            sb.append(hide(qAns.d, qAns));
        } else {
            qImg.setVisibility(View.VISIBLE);
            setImage(qImg, qAns, 700);
            if (qtype == 0) { bold(sb, "Halimbawa: "); sb.append(hide(qAns.h, qAns)); }
            else { bold(sb, qAns.t); sb.append("\nAlin ang tamang main takeaway?"); }
        }
        qText.setText(sb);
        for (int i = 0; i < 4; i++) {
            Card c = qOpts.get(i);
            qBtns[i].setText((i + 1) + ".  " + (qtype == 2 ? c.k : c.t));
            qBtns[i].setBackground(roundStroke(PANEL, PANEL, 12));
            qBtns[i].setTextSize(qtype == 2 ? 14 : 16);
        }
        qFb.setText("");
        refreshScore();
    }

    static void bold(SpannableStringBuilder sb, String s) {
        int st = sb.length();
        sb.append(s);
        sb.setSpan(new StyleSpan(Typeface.BOLD), st, sb.length(), 0);
    }

    // tinatago ang mismong term sa tanong para hindi halata
    static String hide(String s, Card c) {
        String base = c.t.replaceAll("\\s*\\(.*\\)$", "");
        return base.length() > 2 ? s.replace(base, "_____") : s;
    }

    void answer(int i) {
        if (qDone || qAns == null) return;
        qDone = true;
        boolean ok = qOpts.get(i) == qAns;
        for (int j = 0; j < 4; j++) {
            if (qOpts.get(j) == qAns) qBtns[j].setBackground(roundStroke(GOOD, OK, 12));
            else if (j == i) qBtns[j].setBackground(roundStroke(BAD, PINK, 12));
        }
        if (ok) { score++; streak++; best = Math.max(best, streak); } else streak = 0;
        SpannableStringBuilder sb = new SpannableStringBuilder();
        if (ok) { bold(sb, "Tama! "); sb.append(qAns.k); }
        else { bold(sb, "Mali. "); sb.append("Ang sagot: ").append(qAns.t).append(" — ").append(qAns.k); }
        qFb.setText(sb);
        refreshScore();
        save();
    }

    void refreshScore() {
        qScore.setText(String.valueOf(score));
        qStreak.setText(String.valueOf(streak));
        qBest.setText(String.valueOf(best));
    }

    // ---------- listahan ----------
    View buildList() {
        LinearLayout v = new LinearLayout(this);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setPadding(dp(16), dp(4), dp(16), 0);
        search = new EditText(this);
        search.setHint("Hanapin ang term…");
        search.setHintTextColor(MUTE);
        search.setTextColor(WHITE);
        search.setTextSize(16);
        search.setSingleLine(true);
        search.setBackground(roundStroke(DEEP, PANEL, 12));
        search.setPadding(dp(14), 0, dp(14), 0);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) { filterList(); }
        });
        v.addView(search, new LinearLayout.LayoutParams(-1, dp(48)));

        grid = new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(150));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(10));
        grid.setVerticalSpacing(dp(10));
        grid.setPadding(0, dp(10), 0, dp(10));
        grid.setClipToPadding(false);
        gridAdapter = new BaseAdapter() {
            public int getCount() { return filtered.size(); }
            public Object getItem(int i) { return filtered.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup parent) {
                LinearLayout tile;
                if (cv == null) {
                    tile = new LinearLayout(MainActivity.this);
                    tile.setOrientation(LinearLayout.VERTICAL);
                    tile.setBackground(round(WHITE, 14));
                    tile.setClipToOutline(true);
                    ImageView im = new ImageView(MainActivity.this);
                    tile.addView(im, new LinearLayout.LayoutParams(-1, dp(110)));
                    TextView t = text("", 14, BG);
                    t.setTypeface(Typeface.DEFAULT_BOLD);
                    t.setPadding(dp(10), dp(8), dp(10), dp(10));
                    t.setLines(2);
                    tile.addView(t);
                } else tile = (LinearLayout) cv;
                Card c = filtered.get(i);
                setImage((ImageView) tile.getChildAt(0), c, 260);
                ((TextView) tile.getChildAt(1)).setText(c.t + (known.contains(c.id) ? " ✓" : ""));
                return tile;
            }
        };
        grid.setAdapter(gridAdapter);
        grid.setOnItemClickListener((p, view, i, id) -> openCard(filtered.get(i).id));
        v.addView(grid, new LinearLayout.LayoutParams(-1, 0, 1));
        return v;
    }

    void filterList() {
        String q = search.getText().toString().trim().toLowerCase();
        filtered.clear();
        for (Card c : letterCards()) if (q.isEmpty() || (c.t + " " + c.d).toLowerCase().contains(q)) filtered.add(c);
        gridAdapter.notifyDataSetChanged();
    }

    void openCard(String id) {
        only = false;
        if (!inLetter(byId.get(id))) { letter = byId.get(id).l; }
        idx = deck().indexOf(id);
        setLetter(letter);
        setMode(0);
    }

    void setMode(int m) {
        mode = m;
        vCards.setVisibility(m == 0 ? View.VISIBLE : View.GONE);
        vQuiz.setVisibility(m == 1 ? View.VISIBLE : View.GONE);
        vList.setVisibility(m == 2 ? View.VISIBLE : View.GONE);
        for (int i = 0; i < 3; i++) {
            tabs[i].setBackground(round(i == m ? SKY : DEEP, 11));
            tabs[i].setTextColor(i == m ? BG : WHITE);
        }
        if (m == 0) drawCard();
        if (m == 1 && qAns == null) newQ();
        if (m == 2) filterList();
        save();
    }

    @Override
    public void onBackPressed() {
        if (mode != 0) setMode(0);
        else super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }

    // ---------- mga larawan ----------
    ImageView image(Card c, int w) {
        ImageView im = new ImageView(this);
        setImage(im, c, w);
        return im;
    }

    void setImage(final ImageView im, final Card c, final int w) {
        boolean contain = "contain".equals(c.fit);
        im.setScaleType(contain ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);
        im.setBackgroundColor(contain ? WHITE : 0xFFE9F4FC);
        im.setContentDescription(c.c);
        final String key = c.id + "@" + w;
        im.setTag(key);
        Bitmap b = cache.get(key);
        if (b != null) { im.setImageBitmap(b); return; }
        im.setImageDrawable(null);
        pool.execute(() -> {
            Bitmap bm = decode(c.id, w);
            if (bm != null) cache.put(key, bm);
            ui.post(() -> { if (key.equals(im.getTag())) im.setImageBitmap(bm); });
        });
    }

    Bitmap decode(String id, int w) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            InputStream in = getAssets().open("img/" + id + ".jpg");
            BitmapFactory.decodeStream(in, null, o);
            in.close();
            int s = 1;
            while (o.outWidth / (s * 2) >= w) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            in = getAssets().open("img/" + id + ".jpg");
            Bitmap b = BitmapFactory.decodeStream(in, null, o2);
            in.close();
            return b;
        } catch (Exception e) {
            return null;
        }
    }

    // ---------- helpers ----------
    int dp(float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics());
    }

    TextView text(CharSequence s, float sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    TextView label(String s) {
        TextView t = text(s, 14, PINK);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(14), 0, dp(4));
        return t;
    }

    Button button(String s, int bg, int fg) {
        Button b = new Button(this);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(fg);
        b.setBackground(round(bg, 12));
        b.setStateListAnimator(null);
        b.setPadding(dp(14), 0, dp(14), 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        return b;
    }

    void toggleStyle(Button b, boolean on) {
        b.setBackground(round(on ? PINK : PANEL, 12));
    }

    GradientDrawable round(int color, int r) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(r));
        return g;
    }

    GradientDrawable roundStroke(int color, int stroke, int r) {
        GradientDrawable g = round(color, r);
        g.setStroke(dp(2), stroke);
        return g;
    }

    LinearLayout.LayoutParams gap(int w, int h) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.rightMargin = dp(8);
        return lp;
    }

    LinearLayout.LayoutParams weight(float w) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), w);
        lp.leftMargin = dp(4);
        lp.rightMargin = dp(4);
        return lp;
    }

    LinearLayout.LayoutParams margins(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
        lp.setMargins(l, t, r, b);
        return lp;
    }
}
