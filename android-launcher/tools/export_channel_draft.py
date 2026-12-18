"""Make a concrete, local release-channel draft; does not push/upload/publish anything."""
from pathlib import Path
import hashlib,json,re,shutil
ROOT=Path(__file__).resolve().parents[1]
def main():
 build=json.loads((ROOT/'reports/BUILD_RESULT.json').read_text('utf-8'));dist=Path(build['apk']).parent;out=dist/'release-channel-draft'
 if out.exists(): shutil.rmtree(out)
 out.mkdir(exist_ok=True)
 manifest=json.loads((ROOT/'app/src/main/assets/patch/manifest.json').read_text('utf-8'))
 local_pkg=json.loads((ROOT/'reports/LOCAL_PACKAGE.json').read_text('utf-8'))
 base='https://github.com/Airbone2107/AzurPromiliaVietnameseTranslation/releases/download/v1.1.1.15.1/'
 pkg_name=Path(local_pkg['file']).name
 files=[]
 for f in manifest['files']:
  entry=dict(path=f['relative'],size=f['candidateSize'],sha256=f['candidateSha256'],original_size=f['originalSize'],original_sha256=f['originalSha256'],asset_platform='android',patch_sha256=f['patchSha256'],patch_size=f['patchSize'])
  if f.get('tier'): entry['tier']=f['tier']
  if f.get('allowedCurrentSha256'): entry['allowed_current_sha256']=f['allowedCurrentSha256']
  files.append(entry)
 package_zip=dict(url=base+pkg_name,size=local_pkg['bytes'],sha256=local_pkg['sha256'])
 patch_mf=dict(platform='android',game_package='com.Yostar.AzurpromiliaJP',client_game_version='*',resource_version=manifest['resourceVersion'],version=manifest.get('version','1.1.1.15'),package_zip=package_zip,files=files)
 if manifest.get('rawResourceVersion') and manifest['rawResourceVersion'] != manifest['resourceVersion']:
  patch_mf['raw_resource_version']=manifest['rawResourceVersion']
 (out/'android_patch_manifest.json').write_text(json.dumps(patch_mf,indent=2),'utf-8')
 sig=(ROOT/'reports/APK_SIGNATURE.txt').read_text('utf-8');cert=re.search(r'Signer #1 certificate SHA-256 digest: ([a-f0-9]+)',sig).group(1)
 channel=dict(platform='android',variant='localadb',application_id=build['package'],version_code=build['versionCode'],version_name=build['versionName'],apk_url=base+Path(build['apk']).name,size=build['bytes'],sha256=build['sha256'],signing_cert_sha256=cert)
 (out/'android_localadb_launcher.json').write_text(json.dumps(channel,indent=2),'utf-8')
 shutil.copy2(ROOT/'app/src/main/assets/ui/notifications.json',out/'notifications.json')
 (dist/'SHA256SUMS.txt').write_text(build['sha256']+'  '+Path(build['apk']).name+'\n'+local_pkg['sha256']+'  '+pkg_name+'\n','utf-8')
 (out/'DRAFT_STATUS.json').write_text(json.dumps(dict(published=False,repository='Airbone2107/AzurPromiliaVietnameseTranslation',releaseTagPlaceholder='v1.1.1.15.1',urlsAreUnpublishedDrafts=True,officialGameMetadataProvided=False,requiresGithubReleaseAssets=True,notificationsTarget='launcher/notifications.json'),indent=2),'utf-8')
 (out/'README.txt').write_text('LOCAL DRAFT - NOT PUBLISHED\n\nAPK and the release assets in this folder are prepared for review only. No GitHub file or release was created.\nPublish the APK plus .xorp files and both Android JSON assets into one release after choosing a final tag and updating all URLs. Put notifications.json at launcher/notifications.json on the configured branch.\nThe repository currently only has cn_jp_vi_corpus.json. It does not yet provide an Android release contract.\nNo official_android.json is generated: current Android official-server metadata has not been identified/verified. Do not copy PC versions or infer game versions from translation-corpus commits.\n','utf-8')
 print(out)
if __name__=='__main__':main()
