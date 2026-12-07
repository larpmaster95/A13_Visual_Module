#!/system/bin/sh
ui_print 'A13 Visual Extras 0.9 - experimental'
[ "$BOOTMODE" = true ] || abort 'Install from the Magisk app on the running ROM.'
[ "$(getprop ro.build.version.sdk)" = 34 ] || abort 'Android 14 required.'
[ "$(getprop ro.product.vendor.model)" = SM-A136B ] || [ "$(getprop ro.product.model)" = SM-A136B ] || abort 'SM-A136B required.'
case "$(getprop ro.build.fingerprint)" in samsung/a14xmeea/a13x:14/*A146PXXS8DXG1*) ;; *) abort 'DXG1 A13 ARM64 port required.' ;; esac
[ ! -d /data/adb/modules/a13_oneui61_full_aod ] || [ -f /data/adb/modules/a13_oneui61_full_aod/remove ] || abort 'Remove the older AOD module and reboot before installing.'
[ -s "$MODPATH/system/app/A13VisualExtras/A13VisualExtras.apk" ] || abort 'Missing compiled APK. Use the GitHub Actions output ZIP, not the source ZIP.'
[ -r "$MODPATH/visual.conf" ] || abort 'Missing visual.conf'
awk -F= '/^[[:space:]]*#/ || /^[[:space:]]*$/ {next} !/^(battery|large_pill|rounded_cards|thick_brightness|aod|now_bar|quick_panel|native_layout)=[01]$/ {bad=1} {if(seen[$1]++)bad=1} END {exit bad?1:0}' "$MODPATH/visual.conf" || abort 'Invalid visual.conf'
mkdir -p "$MODPATH/system/etc" || abort 'Cannot stage config.'
cp "$MODPATH/visual.conf" "$MODPATH/system/etc/a13_visual_extras.conf" || abort 'Cannot copy config.'
if grep -q '^aod=1$' "$MODPATH/visual.conf"; then
  SRC=/system/etc/floating_feature.xml
  DEST="$MODPATH/system/etc/floating_feature.xml"
  if pm path com.samsung.android.app.aodservice | grep -q '^package:' && [ -r "$SRC" ]; then
    if awk -f "$MODPATH/patch.awk" "$SRC" > "$DEST.tmp" && grep -q '<SEC_FLOATING_FEATURE_LCD_CONFIG_AOD_FULLSCREEN>1</SEC_FLOATING_FEATURE_LCD_CONFIG_AOD_FULLSCREEN>' "$DEST.tmp"; then
      mv "$DEST.tmp" "$DEST" || abort 'Cannot stage AOD overlay.'
      set_perm "$DEST" 0 0 0644
      ui_print 'AOD feature overlay staged; start with tap-to-show.'
    else
      rm -f "$DEST.tmp"
      ui_print 'AOD skipped: unsupported floating feature XML.'
    fi
  else
    ui_print 'AOD skipped: service or feature XML not present.'
  fi
fi
set_perm "$MODPATH/system/etc/a13_visual_extras.conf" 0 0 0644
set_perm "$MODPATH/system/app/A13VisualExtras/A13VisualExtras.apk" 0 0 0644
ui_print 'Reboot, then enable A13 Visual Extras for System UI only in your compatible LSPosed manager.'
ui_print 'Do not combine with the previous battery hook.'
ui_print 'Open A13 AOD from the launcher after reboot.'
ui_print 'LCD AOD may consume substantial power; never force panel/backlight modes.'
