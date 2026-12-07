import subprocess, pathlib, unittest, xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[1]
class Checks(unittest.TestCase):
    def patch(self,s):
        return subprocess.run(['awk','-f',str(root/'module/patch.awk')],input=s,text=True,capture_output=True)
    def test_insert(self):
        s='<SecFloatingFeatureSet>\n</SecFloatingFeatureSet>\n'; r=self.patch(s);self.assertEqual(r.returncode,0);self.assertIn('AOD_FULLSCREEN>1<',r.stdout);ET.fromstring(r.stdout)
    def test_existing(self):
        s='<SecFloatingFeatureSet>\n<SEC_FLOATING_FEATURE_LCD_CONFIG_AOD_FULLSCREEN>0</SEC_FLOATING_FEATURE_LCD_CONFIG_AOD_FULLSCREEN>\n<SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_AOD_ITEM>activeclock=8,aodversion=7</SEC_FLOATING_FEATURE_FRAMEWORK_CONFIG_AOD_ITEM>\n</SecFloatingFeatureSet>\n';r=self.patch(s);self.assertEqual(r.returncode,0);self.assertEqual(r.stdout.count('AOD_FULLSCREEN>1<'),1);self.assertEqual(self.patch(r.stdout).stdout,r.stdout)
    def test_bad(self): self.assertNotEqual(self.patch('<other/>').returncode,0)
    def test_android_xml(self):
        for p in (root/'app/src/main').rglob('*.xml'): ET.parse(p)
    def test_shell(self): subprocess.run(['bash','-n',str(root/'module/customize.sh')],check=True)
    def test_feature_config(self):
        cfg={}
        for line in (root/'module/visual.conf').read_text().splitlines():
            if line.strip() and not line.startswith('#'):
                key,value=line.split('='); self.assertNotIn(key,cfg); cfg[key]=value
        self.assertEqual(set(cfg),{'battery','large_pill','rounded_cards','thick_brightness','aod','now_bar','quick_panel'})
        self.assertTrue(all(v in ('0','1') for v in cfg.values()))
        self.assertEqual(cfg['now_bar'],'1'); self.assertEqual(cfg['quick_panel'],'1')
        installer=(root/'module/customize.sh').read_text()
        for key in cfg: self.assertIn(key,installer)
    def test_hook_wiring(self):
        base=root/'app/src/main/java/dev/a13/pill'
        hook=(base/'BatteryHook.java').read_text()
        for name in ('NowBarHook','QuickPanelHook'):
            self.assertIn(name+'.install(p.classLoader)',hook)
            self.assertTrue((base/(name+'.java')).is_file())
        self.assertIn('A146PXXS8DXG1',hook)
    def test_package_smoke(self):
        import tempfile, zipfile, sys
        with tempfile.TemporaryDirectory() as temp:
            apk=pathlib.Path(temp)/'dummy.apk'; out=pathlib.Path(temp)/'module.zip'
            with zipfile.ZipFile(apk,'w') as z:
                z.writestr('AndroidManifest.xml',b'fixture'); z.writestr('classes.dex',b'fixture')
            subprocess.run([sys.executable,str(root/'tools/package.py'),str(apk),str(out)],check=True,capture_output=True)
            with zipfile.ZipFile(out) as z:
                self.assertIsNone(z.testzip());self.assertIn('system/app/A13VisualExtras/A13VisualExtras.apk',z.namelist());self.assertIn('now_bar=1',z.read('visual.conf').decode())
if __name__=='__main__':unittest.main()
