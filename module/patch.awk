# Edit only known, single-line floating-feature tags. Fail on duplicates or
# ambiguous/multiline tags rather than replacing an unknown XML structure.
BEGIN { full="SEC_FLOATING_FEATURE_LCD_CONFIG_AOD_FULLSCREEN"; aod="SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_AOD_ITEM"; nf=0; na=0; end=0; bad=0 }
{
  if (index($0,"<" full ">")) {
    nf++
    if ($0 !~ ("^[[:space:]]*<" full ">[^<]*</" full ">[[:space:]]*$")) bad=1
    else sub(">[^<]*</", ">1</")
  }
  if (index($0,"<" aod ">")) {
    na++
    if ($0 !~ ("^[[:space:]]*<" aod ">[^<]*</" aod ">[[:space:]]*$")) bad=1
    else if ($0 ~ ("<" aod ">[[:space:]]*</" aod ">")) sub(">[^<]*</", ">activeclock=8,aodversion=7</")
    else if ($0 !~ /aodversion=[1-9][0-9]*/) bad=1
  }
  if ($0 ~ /^[[:space:]]*<\/SecFloatingFeatureSet>[[:space:]]*$/) {
    end++
    if (!nf) print "    <" full ">1</" full ">"
    if (!na) print "    <" aod ">activeclock=8,aodversion=7</" aod ">"
  }
  print
}
END { if (bad || nf>1 || na>1 || end!=1) exit 2 }
