#!/usr/bin/env python3
"""Generate APK Shelf metadata from actual signed APKs. Never move or delete APKs."""
import hashlib, json, os, pathlib, re, subprocess, tempfile
from datetime import datetime, timezone

ROOT = pathlib.Path.cwd()
OUT = ROOT / "apk-shelf-catalog.json"
BT = pathlib.Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"

def run(*args):
    return subprocess.check_output([str(a) for a in args], text=True).strip()

def target(name):
    # Distribution channels explicitly distinguished by the publisher.
    if re.match(r"(?i)(Arcade|TorBox)-TV-", name):
        return "tv"
    if re.match(r"(?i)Arcade-Android-", name):
        return "mobile"
    return "any"

def inspect(path, name):
    badging = run(BT / "aapt", "dump", "badging", path)
    package = re.search(r"^package: name='([^']+)' versionCode='(\d+)' versionName='([^']*)'", badging, re.M)
    if not package:
        raise ValueError("Missing package/version metadata")
    label = re.search(r"^application-label:'(.*)'$", badging, re.M)
    minsdk = re.search(r"^sdkVersion:'(\d+)'", badging, re.M)
    abis = re.search(r"^native-code: (.*)$", badging, re.M)
    certs = run(BT / "apksigner", "verify", "--print-certs", path)
    signers = sorted(re.findall(r"Signer #\d+ certificate SHA-256 digest: ([a-fA-F0-9]{64})", certs))
    if not signers:
        raise ValueError("Missing verified certificate")
    with path.open("rb") as f:
        digest = hashlib.file_digest(f, "sha256").hexdigest()
    return dict(package=package[1], versionCode=int(package[2]), versionName=package[3],
                label=label[1] if label else package[1], minSdk=int(minsdk[1]) if minsdk else 1,
                abis=re.findall(r"'([^']+)'", abis[1]) if abis else [],
                signer=",".join(s.lower() for s in signers), sha256=digest, target=target(name))

def product_family(package):
    # These previously published test builds intentionally have different
    # package IDs/signing keys. Only the publisher's explicit map can
    # combine them into one product; install/update checks still use ID + signer.
    if package in {"app.torboxtv", "app.torboxtv.buffstreams", "app.torboxtv.lanfix", "app.torboxtv.stable"}:
        return "torbox-tv", "TorBox TV"
    if package in {"com.familyarcade.platform.hybrid", "com.familyarcade.platform.nativepreview"}:
        return "arcade-android", "Arcade Android"
    if package in {"app.familyarcade.tv", "app.familyarcade.tv.hybrid", "app.familyarcade.tv.nativepreview", "app.familyarcade.tv.hybridnav", "app.familyarcade.tv.hybridfix", "app.familyarcade.tv.hybridcursor"}:
        return "arcade-tv", "Arcade TV"
    return "", ""

def annotate(entries):
    for item in entries.values():
        family, title = product_family(item.get("package", ""))
        if family:
            item["family"], item["product"] = family, title

def git_metadata(path):
    # For an archived rename, follow it back to the last content change,
    # rather than incorrectly treating the move as a new publication.
    data = run("git", "log", "--follow", "--find-renames=100%", "--diff-filter=AM", "-1", "--format=%cI%n%s", "--", path)
    if not data:
        data = run("git", "log", "-1", "--format=%cI%n%s", "--", path)
    return data.split("\n", 1)

def cache_metadata(old, key, path, name):
    prior = old.get(key)
    if prior and prior.get("package") and prior.get("signer"):
        return {k: prior[k] for k in ("package", "versionCode", "versionName", "label", "minSdk", "abis", "signer", "sha256", "target")}
    return inspect(path, name)

def main():
    old = json.loads(OUT.read_text()).get("entries", {}) if OUT.exists() else {}
    entries, failures = {}, []
    files = list(ROOT.glob("*.apk")) + list((ROOT / "archive").rglob("*.apk"))
    for path in sorted(files):
        rel = path.relative_to(ROOT).as_posix()
        if path.is_symlink() or not path.is_file():
            continue
        blob = run("git", "rev-parse", "HEAD:" + rel)
        key = "blob:" + rel + ":" + blob
        dates = git_metadata(rel)
        base = dict(path=rel, name=path.name, size=path.stat().st_size, blob=blob,
                    published=dates[0], notes=dates[1] if len(dates)>1 else "",
                    archive=rel.startswith("archive/"))
        try:
            base.update(cache_metadata(old, key, path, path.name))
        except Exception as exc:
            failures.append(rel)
            print("Metadata unavailable for", rel, type(exc).__name__, flush=True)
        entries[key] = base

    releases = json.loads(run("gh", "api", "--paginate", "--slurp", "repos/" + os.environ["GITHUB_REPOSITORY"] + "/releases?per_page=100"))
    for page in releases:
        for release in page:
            if release["draft"]:
                continue
            assets = json.loads(run("gh", "api", "--paginate", "--slurp",
                                    "repos/" + os.environ["GITHUB_REPOSITORY"] + "/releases/" + str(release["id"]) + "/assets?per_page=100"))
            for asset_page in assets:
                for asset in asset_page:
                    name = asset["name"]
                    checksum = asset.get("digest") or ""
                    if asset["state"] != "uploaded" or not name.lower().endswith(".apk") or not re.fullmatch(r"sha256:[a-f0-9]{64}", checksum):
                        continue
                    key = "release:" + str(asset["id"]) + ":" + checksum[7:]
                    base = dict(name=name, size=asset["size"], published=max(asset["created_at"], release.get("published_at") or asset["created_at"]),
                                notes=(release.get("body") or "")[:2000], archive=False)
                    try:
                        if key in old and old[key].get("package") and old[key].get("signer"):
                            base.update(cache_metadata(old, key, None, name))
                        else:
                            # Reuse inspection of an identical repository file without redownloading.
                            match = next((v for v in entries.values() if v.get("sha256")==checksum[7:]), None)
                            if match:
                                base.update({k:match[k] for k in ("package","versionCode","versionName","label","minSdk","abis","signer","sha256")})
                                base["target"] = target(name)
                            else:
                                with tempfile.TemporaryDirectory() as tmp:
                                    file = pathlib.Path(tmp) / "asset.apk"
                                    subprocess.run(["gh","api","-H","Accept: application/octet-stream",
                                                    "repos/"+os.environ["GITHUB_REPOSITORY"]+"/releases/assets/"+str(asset["id"])],
                                                   stdout=file.open("wb"), check=True)
                                    base.update(inspect(file, name))
                        if base["sha256"] != checksum[7:]:
                            raise ValueError("Release digest mismatch")
                    except Exception as exc:
                        for k in ("package","versionCode","versionName","label","minSdk","abis","signer","sha256","target"):
                            base.pop(k, None)
                        failures.append(name)
                        print("Metadata unavailable for", name, type(exc).__name__, flush=True)
                    entries[key] = base
    annotate(entries)
    OUT.write_text(json.dumps({"schema":1,"entries":entries}, indent=2, sort_keys=True, ensure_ascii=False)+"\n")
    print("Catalog:", len(entries), "entries;", len(failures), "unidentified APKs")
    # Keep an unidentified APK visible rather than hide it or infer a false package.
    if failures:
        print("::warning::APK metadata unavailable for " + ", ".join(failures))

if __name__ == "__main__":
    main()
