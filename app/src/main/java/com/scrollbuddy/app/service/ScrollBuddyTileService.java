package com.scrollbuddy.app.service;

import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import com.scrollbuddy.app.utils.PrefsHelper;

/**
 * Quick Settings tile allowing 1-tap toggle of SCROLLBUDDY's Focus Shield
 * directly from the Android notification shade.
 */
public class ScrollBuddyTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        PrefsHelper prefs = new PrefsHelper(this);
        boolean nextState = !prefs.isManualFocusModeActive();
        prefs.setManualFocusModeActive(nextState);
        if (nextState) {
            prefs.setLimitShieldSnoozeUntil(0L);
        } else {
            FloatingOverlayService.hideLimitShield(this);
        }
        updateTileState();
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        PrefsHelper prefs = new PrefsHelper(this);
        boolean active = prefs.isManualFocusModeActive();
        tile.setState(active ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setLabel(active ? "Focus Shield ON" : "Focus Shield");
        tile.updateTile();
    }
}
