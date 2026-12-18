"""Exercise the APK's actual install scripts with stub managers and an isolated ROM."""
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile
from io import BytesIO
from hashlib import sha256
import os, subprocess, sys, shutil
import xml.etree.ElementTree as ET

repo = Path(__file__).resolve().parents[1]
apk = Path(sys.argv[1]) if len(sys.argv) > 1 else repo / 'android/app/build/outputs/apk/release/app-release.apk'
with ZipFile(apk) as app:
    payload = app.read('assets/font-settings.zip')
    install = app.read('assets/install-core.sh').decode()
    status = app.read('assets/core-status.sh').decode()
    assert not any('webroot' in name or 'cgi-bin/' in name for name in app.namelist())
    for asset in (repo/'android/app/src/main/assets').rglob('*'):
        if asset.is_file():
            assert app.read('assets/'+str(asset.relative_to(repo/'android/app/src/main/assets'))) == asset.read_bytes()

with TemporaryDirectory() as work, ZipFile(BytesIO(payload)) as core:
    root = Path(work)
    adb = root/'adb'
    old = adb/'modules/font-settings'
    mod = adb/'modules_update/font-settings'
    rom = root/'rom'
    shutil.copytree(repo/'tests/fontconfig-fixture', rom)
    env = dict(os.environ, FONT_CONFIG_ROOT=str(rom), MODPATH=str(mod))
    for name in core.namelist():
        assert 'webroot' not in name and not name.endswith('.apk')
        if not name.endswith('/'):
            assert core.read(name) == (repo/'font-settings'/name).read_bytes(), name
    def isolated(src):
        return src.replace('/data/adb', str(adb)).replace('$(id -u)', '0').replace('/proc/${1:-1}/root',str(rom)).replace('$(pidof system_server)', '1')
    def run(script, *args, data=b'', ok=True):
        out = subprocess.run(['sh','-c',script,'test',*args], env=env, input=data, capture_output=True)
        assert (out.returncode == 0) == ok, (out.returncode,out.stdout,out.stderr)
        return out.stdout.decode()
    def probe():
        return dict(line.split('=',1) for line in run(isolated(status)).splitlines() if '=' in line)
    def prepare():
        core.extractall(mod)
        for path in mod.rglob('*.sh'):
            path.write_text(isolated(path.read_text()))
            path.chmod(0o755)
        run('''ui_print() { echo "$@"; }
getprop() { echo 37; }
abort() { echo "$@"; exit 1; }
set_perm_recursive() { :; }
set_perm() { :; }
. "$MODPATH/customize.sh"''')
        for path in (mod/'system').rglob('*.xml'): ET.parse(path)
    adb.mkdir()
    stub = adb/'ksud'
    stub.write_text('#!/bin/sh\n[ "$1 $2" = "module install" ] && sha256sum "$3"\n')
    stub.chmod(0o755)
    assert probe()['state']=='missing'
    digest = sha256(payload).hexdigest()
    for name, tool in [('KernelSU','ksud'), ('KernelSU-bin','ksu/bin/ksud'), ('APatch','apd'), ('APatch-bin','ap/bin/apd')]:
        path = adb/tool
        path.parent.mkdir(parents=True,exist_ok=True)
        if path != stub: shutil.copy2(stub,path)
        assert digest in run(isolated(install),name,str(len(payload)),digest,data=payload)
    # Never resolve a real Magisk executable in a host-side test.
    magisk = isolated(install).replace('magisk --install-module', 'test_magisk --install-module')
    assert digest in run('test_magisk() { [ "$1" = --install-module ] && sha256sum "$2"; }\n'+magisk,'Magisk',str(len(payload)),digest,data=payload)
    run(isolated(install),'KernelSU',str(len(payload)),digest,data=payload[:50],ok=False)
    run(isolated(install),'KernelSU',str(len(payload)),'0'*64,data=payload,ok=False)
    assert not list(adb.glob('font-settings-install.*'))
    prepare()
    assert probe()['state']=='staged'
    run(isolated(install),'KernelSU',str(len(payload)),digest,ok=False)
    old.parent.mkdir(parents=True, exist_ok=True)
    mod.rename(old)
    assert probe()['state']=='active'
    (old/'disable').touch(); assert probe()['state']=='disabled'; (old/'disable').unlink()
    (old/'remove').touch(); assert probe()['state']=='removing'; (old/'remove').unlink()
    # Make the old library small and include the eighth slot. Empty Latin list
    # must stay empty even though a legacy slot exists in the package.
    names = [f'FontSettingChinese-{i}.ttf' for i in range(1,9)]
    for slot in names: (old/'system/fonts'/slot).write_bytes(slot.encode())
    (old/'data/chinese.list').write_text(''.join(f'{name} 0 Zm9udA==\n' for name in names))
    (old/'data/western.list').write_text('')
    (old/'data/western.size').write_text('85\n')
    (old/'data/chinese.weight').write_text('550\n')
    (old/'data/fallback').write_text('1\n')
    shutil.copy2(rom/'system/etc/fonts.xml',rom/'system/etc/font_fallback.xml')
    prepare()
    assert (mod/'data/western.list').stat().st_size == 0
    assert (mod/'data/western.size').read_text().strip() == '85'
    assert (mod/'data/chinese.weight').read_text().strip() == '550'
    assert 'FontSettingChinese-8.ttf' in (mod/'system/etc/font_fallback.xml').read_text()
    def ctl(*args,ok=True): return run('sh "$MODPATH/tools/fontctl.sh" "$@"',*args,ok=ok)
    assert 'ok=reorder' in ctl('reorder','chinese',*reversed(names))
    assert 'chinese_font_1=FontSettingChinese-8.ttf' in ctl('status')
    ctl('reorder','chinese',*names[:-1],ok=False)
    font=core.read('system/fonts/FontSettingWestern.ttf')
    size=str(len(font))
    ctl('begin','western',size)
    run('cat > "$MODPATH/data/.western.upload"',data=font)
    assert 'ok=commit' in ctl('commit','western',size,'1','Zm9udA==')
    assert (mod/'system/fonts/FontSettingWestern-1.ttf').read_bytes() == font
    assert 'ok=remove' in ctl('remove','western','FontSettingWestern-1.ttf')
    assert 'FontSettingWestern' not in (mod/'system/etc/fonts.xml').read_text()
    print('Single APK: payload, CLI routing, integrity checks, lifecycle, migration, OTA, 8-slot sort and binary upload passed')
