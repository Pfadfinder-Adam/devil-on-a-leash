#!/bin/bash
# Builds the app for a real iPhone, without a signature. An installer program or Apple's own tools must sign it before a phone takes it.
# Takes: a Mac with Xcode, xcodegen, node.
# Gives: ios/build/DOL-unsigned.ipa.
# Errors: stops when the build fails or when the extension is missing in the app.
set -euo pipefail
cd "$(dirname "$0")"
rm -rf build/extension build/ipa build/DOL-unsigned.ipa; mkdir -p build/ipa/Payload
node make.js build/extension
xcodegen --spec project.yml
xcodebuild build -project DOL.xcodeproj -target DOL -configuration Release -sdk iphoneos SYMROOT="$PWD/build/ipa/products" OBJROOT="$PWD/build/ipa/objects" \
  CODE_SIGNING_ALLOWED=NO CODE_SIGN_IDENTITY= > build/ipa/build.log 2>&1 || { grep -E "error|failed" build/ipa/build.log | head -30; exit 1; }
cp -R build/ipa/products/Release-iphoneos/DOL.app build/ipa/Payload/
app=build/ipa/Payload/DOL.app
cmp build/extension/rules.json "$app/PlugIns/DOLExtension.appex/rules.json"
cmp build/extension/manifest.json "$app/PlugIns/DOLExtension.appex/manifest.json"
(cd build/ipa && zip -qry ../DOL-unsigned.ipa Payload)
lipo -archs "$app/DOL"; ls -l build/DOL-unsigned.ipa
