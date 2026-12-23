#!/bin/bash
# The whole iPhone check on a Mac: builds the app, turns the extension on in Settings, opens the stand-in pages in Safari.
# Takes: a Mac with Xcode, xcodegen, node. CHANGES THE COMPUTER: /etc/hosts and port 443. Made for a throw-away machine (GitHub), it refuses to run elsewhere.
# Gives: ios/build/results with pictures, logs and result-*.json; exit 0 only when judge.js is content.
set -euo pipefail
[ "${GITHUB_ACTIONS:-}" = true ] || { echo "only for a throw-away machine"; exit 2; }
cd "$(dirname "$0")/.."
out=$PWD/build/results; keys=$PWD/build/keys; mkdir -p "$out" "$keys"
node make.js build/extension
# Test copy only: one more script fills the word list, as the small window of the extension would do.
echo '(globalThis.browser || globalThis.chrome).storage.local.set({ words: "garden" });' > build/extension/test-words.js
node -e 'const f="build/extension/manifest.json",fs=require("fs"),m=JSON.parse(fs.readFileSync(f));m.content_scripts.push({matches:["*://*.instagram.com/setup"],js:["test-words.js"]});fs.writeFileSync(f,JSON.stringify(m))'
xcodegen --spec project.yml
phone_build() { xcodebuild "$1" -project DOL.xcodeproj -scheme DOL -destination "$2" -derivedDataPath build/derived CODE_SIGN_IDENTITY=- "${@:3}"; }
phone_build build-for-testing "generic/platform=iOS Simulator" > "$out/build.log" 2>&1 || { grep -E "error|failed" "$out/build.log" | head -30; exit 1; }
names="www.instagram.com i.instagram.com gateway.instagram.com graph.instagram.com static.cdninstagram.com video.fbcdn.net www.facebook.com connect.facebook.net www.google.com"
echo "127.0.0.1 $names" | sudo tee -a /etc/hosts >/dev/null
openssl req -x509 -newkey rsa:2048 -nodes -days 30 -subj "/CN=DOL test" -keyout "$keys/ca.key" -out "$keys/ca.pem" 2>/dev/null
openssl req -newkey rsa:2048 -nodes -subj "/CN=www.instagram.com" -keyout "$keys/key.pem" -out "$keys/req.pem" 2>/dev/null
openssl x509 -req -in "$keys/req.pem" -CA "$keys/ca.pem" -CAkey "$keys/ca.key" -CAcreateserial -days 30 -out "$keys/cert.pem" \
  -extfile <(echo "subjectAltName=DNS:localhost,DNS:${names// /,DNS:}"; echo "extendedKeyUsage=serverAuth") 2>/dev/null
sudo "$(which node)" test/fake.js "$keys" "$out" > "$out/server.log" 2>&1 &
phone=$(xcrun simctl list devices available -j | node -e 'const d=JSON.parse(require("fs").readFileSync(0)).devices;const v=(k)=>k.match(/iOS-(\d+)-(\d+)/)?.slice(1).map(Number);const k=Object.keys(d).filter((x)=>v(x)&&d[x].length).sort((a,b)=>v(b)[0]-v(a)[0]||v(b)[1]-v(a)[1])[0];const p=d[k].find((x)=>/^iPhone/.test(x.name));console.error(k,p.name);console.log(p.udid)')
xcrun simctl boot "$phone"; xcrun simctl bootstatus "$phone" -b >/dev/null
xcrun simctl keychain "$phone" add-root-cert "$keys/ca.pem"
page() { # page <path> <run>: opens the page and waits for its answer
  xcrun simctl openurl "$phone" "https://www.instagram.com/$1?run=$2" || true
  for _ in $(seq 40); do [ -f "$out/result-$2.json" ] && break; sleep 2; done
  sleep 1; xcrun simctl io "$phone" screenshot "$out/$2.png" >/dev/null 2>&1 || true
}
page test control
# A question about the microphone may still stand on the screen.
xcrun simctl terminate "$phone" com.apple.mobilesafari || true
xcrun simctl install "$phone" build/derived/Build/Products/Debug-iphonesimulator/DOL.app
xcrun simctl launch "$phone" app.guard.safari; sleep 5; xcrun simctl io "$phone" screenshot "$out/app.png" >/dev/null 2>&1 || true
phone_build test-without-building "id=$phone" -resultBundlePath "$out/settings.xcresult" > "$out/settings.log" 2>&1 || { grep -E "error|not found" "$out/settings.log" | head; echo "TURNING ON FAILED"; }
xcrun xcresulttool export attachments --path "$out/settings.xcresult" --output-path "$out/settings" >/dev/null 2>&1 || true
xcrun simctl openurl "$phone" "https://www.instagram.com/setup" || true; sleep 8
page test warm
page cookies cookies
xcrun simctl terminate "$phone" com.apple.mobilesafari || true; sleep 3
page test cold
node test/judge.js "$out"
