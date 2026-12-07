# A13 Visual Extras 0.9 — native Quick Panel layout experiment

Target: SM-A136B / DXG1 Android 14 One UI 6.1 ARM64 port. This is not a port of the proprietary One UI 9 SystemUI APK.

## Native panel
Changes the real expanded swipe-down Quick Panel, not the standalone launcher control screen. Uses the existing Samsung SecQSPanelController, QSPanelHost and BarController. Sorts recognized direct bar slots in the order: top large tiles (stock Wi-Fi/Bluetooth if configured), paged tiles, stock brightness (or combined brightness/device bar), additional media volume slider, media player, bottom large tiles, media/device buttons. Other stock slots remain in their relative positions. Adds a rounded tile-grid background only when no stock background exists. No native tile or brightness controller is replaced; stock visibility, policy and security footer retained. The optional new volume slider uses normal Android media volume APIs and is not a bypass of platform volume restrictions. Layout applies on expanded, unlocked portrait panel only. If required native bars cannot be found, the stock layout is retained. Collapsing restores the previous child order when the same children remain present. No split swipe gestures, exact One UI 9 layout editor, vertical slider grid, or newer animation engine. Native bars may already share a container and thus cannot be independently moved by this version. No claim of pixel-perfect fidelity.

## Install
Compile with GitHub Actions **Build A13 Visual Extras Magisk ZIP**. Install the generated `A13_Visual_Extras_v09.zip`, not this source ZIP. Disable previous LSPosed hook and remove previous Magisk module, reboot, install compiled ZIP, reboot, enable System UI scope, reboot. Expand actual shade twice. No need to change default launcher. Test brightness, volume, native tiles, edit panel, rotation and lock/unlock. AOD, Home and battery hook retained from v0.8. Keep a recovery backup. If layout is unstable disable the module; to build a version without the new reflow set `native_layout=0` in module/visual.conf before building. No boot image changes.

## Debug
`adb logcat -d | findstr /i "A13NativePanel A13QuickPanel A13Visual"`
Look for `native reflow applied`; registration alone is not proof of layout changes. Supply a screenshot of the expanded panel to compare actual layout.

## Reference
Horizontal One UI 9 beta panel reference: https://nokiapoweruser.com/samsung-one-ui-9-ui-changes-new-features-blur-effects/ . Official One UI 7 layout guidance: https://www.samsung.com/us/support/answer/ANS10002874/ . No Samsung assets from reference images are bundled.

## Validation
Static DEX/XML inspection of supplied DXG1 SystemUI confirmed named classes and fields; local tests validate config, XML, hook wiring and packaging only. Android compilation and runtime remain unverified.
