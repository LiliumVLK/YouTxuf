package eus.garbi;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;

/** Búsqueda por voz a pantalla completa, como en la app oficial: «Escuchando…» y el micrófono rojo que late con tu voz. */
final class VoiceScreen {
    interface Result { void on(String text); }

    private final MainActivity act;
    private final ViewGroup root;
    private final float d;
    private FrameLayout view;
    private SpeechRecognizer sr;
    private TextView say;
    private View halo;
    private ImageView mic;
    private boolean listening;
    private Result result;

    VoiceScreen(MainActivity a, ViewGroup root) {
        this.act = a; this.root = root;
        d = a.getResources().getDisplayMetrics().density;
    }

    private int dp(float v) { return Math.round(v * d); }

    static boolean available(MainActivity a) {
        try { return SpeechRecognizer.isRecognitionAvailable(a); } catch (Exception e) { return false; }
    }

    boolean isOpen() { return view != null; }

    void show(Result r) {
        if (view != null) return;
        result = r;
        view = new FrameLayout(act);
        view.setBackgroundColor(Th.c(0xFF0F0F0F));
        view.setElevation(dp(60));
        view.setClickable(true);
        ImageView close = new ImageView(act);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(Th.c(0xFFF1F1F1));
        close.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable cm = new GradientDrawable(); cm.setShape(GradientDrawable.OVAL); cm.setColor(Th.c(0xFFFFFFFF));
        close.setBackground(new RippleDrawable(ColorStateList.valueOf(Th.c(0x33FFFFFF)), null, cm));
        close.setOnClickListener(v -> close());
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.START);
        cl.topMargin = dp(36); cl.leftMargin = dp(8);
        view.addView(close, cl);
        say = new TextView(act);
        say.setTextColor(Th.c(0xFFF1F1F1));
        say.setTextSize(24);
        say.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        say.setText(I18n.t("Escuchando…"));
        FrameLayout.LayoutParams sl = new FrameLayout.LayoutParams(-1, -2, Gravity.TOP);
        sl.topMargin = dp(120); sl.leftMargin = dp(24); sl.rightMargin = dp(24);
        view.addView(say, sl);
        halo = new View(act);
        GradientDrawable hg = new GradientDrawable(); hg.setShape(GradientDrawable.OVAL); hg.setColor(Th.c(0x22FFFFFF));
        halo.setBackground(hg);
        FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(dp(120), dp(120), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        hl.bottomMargin = dp(110);
        view.addView(halo, hl);
        mic = new ImageView(act);
        mic.setImageResource(R.drawable.ic_mic);
        mic.setColorFilter(Th.c(0xFFFFFFFF));
        mic.setPadding(dp(22), dp(22), dp(22), dp(22));
        GradientDrawable mg = new GradientDrawable(); mg.setShape(GradientDrawable.OVAL); mg.setColor(Th.c(0xFFE52521));
        mic.setBackground(mg);
        mic.setElevation(dp(4));
        FrameLayout.LayoutParams ml = new FrameLayout.LayoutParams(dp(76), dp(76), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        ml.bottomMargin = dp(132);
        view.addView(mic, ml);
        mic.setOnClickListener(v -> { if (listening) stop(); else start(); });
        root.addView(view, new FrameLayout.LayoutParams(-1, -1));
        view.setAlpha(0f);
        view.animate().alpha(1f).setDuration(160).start();
        start();
    }

    private void start() {
        try {
            if (sr == null) {
                sr = SpeechRecognizer.createSpeechRecognizer(act);
                sr.setRecognitionListener(listener);
            }
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, App.prefs.getString("voiceLang", "es-ES"))
                    .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1);
            sr.startListening(i);
            listening = true;
            say.setText(I18n.t("Escuchando…"));
            mic.setColorFilter(Th.c(0xFFFFFFFF));
            ((GradientDrawable) mic.getBackground()).setColor(Th.c(0xFFE52521));
        } catch (Exception e) {
            say.setText(I18n.t("No se ha podido usar el micrófono"));
        }
    }

    private void stop() {
        listening = false;
        try { if (sr != null) sr.stopListening(); } catch (Exception ignored) { }
        idle();
    }

    private void idle() {
        if (mic == null) return;
        ((GradientDrawable) mic.getBackground()).setColor(Th.c(0xFF3F3F3F));
        halo.animate().scaleX(1f).scaleY(1f).setDuration(200).start();
    }

    private final RecognitionListener listener = new RecognitionListener() {
        @Override public void onReadyForSpeech(Bundle b) { }
        @Override public void onBeginningOfSpeech() { }
        @Override public void onRmsChanged(float rms) {
            if (halo == null) return;
            float s = 1f + Math.max(0f, Math.min(1f, (rms + 2f) / 12f)) * 0.55f;
            halo.animate().scaleX(s).scaleY(s).setDuration(90).start();
        }
        @Override public void onBufferReceived(byte[] b) { }
        @Override public void onEndOfSpeech() { listening = false; idle(); }
        @Override public void onError(int error) {
            listening = false;
            idle();
            if (say == null) return;
            say.setText(error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                    ? I18n.t("No te he entendido. Toca el micrófono para volver a intentarlo.") : I18n.t("No se ha podido escuchar. Toca el micrófono para volver a intentarlo."));
        }
        @Override public void onResults(Bundle b) {
            ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            String t = r != null && !r.isEmpty() ? r.get(0) : "";
            if (t.isEmpty()) { onError(SpeechRecognizer.ERROR_NO_MATCH); return; }
            if (say != null) say.setText(t);
            Result cb = result;
            view.postDelayed(() -> { close(); if (cb != null) cb.on(t); }, 350);
        }
        @Override public void onPartialResults(Bundle b) {
            ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
            if (r != null && !r.isEmpty() && !r.get(0).isEmpty() && say != null) say.setText(r.get(0));
        }
        @Override public void onEvent(int t, Bundle b) { }
    };

    boolean close() {
        if (view == null) return false;
        try { if (sr != null) { sr.cancel(); sr.destroy(); } } catch (Exception ignored) { }
        sr = null;
        listening = false;
        final FrameLayout v = view;
        view = null; say = null; halo = null; mic = null;
        v.animate().alpha(0f).setDuration(150).withEndAction(() -> root.removeView(v)).start();
        return true;
    }
}
