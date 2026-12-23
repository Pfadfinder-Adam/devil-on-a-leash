Up: [README.md](README.md)

# It gets up with your phone

**What you see.** You switch the phone on and do not open Instagram.

**What it means.** Two parts of the app ask Android to start them when the phone starts: one for notifications, one for error reports. One more can be switched on by the app itself.

**What DOL does.** Has no such parts, and cuts its connections when you leave it.

<details>
<summary>Show more: where it was seen</summary>

Instagram for Android 460.0.0.45.74, read on 23 December 2026. Anyone can check: look for BOOT_COMPLETED in AndroidManifest.xml with APK Analyzer. Many apps with notifications do this.

</details>
