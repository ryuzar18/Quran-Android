package com.ishar.quran;

import android.app.Activity;
import android.app.Presentation;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

/** Sends reading content only to Android presentation displays; phone UI stays local. */
final class ExternalDisplayController implements DisplayManager.DisplayListener {
    private static final long RESHOW_DELAY_MS = 800;

    interface ContentProvider {
        boolean shouldShowOnExternalDisplay();
        View createReadingContent(Context presentationContext);
    }

    private final Activity activity;
    private final ContentProvider contentProvider;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable reshow = this::refresh;
    private DisplayManager displayManager;
    private ReadingPresentation presentation;
    private boolean listening;

    ExternalDisplayController(Activity activity, ContentProvider contentProvider) {
        this.activity = activity;
        this.contentProvider = contentProvider;
        Object service = activity.getSystemService(Context.DISPLAY_SERVICE);
        if (service instanceof DisplayManager) displayManager = (DisplayManager) service;
    }

    void start() {
        if (displayManager != null && !listening) {
            displayManager.registerDisplayListener(this, mainHandler);
            listening = true;
        }
        refresh();
    }

    /** Re-renders the TV page; a no-op until {@link #start()} has been called. */
    void refreshReadingContent() {
        if (!listening) return;
        if (!contentProvider.shouldShowOnExternalDisplay()) {
            dismissPresentation();
            return;
        }
        if (presentation != null && presentation.isShowing()) {
            presentation.renderReadingContent();
        } else {
            refresh();
        }
    }

    private void refresh() {
        // Never (re)create the TV window while the activity is stopped or going away.
        if (!listening || !contentProvider.shouldShowOnExternalDisplay() || displayManager == null
                || activity.isFinishing() || activity.isDestroyed()) {
            dismissPresentation();
            return;
        }

        Display selected = null;
        for (Display display : displayManager.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) {
            if (display != null && display.isValid()) {
                selected = display;
                break;
            }
        }
        if (selected == null) {
            dismissPresentation();
            return;
        }
        if (presentation != null && presentation.isShowing()
                && presentation.getDisplay().getDisplayId() == selected.getDisplayId()) {
            presentation.renderReadingContent();
            return;
        }

        dismissPresentation();
        ReadingPresentation next = new ReadingPresentation(activity, selected, contentProvider,
                () -> mainHandler.postDelayed(reshow, RESHOW_DELAY_MS));
        try {
            next.show();
            presentation = next;
        } catch (WindowManager.InvalidDisplayException | WindowManager.BadTokenException
                 | SecurityException error) {
            next.setOnDismissListener(null);
            presentation = null;
        }
    }

    private void dismissPresentation() {
        ReadingPresentation old = presentation;
        presentation = null;
        if (old != null) {
            old.setOnDismissListener(null);
            if (old.isShowing()) old.dismiss();
        }
    }

    void stop() {
        listening = false;
        mainHandler.removeCallbacks(reshow);
        if (displayManager != null) displayManager.unregisterDisplayListener(this);
        dismissPresentation();
    }

    @Override public void onDisplayAdded(int displayId) { refresh(); }
    @Override public void onDisplayChanged(int displayId) { refresh(); }
    @Override public void onDisplayRemoved(int displayId) { refresh(); }

    private static final class ReadingPresentation extends Presentation {
        private final ContentProvider contentProvider;

        ReadingPresentation(Activity activity, Display display, ContentProvider contentProvider,
                            Runnable dismissed) {
            super(activity, display);
            this.contentProvider = contentProvider;
            setOnDismissListener(dialog -> dismissed.run());
        }

        @Override protected void onCreate(Bundle state) {
            super.onCreate(state);
            Window window = getWindow();
            if (window != null) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                hideSystemBars(window);
                window.setBackgroundDrawableResource(android.R.color.black);
            }
            setContentView(contentProvider.createReadingContent(getContext()));
        }

        @SuppressWarnings("deprecation")
        private static void hideSystemBars(Window window) {
            window.getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }

        void renderReadingContent() {
            setContentView(contentProvider.createReadingContent(getContext()));
        }
    }
}
