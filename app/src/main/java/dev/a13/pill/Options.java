package dev.a13.pill;
import java.io.*;
import java.util.Properties;
final class Options {
    private static final Properties P=new Properties();
    static { try(InputStream in=new FileInputStream("/system/etc/a13_visual_extras.conf")){P.load(in);} catch(Exception ignored){} }
    static boolean flag(String key,boolean fallback){return "1".equals(P.getProperty(key,fallback?"1":"0").trim());}
}
