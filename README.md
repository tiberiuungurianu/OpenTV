# OpenTV

A bilingual English/Romanian launcher for a Vision television running Android 7.0 on CVTE firmware. The aim was to let someone get back to their channel with one press of OK and avoid opening input, sound or picture menus by accident.

**OpenTV Home 1.8-dev-v40** replaces the default Home destination while keeping Zeasn installed. **OpenTV Lab 1.3.1** is an optional diagnostic app for inspecting the TV, opening available settings screens and exporting reports to USB. Keep those reports private.

## How the remote works

| Control | Smart Mode off | Smart Mode on |
| --- | --- | --- |
| Home from live TV | Opens OpenTV when it is the default | Opens OpenTV |
| Home in OpenTV | Requests live TV again | Seven presses within seven seconds, less than 1.5 seconds apart, open Zeasn once |
| Back to TV tile | Requests the existing tuner activity | Same |
| Source, menu, settings and restricted shortcuts | Shows a bilingual notice over the current programme when the guard receives the event | Passes through outside teaching mode |
| Volume, mute, channel and navigation | Available for normal use | Available for normal use |

The launcher registers for Android HOME and CVTE COMMON_HOME in [the manifest](home/AndroidManifest.xml). We observed the stock Home toggle and reproduced its return route in [Main.java](home/src/dev/opentvlab/home/Main.java). An ACTION_MAIN intent with category android.intent.category.TV_HOME targets com.cvte.tv.androidsetting.TvSettingActivity in a new task. This asks the firmware to bring the tuner forward. OpenTV does not store or retune the channel.

[RemoteGuard.java](home/src/dev/opentvlab/home/RemoteGuard.java) uses Android Accessibility key filtering across apps. It consumes the initial press, repeats and release for a blocked shortcut. Main also handles keys inside the launcher. No firmware or remote key layout files were modified.

| Vision shortcut | Android key code | Evidence |
| --- | ---: | --- |
| Picture Mode | 1029 | Remote log |
| Sound Mode | 1030 | v35 development notes |
| Aspect | 1040 | Remote log |
| Sleep | 1046 | Remote log |
| Record | 130 | Remote log |
| MTS | Unknown | No event in capture |

We compared labelled button presses with Android logcat entries from onGlobalKeyEvent and HotkeyManager. The code also recognises standard Android zoom, audio track, audio description, captions, teletext, TV/radio and TV input events. Under **Settings → Smart Mode → Teach remote buttons**, select a shortcut and press the physical button. The app stores a key code and scan code locally for up to 12 restrictions, with separate storage for Source. Reset the relevant entry to undo it. Keys handled entirely by firmware may never reach Android.

## Install on the Vision TV

1. Keep Zeasn installed and have an IR remote or USB keyboard ready. **v40 attempts to switch off Bluetooth** at startup, boot and whenever the adapter turns on. A Bluetooth-only remote could stop working. This is a debuggable development build for a trusted TV.
2. On the Mac install Android SDK Platform Tools and check that adb is available. Use a trusted private network shared with the TV. No root is required. If network ADB is unavailable, copy the APK to a USB stick and open it through TV Master → Files → Multimedia → Folder where supported. Allow installation from that source only as needed.
3. On Android builds exposing Developer options, enable debugging and the network ADB option if available. USB debugging alone may not open a network port. On the specific Vision firmware, the guide in v40 gives the following route. If already running OpenTV, turn Smart Mode on and return to live TV. While watching a channel, press **MENU then 1 1 4 7** quickly. The alternative in the guide is **Picture → Contrast then 9 7 3 5**. Only use this on matching firmware. Change only **DEBUG → ADB ENABLE → ON** and exit with Back. Leave panel, calibration and reset options untouched.
4. Find the Vision IP under Network. From the repository root run the following in Bash or zsh. Approve the Mac on the TV if prompted. Check the device is listed as authorised with status device and confirm the model before installing.

