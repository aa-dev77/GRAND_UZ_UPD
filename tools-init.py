from pathlib import Path
import re,shutil
a=Path("launcher/app");m=a/"src/main";o=Path("../UzGrand");old=o/"app/src/main"
Path('tools').mkdir(exist_ok=True)
for file in ['local.properties','gradle.properties','build.gradle','settings.gradle','gradlew.bat','gradle/wrapper/gradle-wrapper.properties','gradle/wrapper/gradle-wrapper.jar']:
 shutil.copyfile(o/file,Path('launcher')/file)
p=Path('launcher/settings.gradle');print(p.read_text()[-140:])
s=(o/'app/build.gradle').read_text('utf8').replace("namespace 'com.grand.uz'","namespace 'com.grand.uz.game'").replace('versionCode 16','versionCode 20').replace('0.1.6-beta','2.0.0').replace("bkuzn.jks","granduz.jks")
shutil.copyfile(o/'app/bkuzn.jks',a/'granduz.jks')
(a/'build.gradle').write_text(s,'utf8')
for fname in ['google-services.json','bkuzn.jks']:
 p=a/fname
 if p.exists():p.unlink()
for p in m.rglob('*'):
 if p.suffix not in ['.java','.xml','.cpp','.h','.hpp','.c','.txt','.gradle'] or not p.is_file():continue
 b=p.read_bytes()
 if not re.search(rb'bkuzn|gold ?(russia|paraha)|80\.242|t\.me/|firebasecrashlytics',b,re.I):continue
 t=b.replace(b'com.bkuzn',b'com.grand.uz').replace(b'com/bkuzn',b'com/grand/uz').replace(b'com_bkuzn',b'com_grand_uz')
 t=t.replace(b'/com.grand.uz.game/',b'/com.grand.uz/').replace(b'80.242.59.112',b'141.145.156.162').replace(b'iPort = 2449',b'iPort = 7777')
 t=re.sub(rb't\.me/[a-zA-Z0-9_]+',b'',t)
 t=re.sub(rb'gold ?(russia|paraha)',b'GRAND UZ',t,flags=re.I) if p.suffix!='.java' else t
 t=t.replace(b'BKUZN.ide',b'GRANDUZ.ide').replace(b'BKUZN.IDE',b'GRANDUZ.IDE')
 t=t.replace(b'FirebaseCrashlytics.getInstance().setCrashlyticsCollectionEnabled(false);',b'')
 if p.suffix in ('.cpp','.h','.hpp'):t=t.replace(b'Bkuzn',b'GrandConfig').replace(b'bkuzn',b'grandconfig')
 if t!=b:p.write_bytes(t)
native=m/'cpp/multiplayer'
(native/'bkuzn.h').rename(native/'grandconfig.h')
j=m/'java/com';(j/'grand').mkdir(exist_ok=True);(j/'bkuzn').rename(j/'grand/uz')
l=j/'grand/uz/launcher'
for p in list((l/'activities').glob('*.java'))+[l/'GoldParaha.java']:
 if p.exists():p.unlink()
for folder in ['update','network']:
 shutil.copytree(old/'java/com/grand/uz/launcher'/folder,l/folder,dirs_exist_ok=True)
p=m/'AndroidManifest.xml';s=p.read_text()
s=re.sub(r'\s*android:name="com.grand.uz.launcher.[^"]+"(?=\s+android:gwpAsanMode)','',s)
i=s.index('<activity',s.index('</activity>')); k=s.index('<activity',s.index('com.grand.uz.launcher.activities.LoadApkActivity'))
s=s[:i]+s[k:]
s=s[:s.index('com.grand.uz.game.SAMP')]+s[s.index('com.grand.uz.game.SAMP'):].replace('android:exported="true"','android:exported="false"')
p.write_text(s)
for p in (old/'res').rglob('*'):
 if p.is_file() and (p.name.startswith(('grand_','ic_launcher')) or p.name in ('logobg.png','logo.png','loadingapp.png','ladingscreen.png')):
  target=m/p.relative_to(old);target.parent.mkdir(exist_ok=True,parents=True);shutil.copyfile(p,target)
p=Path("cache/files/SAMP/BKUZN.ide");p.rename(p.with_name('GRANDUZ.ide'))
for p in Path('cache/files').rglob('*.dat'):
 if p.stat().st_size<2000000:
  b=p.read_bytes();t=re.sub(rb'bkuzn\.ide',b'GRANDUZ.ide',b,flags=re.I)
  if b!=t:p.write_bytes(t)
print('prepared')
