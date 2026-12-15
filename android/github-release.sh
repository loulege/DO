#!/bin/sh
# 把当前版本发到 GitHub Releases：固定附件 DO-latest.apk / version.json，外加带版本号的包
# 用法：./github-release.sh 3.3 330
set -e
ROOT=$(cd "$(dirname "$0")" && pwd)
VN=$1
VC=$2
TOKEN=${GH_TOKEN:-$(cat /root/workspace/.gh_token 2>/dev/null || true)}
[ -z "$TOKEN" ] && { echo "缺少 GitHub token（环境变量 GH_TOKEN 或 /root/workspace/.gh_token）"; exit 1; }
APK="$ROOT/dist/DO-v$VN.apk"
[ -f "$APK" ] || APK="$ROOT/DO.apk"
python3 - "$TOKEN" "$VN" "$VC" "$APK" "$ROOT" <<'PY'
import sys, json, urllib.request, os, mimetypes

token, vn, vc, apk, root = sys.argv[1:6]
repo = "loulege/DO"
hdr = {"Authorization": "Bearer " + token, "User-Agent": "do", "Accept": "application/vnd.github+json"}

def api(path, method="GET", data=None, raw=False, headers=None):
    h = dict(hdr)
    if headers: h.update(headers)
    body = data if isinstance(data, (bytes, type(None))) else json.dumps(data).encode()
    req = urllib.request.Request("https://api.github.com" + path, data=body, method=method, headers=h)
    r = urllib.request.urlopen(req, timeout=60)
    return r.read() if raw else json.loads(r.read().decode())

tag = "v" + vn
body = "DO %s · DayOrder 日子有序\n\n完整源码与网页版见仓库。\n固件附件：DO-latest.apk / DO-v%s.apk / version.json\n" % (vn, vn)
try:
    rel = api("/repos/%s/releases/tags/%s" % (repo, tag))
    print("release exists", rel["id"])
except Exception:
    rel = api("/repos/%s/releases" % repo, method="POST", data={
        "tag_name": tag, "name": "DO " + vn, "body": body, "draft": False, "prerelease": False})
    print("release created", rel["id"])

rid = rel["id"]
assets = {a["name"]: a["id"] for a in rel.get("assets", [])}

def upload(name, path, mime):
    if name in assets:
        api("/repos/%s/releases/assets/%d" % (repo, assets[name]), method="DELETE")
        print("removed old", name)
    size = os.path.getsize(path)
    url = "https://uploads.github.com/repos/%s/releases/%d/assets?name=%s" % (repo, rid, name)
    req = urllib.request.Request(url, data=open(path, "rb").read(), method="POST", headers={
        "Authorization": "Bearer " + token, "User-Agent": "do",
        "Content-Type": mime, "Content-Length": str(size)})
    r = urllib.request.urlopen(req, timeout=120)
    print("uploaded", name, size)

upload("DO-latest.apk", apk, "application/vnd.android.package-archive")
upload("version.json", os.path.join(root, "..", "doweb", "version.json"), "application/json")
upload("DO-v%s.apk" % vn, apk, "application/vnd.android.package-archive")
print("done")
PY
