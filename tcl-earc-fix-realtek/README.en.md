# TCL eARC Fix: Dolby Atmos (MAT) and 7.1 LPCM over eARC on Realtek-based TCL TVs

[🇧🇷 Português](README.md) · 🇺🇸 English

A tiny Google TV / Android TV app that makes **eARC actually work** on Realtek-based TCL TVs.
No root, no bootloader unlock, no firmware changes.

| Before (eARC on) | After |
|---|---|
| Everything reaches the soundbar as **Stereo PCM** | **Dolby Atmos (MAT)** |
| LPCM from a console or player is **2.0** | **Multichannel PCM 7.1** |

> This project combines two discoveries by other people, makes them configurable and adds a no-root fix for
> multichannel LPCM. See [Credits](#credits).

## The problem

With **eARC on**, the soundbar reports *Stereo PCM* for everything: Atmos, Dolby Digital, DTS and multichannel
LPCM, whether it comes from a PS5, an Apple TV or the TV's own apps. With eARC **off** (plain ARC), Atmos comes
back, but only as DD+ re-encoded by the TV.

There are **two bugs** in TCL/Realtek's software:

1. **Empty format list on eARC.** In eARC mode, TCL's HDMI service sends the audio driver an **empty** list of
   formats (`tcl_audio_avr_sadbyte=0; tcl_audio_avr_sad_rawdata=[]`). With no formats, the driver falls back to
   stereo PCM. In ARC mode the list is sent correctly.
   *Found by [Alexa-RR/tcl-earc-atmos-fix](https://github.com/Alexa-RR/tcl-earc-atmos-fix).*
2. **Multichannel LPCM only on an exact value.** `libthal_audio.so` enables multichannel PCM
   (`RHAL_AUDIO_EARC_MultiPCMOut`) only when the soundbar announces LPCM as exactly `0F 7F 07` (8 ch, up to 192 kHz).
   A Sonos Arc announces `0F 07 07` (8 ch, up to 48 kHz), so LPCM stays stereo even after the list is fixed.
   *Found by [karmishin/tcl-earc-multipcm](https://github.com/karmishin/tcl-earc-multipcm), which fixes it with a
   binary patch and root.*

## The fix

The audio driver accepts the same format list from **any app**, through the public `AudioManager.setParameters()`
API. That only needs the normal `MODIFY_AUDIO_SETTINGS` permission. The app:

- re-sends the soundbar's real list (Dolby MAT, DD+, AC-3, DTS, LPCM 8ch);
- can optionally announce LPCM as `0F 7F 07`, which turns on multichannel PCM **without root** (bug 2);
- re-applies the list at boot, on screen on, on eARC reconnect and every 20 s, **only while the eARC output is
  active**, because the TV re-sends the empty list on every reconnect.

Nothing is written to the firmware. If you uninstall the app and reboot the TV, everything goes back to the
original behaviour.

## Tested on

| TV | Platform | Firmware | Soundbar | Source | Result |
|---|---|---|---|---|---|
| TCL 98P8L (Brazil), Google TV / Android 14 | Realtek RTD6748, G15 | V8-0016T01-LF1V049 | Sonos Arc (gen 1) | PS5 Pro | **Dolby Atmos (MAT)** and **Multichannel PCM 7.1** |
| TCL 55" 4K Google TV 2024 *(original project's test)* | Realtek G10 | AU02 | Sonos Arc Ultra | Apple TV 4K | Dolby Atmos |

Other Realtek-based TCL models probably have the same bug. Please open an issue with your results.

## Does my TV have this bug?

With eARC on and the soundbar connected, run:
```sh
adb logcat -d | grep -E "tcl_audio_avr_sadbyte|audioSadRawData1"
```
If you see `tcl_audio_avr_sadbyte=0` / `tcl_audio_avr_sad_rawdata=[]` (or `audioSadRawData1=[9, 127, 7]`), your TV
has bug 1 and this app should help.

## Install

1. Get [`adb` (Google platform-tools)](https://developer.android.com/tools/releases/platform-tools).
2. On the TV, turn on developer options: Settings › System › About › click *Android TV OS build* 7 times. Then turn
   on **USB debugging** and, if it is listed, **Network debugging**.
3. Connect, and accept the prompt on the TV: `adb connect TV_IP:5555`
4. Install the APK from [Releases](../../releases): `adb install tcl-earc-fix.apk`
   (if you get `INSTALL_FAILED_VERIFICATION_FAILURE`, temporarily turn off "Verify apps over USB" / Play Protect).
5. Allow it to start at boot. This is required on Android 14:
   `adb shell dumpsys deviceidle whitelist +com.earcfix.realtek.cts`
6. Open **TCL eARC Fix** once. With the remote you can:
   - **Fix: ACTIVE / PAUSED**: pause or resume sending. After pausing, toggle eARC to fully revert.
   - **eARC HDMI port**: cycles 1 → 4. `adb shell dumpsys hdmi_control | grep "earc: true"` shows yours. The default is 1.
   - **Dolby Atmos (MAT)**: announces Dolby MAT. When it's off, Atmos only arrives via DD+. On by default.
   - **Multichannel LPCM (5.1/7.1)**: announces LPCM as `0F 7F 07`. Turn it off if your bar goes silent with LPCM. On by default.
   - **Apply now**, and **Language**, which switches between Português (Brasil) and English.
7. On the TV, set **eARC On** and **Digital audio out = Bypass / Pass-through**.

To check that it worked:
- `adb shell dumpsys hdmi_control | grep mEarcStatus` should show `3`, meaning eARC is connected.
- The log should show `sad_rawdata=[103 126 3 …]`, followed by `RHAL_AUDIO_EARC_MultiPCMOut`.
- In the Sonos app, *Audio input* should show `Dolby Atmos (MAT)` or `Multichannel PCM 7.1`.

To uninstall, run `adb uninstall com.earcfix.realtek.cts`, then reboot the TV.
If you use the original app (`com.local.earcfix.cts`), uninstall it first.

## Other soundbars

The list sent is the Sonos Arc / Arc Ultra one, which covers most Atmos bars. To use your bar's exact list, run
`adb shell dumpsys hdmi_control | grep -A2 EARC-HdmiAudioCapabilities`, edit `SAD_BASE` in
[`Config.java`](app/src/com/earcfix/realtek/Config.java) and rebuild. Never announce formats your bar can't decode.

## Build

Run `ANDROID_HOME=… ./build.sh`. You need JDK 17+, `build-tools;34.0.0` and `platforms;android-34`.
With JDK 21, set `D8_JAR` to an r8.jar of version 8.5 or newer.

## Credits

- **[Alexa-RR/tcl-earc-atmos-fix](https://github.com/Alexa-RR/tcl-earc-atmos-fix)** (MIT) found the empty-SAD
  bug, the no-root `setParameters` fix and the `cts` package-name trick, and wrote the app this one is derived from.
  The original MIT license and copyright notice are kept.
- **[karmishin/tcl-earc-multipcm](https://github.com/karmishin/tcl-earc-multipcm)** (0BSD), by Mikhail Karmishin,
  found and [documented](https://karmishin.com/notes/tcl-multichannel-pcm/) the exact `0F 7F 07` check that blocks
  multichannel LPCM. This app's "Multichannel LPCM" option is the no-root way to use that finding.
- **[hemmachat/earc-audio-fix-for-tcl](https://github.com/hemmachat/earc-audio-fix-for-tcl)**, credited by the
  original project. It fixes a different bug, on MediaTek-based TCLs.

## Disclaimer

This works around a firmware bug. A TCL update may fix it, or change the parameters this app uses. Use at your
own risk. This is an independent project, not affiliated with TCL, Realtek, Sonos, Dolby or Sony.

## License

[MIT](LICENSE)
