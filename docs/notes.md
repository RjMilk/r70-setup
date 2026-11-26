# DOOV R17 / r70: what can be disabled

Device: MT6762 (Helio P22), 6 GB RAM, Android 14 (SDK 34), patch 2024-12-05, 480x800.
Disable with `pm disable-user --user 0 <pkg>`; undo with `pm enable <pkg>`.
The settings backup before any changes is in `backup/`.

## Already done (2026-11-26)
- Animations 1.0x -> 0 (window / transition / animator), turned off completely
- disable_window_blurs = 1
- Firmware never dex-optimized its apps (everything sat in `verify`). Compiled `speed`:
  settings, systemui, dp.op, dialer, contacts, mms, t9ime, phone, telecom, permissioncontroller,
  intentresolver, documentsui, whatsapp, chrome, webview, gboard, gms.
  After an app update the status drops back; redo with `cmd package compile -m speed -f <pkg>`.
- screen_off_timeout was temporarily 600000, restored to 30000
- Home screen: com.r70.launcher (own launcher, see launcher/). The stock launcher com.dp.op stays enabled as a fallback;
  revert: Settings -> Apps -> Default apps -> Home app

## A. OEM junk (safe, recommended)
| Package | What it is |
|---|---|
| com.custom.voice | voice king (YuYinWang) |
| com.meng.tools | MengOneKeyTools, "one-key" tools |
| com.android.agingtest | factory burn-in test |
| com.iflytek.speechsuite | Chinese Xunfei speech engine (Google TTS stays) |
| com.android.hys.care | Care Mode / Simple Mode |
| com.mediatek.duraspeed | DuraSpeed |
| com.mediatek.voicecommand / com.mediatek.voiceunlock | MTK voice commands |
| com.mediatek.miravision.ui | MiraVision (display tuning) |
| com.mediatek.mdmlsample | MTK sample app |
| com.debug.loggerui | MTK logger |
| com.android.traceur | system tracing |
| com.android.egg / com.android.dreams.basic | Easter egg, screen saver |

## B. Google / heavy apps (your choice)
| Package | What it is |
|---|---|
| com.facebook.katana | Facebook |
| com.google.android.youtube | YouTube |
| com.google.android.apps.maps | Maps |
| com.google.android.gm | Gmail |
| com.google.android.googlequicksearchbox | Google app (heavy) |
| com.google.android.apps.googleassistant | Assistant |
| com.google.android.as / com.google.android.as.oss | Android System Intelligence (heavy, runs in background) |
| com.google.android.projection.gearhead | Android Auto |
| com.google.android.apps.turbo | Device Health Services |

## C. Ask first
| Package | Note |
|---|---|
| com.bsktek.update | OTA updater. Disabling it freezes the firmware so an update cannot undo our changes |
| com.zkwl.zkwlesc | HY_ESC, purpose unknown (possibly SOS / key handling); check before disabling |
| com.example.google | HysGboard shim, unclear |

## Do NOT touch
com.android.dialer, com.mediatek.callrecorder (call recording!), com.android.phone, com.android.server.telecom,
com.marshaltec.ime.t9ime (T9 keyboard), com.dp.op (current launcher; only once the new one is in place), com.android.systemui,
com.google.android.gms / gsf / vending (needed for WhatsApp and Play), com.android.chrome (browser, for now).

## Keyboard and colours (also done 2026-11-26)
- Keyboard: default switched from Gboard (on-screen only) to the stock T9 keyboard com.marshaltec.ime.t9ime;
  Chinese turned off in its settings. It has NO Russian (only English + Chinese) -> needs a replacement T9 keyboard.
- System colour (Monet) mint #5DCAA5: secure theme_customization_overlay_packages (shade, Settings, dialogs)
