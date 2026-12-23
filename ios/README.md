# Devil on a Leash for iPhone

An extension for Safari. It uses the same locks as the Android app, and it reads only instagram.com. Other sites in Safari are not touched.

**There is no ready download yet.** iOS installs only what Apple has signed, and that needs a paid Apple developer account.
If you have a Mac or a signing tool, you can build it yourself (below).

## Turn it on

iOS 18.4 or newer.

1. Delete the Instagram app. DOL cannot hold it back.
2. Settings > Apps > Safari > Extensions > Devil on a Leash: turn it on, set *instagram.com* to *Allow*.
3. Use Instagram in Safari. Do not save it to the Home Screen as a web app: extensions do not run there.
4. Word filter: open the extension in Safari's page menu and type one word per line.

## Different from Android

- Safari itself applies the block rules. There is no gate of our own and no list of what was blocked.
- Frames of other sites are kept out by a script in the page, not by a Safari rule.
- A script that moves an existing frame to another site through `location` is not stopped: a page script cannot do it, and Safari has no rule for it.
- The connection is not cut when you leave Safari.
- A post with a hidden word can show for a moment before it is covered.
- Instagram's outgoing links are not cleaned.

## Tested

In Safari on Apple's iPhone simulator, against a stand-in for Instagram. **Not tested:** the real website on an iPhone, and everything after login.

## Build and test

Node 22. The Xcode project needs a Mac, Xcode 26 and [XcodeGen](https://github.com/yonaskolb/XcodeGen).

| Command | What it does |
|---|---|
| `node ios/make.js ios/build/extension` | makes the extension from the Android version's scripts and address lists |
| `node ios/test/extension.test.js ios/build/extension` | tests it in desktop Chromium (needs Playwright) |
| `cd ios && xcodegen` | makes `ios/DOL.xcodeproj` |
| `ios/ipa.sh` | makes `ios/build/DOL-unsigned.ipa` for a real iPhone; it still needs a signature |
| `ios/test/simulator.sh` | the whole check in the simulator; only on GitHub, because it changes the computer |

| Part | What it does |
|---|---|
| make.js | joins the shared scripts, writes the block rules and the manifest |
| frames.js | keeps frames of other sites empty and stops forms sent into them; Safari's rules cannot |
| extension/ | the small window, the way of the words into the page, icons |
| app/, handler/ | the app that iOS needs around an extension |
| uitest/ | turns the extension on in Settings, like a person |
| test/ | stand-in pages and server, and the judge |
