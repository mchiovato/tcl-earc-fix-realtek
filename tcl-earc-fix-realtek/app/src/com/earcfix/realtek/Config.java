package com.earcfix.realtek;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import java.util.Locale;

/** User settings and the parameter string sent to the TV audio HAL. */
final class Config {
    private Config() {}

    /**
     * Short Audio Descriptors (CTA-861) announced by a Sonos Arc / Arc Ultra over eARC,
     * as signed bytes, without the LPCM entry:
     *   67 7E 03 = Dolby MAT (Atmos / TrueHD)
     *   57 07 03 = Dolby Digital Plus (incl. Atmos/JOC)
     *   15 07 50 = Dolby Digital (AC-3)
     *   3D 04 C0 = DTS
     */
    static final String SAD_MAT = "103 126 3";
    static final String SAD_OTHERS = "87 7 3 21 7 80 61 4 -64";
    /** LPCM 8ch, 32/44.1/48 kHz, as the soundbar really announces it (TV keeps PCM in stereo). */
    static final String LPCM_SOUNDBAR = "15 7 7";
    /**
     * LPCM 8ch, 32-192 kHz. libthal_audio.so only enables multichannel PCM
     * (RHAL_AUDIO_EARC_MultiPCMOut) when it finds exactly 0F 7F 07. Finding of
     * karmishin/tcl-earc-multipcm, confirmed on a TCL 98P8L (G15).
     */
    static final String LPCM_MULTI = "15 127 7";

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("cfg", Context.MODE_PRIVATE); }
    static int port(Context c) { return prefs(c).getInt("port", 1); }
    static boolean lpcmMulti(Context c) { return prefs(c).getBoolean("lpcm", true); }
    static boolean mat(Context c) { return prefs(c).getBoolean("mat", true); }
    static boolean enabled(Context c) { return prefs(c).getBoolean("enabled", true); }
    static void setMat(Context c, boolean b) { prefs(c).edit().putBoolean("mat", b).apply(); }
    static void setEnabled(Context c, boolean b) { prefs(c).edit().putBoolean("enabled", b).apply(); }
    static void setPort(Context c, int p) { prefs(c).edit().putInt("port", p).apply(); }
    static void setLpcmMulti(Context c, boolean b) { prefs(c).edit().putBoolean("lpcm", b).apply(); }

    /** MAT (optional) + DD+/AC-3/DTS + LPCM (8ch 48k, or 0F 7F 07 when multichannel is on). */
    /** App language: "pt-BR" or "en". Defaults to Portuguese if the TV is in Portuguese, else English. */
    static String lang(Context c) {
        String def = Locale.getDefault().getLanguage().equals("pt") ? "pt-BR" : "en";
        return prefs(c).getString("lang", def);
    }
    static void toggleLang(Context c) { prefs(c).edit().putString("lang", lang(c).equals("en") ? "pt-BR" : "en").apply(); }
    static Context localized(Context c) {
        Configuration cfg = new Configuration(c.getResources().getConfiguration());
        cfg.setLocale(Locale.forLanguageTag(lang(c)));
        return c.createConfigurationContext(cfg);
    }

    static String sadList(Context c) {
        return (mat(c) ? SAD_MAT + " " : "") + SAD_OTHERS + " " + (lpcmMulti(c) ? LPCM_MULTI : LPCM_SOUNDBAR);
    }

    static int sadBytes(Context c) { return sadList(c).trim().split("\\s+").length; }

    static String kvp(Context c) {
        return "tcl_audio_avr_arc_port=" + port(c) + ";tcl_audio_avr_arc_mode=1;tcl_audio_avr_sadbyte=" + sadBytes(c) + ";"
            + "tcl_audio_avr_sad_rawdata=[" + sadList(c) + "];"
            + "tcl_audio_avr_adbbyte=0;tcl_audio_avr_adb_extdata=[];";
    }
}
