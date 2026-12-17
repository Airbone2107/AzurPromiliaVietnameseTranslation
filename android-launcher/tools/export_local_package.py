"""Export the existing frozen Android payload as a portable .azurvh file; no game writes."""
from pathlib import Path
import hashlib,json,zipfile
ROOT=Path(__file__).resolve().parents[1]

def main():
    asset=ROOT/'app/src/main/assets'
    raw=json.loads((asset/'patch/manifest.json').read_text('utf-8'))
    files=[]
    for f in raw['files']:
        entry=dict(path=f['relative'],size=f['candidateSize'],sha256=f['candidateSha256'],
                   original_size=f['originalSize'],original_sha256=f['originalSha256'],
                   asset_platform='android',patch_sha256=f['patchSha256'],patch_size=f['patchSize'])
        if f.get('tier'): entry['tier']=f['tier']
        if f.get('allowedCurrentSha256'): entry['allowed_current_sha256']=f['allowedCurrentSha256']
        files.append(entry)
    manifest=dict(format='azurvh-1',platform='android',game_package='com.Yostar.AzurpromiliaJP',
                  client_game_version='*',resource_version=raw['resourceVersion'],version=raw.get('version','1.1.1.14-android-baseline'),files=files)
    if raw.get('rawResourceVersion') and raw['rawResourceVersion'] != raw['resourceVersion']:
        manifest['raw_resource_version'] = raw['rawResourceVersion']
    build=json.loads((ROOT/'reports/BUILD_RESULT.json').read_text('utf-8'))
    dest=Path(build['apk']).parent/f"AzurPromilia-Android-RES{raw['resourceVersion']}.azurvh"
    with zipfile.ZipFile(dest,'w',zipfile.ZIP_STORED) as z:
        z.writestr('android_patch_manifest.json',json.dumps(manifest,ensure_ascii=False).encode())
        for f in raw['files']:
            p=asset/f['patch'];assert p.stat().st_size==f['patchSize'] and hashlib.sha256(p.read_bytes()).hexdigest()==f['patchSha256']
            z.write(p,'patches/'+f['patchSha256']+'.xorp')
    digest=hashlib.sha256(dest.read_bytes()).hexdigest()
    (ROOT/'reports/LOCAL_PACKAGE.json').write_text(json.dumps(dict(file=str(dest),bytes=dest.stat().st_size,sha256=digest,files=len(files),sourcePlanSha256=raw['sourcePlanSha256'],published=False),indent=2),'utf-8')
    print(dest);print(digest)

if __name__=='__main__':main()
