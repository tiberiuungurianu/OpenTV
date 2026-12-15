# OpenTV Lab 1.3.1
Android 7.0 utility for the Vision TV. Use the D-pad and OK. Move right to scroll the report, left to return. Refresh after changing settings. Android reports available outputs, which may differ from the active route. Hardware names come from firmware and may be generic. A missing adapter does not prove a missing chip. Settings shortcuts and the export picker depend on firmware support. Export includes installed package names and device details. Keep it private.
 
Check the remote with a working USB keyboard as backup before switching Bluetooth off. To undo, select Change Bluetooth again. Check after restarting. Uninstalling does not reset radio settings. Use Wi-Fi settings to forget networks and switch off Wi-Fi. Disconnect Ethernet. This app does not replace the launcher or automatically run at startup.
 
## Build
Use JDK 17, Android SDK platform 24, build tools 34.0.0, zip and bash. Set ANDROID_HOME to the SDK path. Generate a personal signing key once and keep it safe.
 
    export KEYSTORE="$HOME/opentv.p12"
    keytool -genkeypair -keystore "$KEYSTORE" -alias lab -keyalg RSA -validity 10000
    read -rs KS_PASS
    export KS_PASS
    bash build.sh
    unset KS_PASS
 
Enter your keystore password at the read command. The supplied APK uses a separate one-off key. Uninstall it before installing a personal build.

Version 1.1 uses dev.opentvlab.tv and installs alongside v1.0. Save to USB writes to Android/data/dev.opentvlab.tv/files on a single writable Android removable volume. Disconnect other removable volumes first. Save to Download requests Android 7 storage access and saves locally. View full report works without external storage. ADB status is read only. The Wi-Fi switch requests confirmation. No background monitoring or automatic changes.

Version 1.2 updates 1.1. Keep the television offline. Settings access lists standard Android shortcuts. No handler means the shortcut could not be resolved. This app cannot elevate privileges, force debugging or verify firmware integrity.
Choose Fingerprint APKs and wait for completion. Save to USB in the same session. Only the six review targets are hashed. Missing or inaccessible files are reported. Copy the report before uninstalling anything. Reports contain private package inventory. Review six packages shows current status. User app controls also covers other non-system apps. Each removal uses Android confirmation and can delete app data. Reopen review after restarting and recalculate fingerprints before a new export. Package names alone cannot confirm malicious behaviour.

Version 1.3 supersedes the older USB instructions. Choose Scan + save to USB and wait for USB copy verified. Last USB result and View fingerprints retain the last scan locally. Verification compares bytes before ejection, not after. Keep reports private.

1.3.1 adds Settings launcher. Use the first button and select a screen or Show package status. Public shortcuts and recognised exported settings screens are checked in Android, Android TV and CVTE settings packages. A candidate may still be blocked at runtime. No root or automatic debugging. The settings list is included in USB exports.
