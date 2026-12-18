"""Build locally; no install, game write or publication is performed."""
from pathlib import Path
import hashlib,json,os,shutil,subprocess,sys,zipfile

ROOT=Path(__file__).resolve().parents[1]
SDK=Path(os.environ.get('ANDROID_HOME',str(Path.home()/'AppData/Local/Android/sdk')))
JBR=Path(r'C:\Program Files\Android\Android Studio\jbr')
GRADLE=Path.home()/'.gradle/wrapper/dists/gradle-9.3.1-all/9ot9r568e8zfvvd4mn8rbu1j0/gradle-9.3.1/bin/gradle.bat'
STAGE=Path(os.environ.get('LOCALAPPDATA',str(Path.home()/'AppData/Local')))/'AzurPromiliaLauncherBuild/v1.1.1.15.1'

def stage_sources():
    # OneDrive cloud reparse points can change while Gradle snapshots inputs.
    # Compile exact byte copies in a local directory; keep source and output in this workspace.
    STAGE.mkdir(parents=True,exist_ok=True)
    for relative in ['app/src','app/libs','fixture/app/src']:
        base=STAGE/relative
        for folder,_,files in os.walk(base):
            for name in files:
                p=Path(folder)/name
                if not (ROOT/relative/p.relative_to(base)).exists():
                    assert p.resolve().is_relative_to(base.resolve())
                    p.unlink()  # Only obsolete generated build-mirror inputs.
    shutil.copytree(ROOT,STAGE,dirs_exist_ok=True,copy_function=shutil.copyfile,
                    ignore=shutil.ignore_patterns('build','.gradle','reports','tools','licenses','.git','__pycache__'))
    return STAGE

def main():
    env=dict(os.environ,JAVA_HOME=str(JBR),ANDROID_HOME=str(SDK))
    reports=ROOT/'reports';reports.mkdir(exist_ok=True)
    branding=reports/'ICON_BRANDING.json'
    if branding.exists():
        for asset in json.loads(branding.read_text('utf-8'))['outputs']:
            p=ROOT/'app/src/main'/asset['output']
            assert hashlib.sha256(p.read_bytes()).hexdigest()==asset['sha256'],'Icon was overwritten; rerun tools/install_icon_design.py: '+asset['output']
    shutil.copyfile(ROOT/'tools/kibo-pixel.js',ROOT/'app/src/main/assets/ui/kibo-pixel.js')
    source=ROOT/'app/src/main/assets/source';source.mkdir(exist_ok=True)
    for java in (ROOT/'app/src/main/java/com/azurpromilia/viethoa/localadb').glob('*.java'):
        shutil.copy2(java,source/java.name)
    parity=ROOT/'app/src/main/assets/parity';parity.mkdir(exist_ok=True)
    shutil.copy2(reports/'AMEEVH_BASELINE.json',parity/'baseline.json')
    key=ROOT/'signing/local.keystore'
    if not key.exists():
        key.parent.mkdir(exist_ok=True)
        subprocess.run([str(JBR/'bin/keytool.exe'),'-genkeypair','-keystore',str(key),'-storepass','android','-keypass','android','-alias','azur-local','-dname','CN=Azur Promilia Local Launcher','-keyalg','RSA','-keysize','2048','-validity','10000','-noprompt'],check=True,env=env)
    stage_sources()
    command=[str(GRADLE),'--no-daemon','--max-workers=2','assembleRelease']
    with (reports/'build.log').open('w',encoding='utf-8') as log:
        p=subprocess.run(['cmd.exe','/d','/c',subprocess.list2cmdline(command)],cwd=STAGE,env=env,stdout=log,stderr=subprocess.STDOUT)
    if p.returncode:
        print((reports/'build.log').read_text('utf-8',errors='replace')[-6500:]);raise SystemExit(p.returncode)
    dist=ROOT.parent/'dist/AzurPromilia-LocalADB-1.1.1.15.1';dist.mkdir(parents=True,exist_ok=True)
    output=dist/'AzurPromilia-LocalADB-v1.1.1.15.1.apk';shutil.copyfile(STAGE/'app/build/outputs/apk/release/app-release.apk',output)
    assert output.stat().st_size<=125829120, f"APK exceeds 120 MiB auto-update limit: {output.stat().st_size}"
    with zipfile.ZipFile(output) as apk:
        manifest=json.loads(apk.read('assets/patch/manifest.json'))
        assert len(manifest['files'])==31, f"Unexpected patch count: {len(manifest['files'])}"
        for f in manifest['files']:
            data=apk.read('assets/'+f['patch'])
            assert len(data)==f['patchSize'] and hashlib.sha256(data).hexdigest()==f['patchSha256'],f['patch']
    cmd=[str(JBR/'bin/java.exe'),'-jar',str(SDK/'build-tools/36.0.0/lib/apksigner.jar'),'verify','--verbose','--print-certs',str(output)]
    signed=subprocess.run(cmd,env=env,capture_output=True,text=True,encoding='utf-8',errors='replace')
    (reports/'APK_SIGNATURE.txt').write_text(signed.stdout+signed.stderr,'utf-8');signed.check_returncode()
    badge=subprocess.run([str(SDK/'build-tools/36.0.0/aapt2.exe'),'dump','badging',str(output)],env=env,capture_output=True,text=True,encoding='utf-8',errors='replace');badge.check_returncode()
    (reports/'APK_METADATA.txt').write_text(badge.stdout,'utf-8')
    assert "package: name='com.azurpromilia.viethoa.localadb' versionCode='14' versionName='1.1.1.15.1'" in badge.stdout
    digest=hashlib.sha256(output.read_bytes()).hexdigest()
    (dist/'SHA256SUMS.txt').write_text(digest+'  '+output.name+'\n','utf-8')
    (reports/'BUILD_RESULT.json').write_text(json.dumps(dict(apk=str(output),bytes=output.stat().st_size,sha256=digest,package='com.azurpromilia.viethoa.localadb',versionCode=14,versionName='1.1.1.15.1',signatureVerified=True,published=False,physicalDeviceVerified=False),indent=2),'utf-8')
    print(output);print('SHA256:',digest);print('Bytes:',output.stat().st_size)

if __name__=='__main__':main()
