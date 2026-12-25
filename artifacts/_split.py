import hashlib, json, os, shutil
apk = r"D:\work\virtual\build-35107\app\outputs\apk\debug\app-debug.apk"
out = r"D:\work\virtual\artifacts\apk-parts-3.5.107"
if os.path.isdir(out): shutil.rmtree(out)
os.makedirs(out)
raw = open(apk, "rb").read()
# 3.5.101：Gitee 附件不支持 Range，沿用 16MB 小分卷，断点续传最多重下当前 16MB
CH = 16777216
parts = []
for i in range(0, len(raw), CH):
    chunk = raw[i:i+CH]
    name = "apk.part%d" % (i // CH)
    open(os.path.join(out, name), "wb").write(chunk)
    parts.append({"name": name, "size": len(chunk), "sha256": hashlib.sha256(chunk).hexdigest()})
man = {"versionName": "3.5.107", "versionCode": 399, "file": "app-debug.apk",
       "size": len(raw), "sha256": hashlib.sha256(raw).hexdigest(), "parts": parts}
open(os.path.join(out, "apk-manifest.json"), "w", encoding="utf-8").write(json.dumps(man, ensure_ascii=False, indent=2) + "\n")
print(json.dumps(man, ensure_ascii=False, indent=2))
