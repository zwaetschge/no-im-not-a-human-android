package ch.plum.noimnotahuman;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.ViewGroup;
import android.widget.RelativeLayout;

import org.libsdl.app.SDLActivity;

/**
 * Runs the recompiled game: SDL3 hosts the window, input and audio; libmain.so is the game
 * (Win64 runtime, lifted NoImNotAHuman.exe/UnityPlayer/GameAssembly/baselib/lib_burst_generated,
 * Direct3D 11 via DXVK).
 */
public class GameActivity extends SDLActivity {
    /** Longest side of the render surface unless the player asked for full resolution. */
    static final int RENDER_MAX = 1280;

    @Override protected String[] getLibraries() {
        return new String[] { "SDL3", "main" };
    }

    @Override protected String[] getArguments() {
        return new String[] { Launcher.gameDir(this).getAbsolutePath(), Launcher.userDir(this).getAbsolutePath() };
    }

    /** On-screen pad state for XInput pad 0 (PadView); implemented in android_main.c. */
    static native void nativeSetPad(int buttons, int lt, int rt, int lx, int ly, int rx, int ry);
    /** A click at a relative position of the game surface. */
    static native void nativeTap(float x, float y);
    static native void nativeLook(float dx, float dy);       // relative mouse motion, fractions of the view
    static native boolean nativeCursorShown();

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (mSurface == null) return;
        if (mLayout != null)
            mLayout.addView(new PadView(this), new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        SharedPreferences prefs = getSharedPreferences(Launcher.PREFS, MODE_PRIVATE);
        VulkanDriverManager.Config vkCfg = VulkanDriverManager.load(this, Launcher.PREFS);
        nativeSetenv("NINAH_VK_DRIVER", vkCfg.mode);
        nativeSetenv("NINAH_VK_DRIVER_DIR", vkCfg.dir);
        nativeSetenv("NINAH_VK_DRIVER_LIB", vkCfg.lib);
        nativeSetenv("NINAH_VK_DRIVER_NAME", vkCfg.name);
        nativeSetenv("NINAH_VK_TEMP_DIR", VulkanDriverManager.tempDir(this).getAbsolutePath());
        if (prefs.getBoolean(Launcher.PREF_FULL_RES, false)) return;
        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        int w = Math.max(dm.widthPixels, dm.heightPixels), h = Math.min(dm.widthPixels, dm.heightPixels);
        if (w <= RENDER_MAX) return;
        // Both sides a multiple of 16: with an odd height the compositor can corrupt scaled swap chains.
        int sw = RENDER_MAX, sh = Math.round((float) h * RENDER_MAX / w / 16f) * 16;
        Log.i("NoImNotAHuman", "render surface " + sw + "x" + sh + " (display " + w + "x" + h + ")");
        mSurface.setLayoutParams(new RelativeLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        mSurface.getHolder().setFixedSize(sw, sh);
        nativeSetenv("W64_RENDER_SIZE", sw + "x" + sh);
    }
}
