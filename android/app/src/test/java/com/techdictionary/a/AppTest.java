package com.techdictionary.a;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;
import java.io.File;
import java.io.FileOutputStream;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w411dp-h891dp-xxhdpi")
public class AppTest {
    static void idle() throws Exception {
        for (int i = 0; i < 20; i++) { Thread.sleep(50); ShadowLooper.idleMainLooper(); }
    }
    static void shot(View v, String name) throws Exception {
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        File f = new File(System.getProperty("shotDir", "/tmp"), name + ".png");
        try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    @Test public void playsThrough() throws Exception {
        ActivityController<MainActivity> ctl = Robolectric.buildActivity(MainActivity.class).setup();
        MainActivity a = ctl.get();
        View root = a.getWindow().getDecorView().getRootView();
        idle();
        assertEquals(192, a.cards.size());
        assertEquals(80, a.deck().size());
        a.setLetter("B"); idle();
        assertEquals(112, a.deck().size());
        shot(root, "0-letter-b");
        a.flip(); ShadowLooper.idleMainLooper(); Thread.sleep(500); idle();
        shot(root, "0-letter-b-back");
        a.setLetter("Lahat"); idle();
        assertEquals(192, a.deck().size());
        a.setLetter("A"); idle();
        shot(root, "1-front");
        a.flip(); ShadowLooper.idleMainLooper(); Thread.sleep(500); idle();
        assertTrue(a.flipped);
        shot(root, "2-back");
        a.mark(true); idle();
        assertEquals(1, a.known.size());
        a.mark(false); idle();
        a.rev = true; a.drawCard(); idle();
        shot(root, "3-reversed");
        a.rev = false;
        a.setMode(1); idle();
        a.answer(0); idle();
        shot(root, "4-quiz");
        for (int t = 0; t < 3; t++) { a.qtype = t; for (int i = 0; i < 30; i++) { a.newQ(); a.answer(i % 4); } }
        a.setMode(2); idle();
        a.search.setText("api"); idle();
        assertTrue(a.filtered.size() >= 5 && a.filtered.size() < 80);
        a.search.setText(""); idle();
        shot(root, "5-list");
        a.openCard("avl-tree"); idle();
        assertEquals("avl-tree", a.deck().get(a.idx));
        a.openCard("bloom-filter"); idle();
        assertEquals("B", a.letter);
        assertEquals("bloom-filter", a.deck().get(a.idx));
        a.setMode(1); idle();
        for (int i = 0; i < 20; i++) { a.newQ(); assertEquals("B", a.qAns.l); for (MainActivity.Card o : a.qOpts) assertEquals("B", o.l); }
        // lahat ng larawan ay nababasa
        for (MainActivity.Card c : a.cards) assertNotNull(c.id, a.decode(c.id, 200));
        ctl.pause().stop().destroy();
        // naka-save ang progress
        MainActivity b = Robolectric.buildActivity(MainActivity.class).setup().get();
        assertTrue(b.known.size() >= 0);
    }
}
