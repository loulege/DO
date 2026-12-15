import base64, pathlib
apk = pathlib.Path('DO-latest.apk')
data = base64.b64encode(apk.read_bytes()).decode()
pathlib.Path('apkdata.js').write_text(
    '// 由 make_apkdata.py 自动生成，请勿手改（内容 = DO-latest.apk）\n'
    'export const APK_BASE64 = "' + data + '";\n')
print('apkdata.js', len(data), 'chars')
