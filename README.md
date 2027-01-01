# Devil on a Leash (DOL)

*Instagram gets only what you give it.*

An Android app that shows the Instagram website and closes everything else. You can scroll, watch, read, like, comment and write messages.

- **It asks for no rights.** No microphone, no camera, no contacts, no place, no gallery. Only the internet.
- **It answers the cookie window for you** and refuses everything optional.
- **It stops the reports** that say how long you look at a post and where you tap.
- **It closes other addresses.** Facebook, advertising companies and addresses inside your phone cannot be reached from it.
- **Photos only if you want.** Off at first. Switch it on in the menu, and Android lets you choose photos. Instagram gets copies of these photos without place, time, phone model and file name, and sees nothing else of your gallery.
- **It stops when you leave.** The connections are cut, nothing runs in the background.
- **You can hide words.** Posts with your words in the text are covered.
- **It counts.** The bar at the top shows how much was blocked. Tap it for the list and the menu.

No account of ours, no server of ours, no statistics: see [PRIVACY.md](PRIVACY.md).

> DOL is not made by, approved by or connected with Instagram or Meta. Meta can limit or close an account that is used with an app like this. You use it at your own risk.

## Install

Android 10 or newer.

1. Download the newest `.apk` file from [Releases](../../releases) on your phone and open it.
2. Android asks if your browser may install apps. Allow it, then install.
3. Remove the original Instagram app, or at least take away its rights. DOL cannot hold back the original app.

To remove DOL, uninstall it like any app.

**New versions.** DOL does not look for them, because it contacts only Instagram. Two ways to hear of them:

- On this page: *Watch > Custom > Releases*. GitHub then writes to you.
- [Obtainium](https://github.com/ImranR98/Obtainium), a free app that looks at release pages and offers the update. Give it the address of this page.

A new version installs over the old one. Your login and your words stay.

## What it does not do

- Instagram still sees what you search, open, like, write and send, and your internet address.
- The cookies for login stay. Without them you cannot log in.
- No notifications, no calls, no voice messages, no sending of videos.
- The website still sees the size of your screen, the memory and the number of processor cores.
- The word filter reads text. It does not find words that are only spoken or drawn in a video.

## Does it work?

About 1,650 different cases run on copies of pages, and a few checks run against the real website without a login.
They ran in desktop Chromium, not in Android's own web engine.

The website can change any day. `webtest/watch.js` opens it without a login and compares: is the cookie window refused, are the reports stopped, are there new addresses? It cannot see what is behind the login.

Something is broken? Menu > *Does Not Work…*. DOL writes three facts: what does not work, the version of DOL, the version of Android.
You see the text, and you send it yourself. For that you need a GitHub account.

## Did you know?

[Methods of the Instagram app](docs/did-you-know/README.md): 15 short pages, each with its source. Some also show what Meta says and what it leaves out. Some people do not mind them, others do. You decide.

<details>
<summary>For developers</summary>

Java, one library (androidx.webkit).

| Part | What it does |
|---|---|
| GuardProxy.java | the gate: all traffic goes through it, only allowed hosts pass, cut when the app is left |
| HostPolicy.java | allowed hosts, closed hosts, usage report paths |
| Links.java, Steps.java | clean links; what happens when the page wants to go somewhere else |
| Refusals.java | says no to microphone, camera, location, files, new windows |
| PhotoRules.java, PhotoCopy.java, JpegStrip.java, PhotoProvider.java | chosen photos: is it allowed, make a clean copy, hand it to the page |
| WebLocks.java | settings of the web engine, hides the phone model |
| PageScript.java | joins the three page scripts, fills in the words |
| Report.java | the text of *Does Not Work* |
| RestartLimit.java | a page that keeps breaking restarts once a minute at most |
| MainActivity.java | the screen and the menu, joins the parts |
| assets/locks.js, cookies.js, words.js | run before the page: remove sensors and reports, refuse cookies, word filter |

Java files are in `app/src/main/java/app/guard/web/`. Each part starts with a card: Takes, Gives, Errors, Proved by, Not inside.

Build: Android SDK 36, Java 17 or newer, Gradle 8.14. `gradle :app:assembleDebug`
For a signed release: `GUARD_KEYS=<folder with guard.jks and password.txt> gradle :app:assembleRelease`. Never commit the key.

Test: `gradle :app:testDebugUnitTest :app:lintDebug`, then with Node and Playwright `node webtest/filter.test.js`, `node webtest/cookies.test.js`
and `node webtest/many.test.js cookies` (also `locks`, `words`, `reports`). `node webtest/gate.test.js` and `node webtest/watch.js` contact the real website: use them rarely.
`watch.js` works from a home computer. Instagram refuses the computers of GitHub (answer 429), so there is no automatic check here.

Why a gate and not only `shouldInterceptRequest`: Chromium's own guide says that this function is not a reliable lock.
Why addresses inside the phone are closed: Meta's web code reached its apps through them until June 2025 ([Local Mess](https://localmess.github.io/)).

</details>

## License

Copyright (C) 2026-2027 Pfadfinder (Adam). Devil on a Leash is under the [PolyForm Noncommercial License 1.0.0 with Additional Terms](LICENSE). In short:

- You may use, read, change and share it for any noncommercial purpose.
- If you share a changed version, publish its complete source code under the same terms. This also holds for a rewrite in another language.
- Keep the Required Notice lines, say what you changed, and give your version its own name.
- Do not use it to train AI systems. An AI assistant may help you read, change and fork it.

The text in [LICENSE](LICENSE) decides, not this summary. Versions up to 0.6 stay under the MIT License. More: [NOTICE](NOTICE); for AI systems: [AGENTS.md](AGENTS.md).

Parts come from Cookie Away ([MIT](THIRD-PARTY-NOTICES)). Ideas were studied in Nora, GMaps WV, FeurStagram and TrackerControl; no code was copied.
