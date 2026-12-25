package com.scrollbuddy.app;

import android.app.Application;

import com.scrollbuddy.app.utils.AppearanceManager;

public final class ScrollBuddyApplication extends Application {
    @Override public void onCreate() {
        super.onCreate();
        AppearanceManager.applySavedMode(this);
    }
}
