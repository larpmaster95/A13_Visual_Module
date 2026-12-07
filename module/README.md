# A13 Visual Extras 0.6 — LCD AOD refined edition

Includes all v0.5 features and keeps the working battery-pill code unchanged. The LCD AOD activity has been refined to better match the newer Samsung visual direction:

- uses the same system time format as the lock-screen clock,
- removes the visible “Tap to exit” text,
- adds three built-in visual presets inspired by One UI 7, One UI 8, and One UI 9 AOD layouts,
- keeps the moving anti-burn-in clock behavior,
- keeps battery and charging status,
- still runs as a standalone LCD-friendly fullscreen activity and optional DreamService.

This is still **not** native Samsung AOD: the Samsung AOD service is missing on the port, and the LCD backlight remains on.

## Installation / build
Use the existing GitHub Actions workflow and install the generated `A13_Visual_Extras_v06.zip` (not the source). Existing Magisk 31.0, Zygisk, LSPosed and the SystemUI scope are still required for the Visual Extras hooks. The AOD screen itself is launched from the **A13 AOD** app in the launcher.

## Notes
- One UI 6.1 and later use the lock-screen clock format for AOD, so this build mirrors the system time formatter.
- The three AOD presets are visual recreations based on the requested One UI 7/8/9 direction; they are not proprietary Samsung assets.
- Exit hint text has been removed, but tap-to-exit behavior is still available.
- Charging dream mode reads the same saved visual preset as the manual launcher.

Local checks cover XML, config, shell and packaging, not Android compilation or exact device appearance.
