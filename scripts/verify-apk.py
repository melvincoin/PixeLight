"""Verify the merged manifest and the actual APK with Android SDK tools."""

import argparse
import os
from pathlib import Path
import re
import subprocess
import xml.etree.ElementTree as ET
from zipfile import ZipFile

PACKAGE = "nl.linkedtoday.pixellight"
ANDROID = "{http://schemas.android.com/apk/res/android}"
PERMISSIONS = {
    "android.permission.PACKAGE_USAGE_STATS",
    "android.permission.FOREGROUND_SERVICE",
    "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
    "android.permission.POST_NOTIFICATIONS",
    "android.permission.RECEIVE_BOOT_COMPLETED",
    "moe.shizuku.manager.permission.API_V23",
    f"{PACKAGE}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}


def require(condition, message):
    if not condition:
        raise SystemExit(message)


def verify_manifest(root):
    require(root.get("package") == PACKAGE, "Unexpected application ID")
    permissions = {
        child.get(ANDROID + "name")
        for child in root
        if child.tag.startswith("uses-permission")
    }
    require(permissions == PERMISSIONS, f"Unexpected permissions: {sorted(permissions ^ PERMISSIONS)}")
    app = root.find("application")
    require(app.get(ANDROID + "allowBackup") == "false", "Application backup must be disabled")
    require(app.get(ANDROID + "dataExtractionRules"), "Missing data extraction rules")
    provider = app.find("provider[@android:name='rikka.shizuku.ShizukuProvider']", {"android": ANDROID[1:-1]})
    require(provider is not None, "Missing Shizuku provider")
    require(provider.get(ANDROID + "authorities") == f"{PACKAGE}.shizuku", "Wrong Shizuku authority")
    require(provider.get(ANDROID + "permission") == "android.permission.INTERACT_ACROSS_USERS_FULL",
            "Shizuku provider permission missing")
    for service, permission in {
        "NotificationTrigger": "BIND_NOTIFICATION_LISTENER_SERVICE",
        "HiLightTile": "BIND_QUICK_SETTINGS_TILE",
        "ShizukuRecoveryJob": "BIND_JOB_SERVICE",
    }.items():
        require(any(node.get(ANDROID + "name") == f"{PACKAGE}.{service}"
                    and node.get(ANDROID + "permission") == "android.permission." + permission
                    for node in app.findall("service")), f"Missing or unprotected service: {service}")
    return permissions


def run(tool, *args):
    return subprocess.check_output([str(tool), *map(str, args)], text=True, encoding="utf-8")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("manifest", type=Path)
    parser.add_argument("--unsigned", action="store_true")
    args = parser.parse_args()
    sdk = Path(os.environ["ANDROID_HOME"])
    tools = sdk / "build-tools" / "36.1.0"
    aapt2 = tools / ("aapt2.exe" if os.name == "nt" else "aapt2")
    suffix = ".bat" if os.name == "nt" else ""
    command_tools = sdk / "cmdline-tools"
    candidates = [command_tools / "latest", *sorted(command_tools.iterdir(), reverse=True)]
    analyzer = next(path for folder in candidates
                    if (path := folder / "bin" / f"apkanalyzer{suffix}").is_file())
    signer = tools / f"apksigner{suffix}"

    verify_manifest(ET.parse(args.manifest).getroot())
    packaged = ET.fromstring(run(analyzer, "manifest", "print", args.apk))
    permissions = verify_manifest(packaged)
    require(packaged.find("uses-sdk").get(ANDROID + "minSdkVersion") == "37", "Unexpected minSdk")
    require(packaged.find("uses-sdk").get(ANDROID + "targetSdkVersion") == "37", "Unexpected targetSdk")
    properties = Path(__file__).resolve().parents[1] / "gradle.properties"
    source = properties.read_text(encoding="utf-8")
    version = re.search(r"^pixelight.versionName=(.+)$", source, re.M).group(1)
    code = re.search(r"^pixelight.versionCode=(\d+)$", source, re.M).group(1)
    require(packaged.get(ANDROID + "versionName") == version
            and packaged.get(ANDROID + "versionCode") == code, "Unexpected APK version")
    with ZipFile(args.apk) as archive:
        require(archive.testzip() is None, "Corrupt APK")
    dex = run(analyzer, "dex", "packages", "--defined-only", args.apk)
    class_names = {line.split()[-1] for line in dex.splitlines() if line.split()}
    for entrypoint in ("core.AdbHelper", "HiLightUserService"):
        require(f"{PACKAGE}.{entrypoint}" in class_names,
                f"Missing DEX entry point: {entrypoint}")
    if args.unsigned:
        result = subprocess.run([signer, "verify", args.apk], capture_output=True, text=True)
        require(result.returncode == 1 and "Missing META-INF/MANIFEST.MF" in result.stderr,
                "Expected an unsigned release APK")
    else:
        icon = run(aapt2, "dump", "xmltree", args.apk, "--file", "res/mipmap-anydpi-v26/ic_pixelight.xml")
        require(all(f"E: {name} " in icon for name in ("adaptive-icon", "background", "foreground", "monochrome")),
                "Missing adaptive or monochrome icon")
        print(run(signer, "verify", "--verbose", args.apk).strip())
    print(f"{PACKAGE} {version} ({code})")
    print("\n".join(sorted(permissions)))


if __name__ == "__main__":
    main()
