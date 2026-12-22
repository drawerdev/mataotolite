package io.github.drawerdev.musicplayer.lite.compat;

import android.annotation.TargetApi;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

/** Screen reader actions for the mini player: a named click and "previous track". */
@TargetApi(21)
public final class Api21PlayerActions {

    private Api21PlayerActions() {
    }

    public static void apply(View band, final int previousActionId, final CharSequence openLabel,
            final CharSequence previousLabel, final Runnable previous) {
        band.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        AccessibilityNodeInfo.ACTION_CLICK, openLabel));
                info.addAction(new AccessibilityNodeInfo.AccessibilityAction(
                        previousActionId, previousLabel));
            }

            @Override
            public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == previousActionId) {
                    previous.run();
                    return true;
                }
                return super.performAccessibilityAction(host, action, args);
            }
        });
    }
}
