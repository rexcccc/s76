package com.jurassicpay;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Lightweight Jurassic Park amber toast notifications.
 */
public final class Notices {
    private static final long DURATION_MS = 3500L;
    private static final List<Note> NOTES = new ArrayList<>();

    private record Note(String text, int accentColor, long createdMs) {}

    private Notices() {}

    public static void push(String text, int accentColor) {
        NOTES.add(0, new Note(text, accentColor, System.currentTimeMillis()));
        if (NOTES.size() > 4) NOTES.remove(NOTES.size() - 1);
    }

    public static List<NoteView> active() {
        long now = System.currentTimeMillis();
        List<NoteView> out = new ArrayList<>();
        Iterator<Note> it = NOTES.iterator();
        while (it.hasNext()) {
            Note n = it.next();
            long age = now - n.createdMs();
            if (age > DURATION_MS) {
                it.remove();
            } else {
                float alpha = age > DURATION_MS - 500 ? (DURATION_MS - age) / 500f : 1f;
                out.add(new NoteView(n.text(), n.accentColor(), alpha));
            }
        }
        return out;
    }

    public record NoteView(String text, int accentColor, float alpha) {}
}