```bash
shasum -a 256 -c SHA256SUMS
brew install --cask android-platform-tools  # if adb is missing
printf 'Vision IP address: '
read -r TV_IP
TV="$TV_IP:5555"
adb connect "$TV"
adb devices -l
adb -s "$TV" shell getprop ro.product.model
adb -s "$TV" shell getprop ro.build.display.id
```

The original Vision build was cvt_mt5863_eu-userdebug 7.0 NRD90M 1125 release-keys. Stop if the target is another device, particularly a Fire TV.

```bash
adb -s "$TV" install -r apks/OpenTVHome-v40-signed.apk
adb -s "$TV" shell am start -n dev.opentvlab.home/.Main
# Optional diagnostics
adb -s "$TV" install -r apks/OpenTVLab-1.3.1.apk
```

5. Test **Back to TV** first. Then press Home and choose **OpenTV Home → Always**. If needed, clear Zeasn's defaults in Android Apps first. The ADB alternative used in this project is below.

```bash
adb -s "$TV" shell cmd package set-home-activity --user 0 dev.opentvlab.home/.Main
adb -s "$TV" shell input keyevent 3
adb -s "$TV" shell dumpsys activity activities | grep mResumedActivity
```

6. Enable **Android Settings → Accessibility → OpenTV Remote Controls** for filtering during playback. In OpenTV Settings the initial Smart Mode PIN is **0000**. Change it before everyday use. This PIN prevents accidental changes and is stored in local preferences. It offers no strong security boundary.
7. Test both modes using the table above. Reboot and check the default launcher, tuner, remote and Bluetooth prompt. When done, run `adb disconnect "$TV"` and turn ADB off on the TV. Disconnecting alone leaves the listener available. Never forward port 5555. The dev build attempts to enable developer and ADB flags if privileged. Leave WRITE_SECURE_SETTINGS ungranted and check debugging again after restart.

## Recovery

Turn on Smart Mode and use Home seven times to reach Zeasn temporarily. For a permanent return, disable OpenTV Remote Controls, clear OpenTV Home defaults under Android Apps and select Zeasn → Always on Home. Verify the stock launcher before removing OpenTV. Remove Home before re-enabling Bluetooth if it keeps turning off. Uninstalling clears local preferences. If an update reports a signature mismatch, retain the installed app until you have a matching build or a recovery plan.

## Build from source

Use JDK 17, Android SDK Platform 24, Build Tools 34.0.0, Bash and zip. Run from the repository root in Bash. Create the key once and keep it outside Git. Use the same password for the key and keystore.

```bash
export ANDROID_HOME="$HOME/Library/Android/sdk"
export KEYSTORE="$HOME/opentv.p12"
test -f "$KEYSTORE" || keytool -genkeypair -keystore "$KEYSTORE" -alias opentv -keyalg RSA -validity 10000
read -rs -p 'Keystore password: ' KS_PASS
export KS_PASS
bash home/build.sh
bash lab/build.sh
unset KS_PASS
```

Outputs are home/OpenTVHome.apk and lab/OpenTVLab.apk. A new key cannot update an APK signed with a different certificate. The archived APKs in apks/ are original saved copies. SHA256SUMS covers those copies only. No signing keys are included.

## Project history and testing

The original work established Wi-Fi ADB access, confirmed OpenTV as the resumed Home activity and brought the existing tuner task forward from ADB. The [v32–v40 notes](docs/) record earlier behaviour and remaining tests. v36 replaced forced launcher redirects with a notice. v39 added button teaching and v40 added Bluetooth handling. [The earlier simulator](preview/OpenTV-Simulator-1.8.html) illustrates the UI only. It cannot exercise Android services.

The v40 source and APK were recovered separately. A reproducible build comparison, full physical remote coverage, same-channel resume and suppression of the headphone prompt after reboot remain unverified. Other TVs may use different activities and remote codes.
