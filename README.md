# DeckFusion: Handheld Hub & Stream Deck

DeckFusion is a dual-mode system featuring an immersive SteamOS Big Picture styled mobile dashboard and a hardware macro controller ("Stream Deck") that controls your Windows PC.

## Architecture Directory Layout
* `android/` - Kotlin Jetpack Compose Android Application source code.
* `desktop-agent/` - Node.js PC automation agent server.

---

## 1. Running the Host PC Desktop Agent (Windows)

The agent runs natively on Windows and requires zero visual configuration.

### Prerequisites
* **Node.js**: Install Node.js (version 18+ recommended) from [nodejs.org](https://nodejs.org).

### One-Click Execution
1. Navigate to the `desktop-agent` directory.
2. Double-click the **`run-server.bat`** file.
3. The script will automatically install dependencies (`npm install`) on first launch.
4. (Optional) Enter a 16-character secret encryption token, or press **ENTER** to use the default `DeckFusionSecretKey123!`.
5. The server will start and advertise itself on the local network via mDNS automatically.

---

## 2. Compiling and Signing the Android Application

You can build and deploy the Android app from the terminal.

### Prerequisites
* **JDK 17**: Ensure JDK 17 is installed and added to your `PATH`.
* **Android SDK Command Line Tools**: `zipalign` and `apksigner` are required to sign the final binary. They are located inside your Android SDK directory: `C:\Users\<user>\AppData\Local\Android\Sdk\build-tools\<version>\`.

### Step 2.1: Clean and Compile
Open a terminal in the `android` directory and run:

```bash
# Clean the project build directory
./gradlew clean

# Compile the Debug APK (contains debugging flags, no manual signing required)
./gradlew assembleDebug

# Compile the Release APK (unsigned, optimized package)
./gradlew assembleRelease
```

* The compiled Debug APK will be saved to:  
  `android/app/build/outputs/apk/debug/app-debug.apk`
* The compiled Release APK (unsigned) will be saved to:  
  `android/app/build/outputs/apk/release/app-release-unsigned.apk`

### Step 2.2: Align and Sign the Release Binary
To distribute or side-load the release build, it must be aligned and signed. Run these commands from your build-tools directory or add them to your `PATH`:

1. **Optimize alignment**:
   ```bash
   zipalign -v -p 4 android/app/build/outputs/apk/release/app-release-unsigned.apk app-release-aligned.apk
   ```

2. **Generate a local Keystore file** (if you do not have one):
   ```bash
   keytool -genkey -v -keystore my-release-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias my-alias
   ```

3. **Sign the aligned binary**:
   ```bash
   apksigner sign --ks my-release-key.jks --out app-release-signed.apk app-release-aligned.apk
   ```

4. **Verify signature integrity**:
   ```bash
   apksigner verify app-release-signed.apk
   ```

### Step 2.3: Deploy via ADB
Ensure your phone has **USB Debugging** enabled under Developer Options, connect it to your PC, and run:

```bash
# Verify connection
adb devices

# Sideload the Debug APK
adb install -r android/app/build/outputs/apk/debug/app-debug.apk

# Sideload the signed Release APK
adb install -r app-release-signed.apk
```
