# Publishing to the VS Code Marketplace

## Prerequisites

- Node.js installed
- JDK 21+ (to build the index service JAR)
- A Microsoft account

## 1. Create a Publisher Account

1. Go to https://marketplace.visualstudio.com/manage
2. Sign in with a Microsoft account
3. Create a publisher with ID `hybris-tools` (must match the `publisher` field in `package.json`)

## 2. Create a Personal Access Token (PAT)

1. Go to https://dev.azure.com
2. User Settings > Personal Access Tokens > New Token
3. Set **Organization** to **All accessible organizations**
4. Set **Scopes** to **Marketplace > Manage**
5. Copy the token (you won't see it again)

## 3. Login

```bash
npx @vscode/vsce login hybris-tools
```

Paste the PAT when prompted.

## 4. Build and Publish

```bash
# Build the index service fat JAR
cd hybris-index-service
./gradlew build

# Build and publish the extension (prepackage script bundles the JAR automatically)
cd ../hybris-vscode
npm install
node esbuild.js
npx @vscode/vsce publish --allow-missing-repository
```

To publish with a version bump:
```bash
npx @vscode/vsce publish patch --allow-missing-repository   # 0.1.0 → 0.1.1
npx @vscode/vsce publish minor --allow-missing-repository   # 0.1.0 → 0.2.0
npx @vscode/vsce publish major --allow-missing-repository   # 0.1.0 → 1.0.0
```

Or set the version manually in `package.json` and run `npx @vscode/vsce publish --allow-missing-repository`.

## 5. Verify

The extension should appear at:
```
https://marketplace.visualstudio.com/items?itemName=hybris-tools.hybris-vscode
```

## Optional: Remove the --allow-missing-repository Flag

Add a `repository` field to `package.json`:

```json
"repository": {
  "type": "git",
  "url": "https://github.com/your-org/hybris-claude-plugin"
}
```

Then you can publish without the flag.

## Optional: Add an Icon

Add a 128x128 PNG icon and reference it in `package.json`:

```json
"icon": "resources/icon.png"
```

## VSIX Size

The marketplace limit is 200MB per VSIX. The bundled index service JAR is ~30MB, well within bounds. Many popular extensions (Java, C++, Python) ship at 50-100MB.
