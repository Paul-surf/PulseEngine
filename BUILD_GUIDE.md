# Building and Testing the Pulse Engine Heart Monitor App

This guide walks you through the steps required to compile, build, and run the Android app locally.

## Prerequisites

1. **Download and Install Android Studio**
   Download the latest version of Android Studio from the [official website](https://developer.android.com/studio).
2. **Java Development Kit (JDK)**
   Android Studio includes an embedded JDK, which is usually sufficient. Our project uses Java 1.8 compatibility.

## Step 1: Open the Project

1. Launch **Android Studio**.
2. On the welcome screen, select **"Open"** (or **File > Open** if you have another project open).
3. Navigate to `x:\Projects\Pulse Engine` and select the `Pulse Engine` folder.
4. Click **OK**.

## Step 2: Sync Gradle

When you open the project for the first time, Android Studio needs to download dependencies and configure the project.
1. Android Studio will usually start syncing automatically.
2. If it does not, or if you see an error about missing dependencies, look for the **"Sync Project with Gradle Files"** button in the top toolbar (it looks like an elephant with a small blue arrow).
3. Wait for the sync to complete. You can monitor the progress in the bottom right corner or the **Build** tab at the bottom.

> **Note**: The very first sync might take a few minutes as it downloads Jetpack Compose and other Android libraries.

## Step 3: Set up a Testing Device

You can test the app on a virtual emulator or a physical Android device.

### Option A: Using a Physical Device (Recommended for Bluetooth)
Testing Bluetooth Low Energy (BLE) for the Garmin HRM requires a physical device.
1. On your Android phone, enable **Developer Options** (Go to Settings > About Phone > Tap "Build Number" 7 times).
2. Go to **Settings > System > Developer Options** and enable **USB Debugging**.
3. Connect your phone to your computer via USB.
4. If prompted on your phone, "Allow USB debugging".

### Option B: Using an Emulator (Good for UI testing)
1. In Android Studio, go to **Tools > Device Manager**.
2. Click **Create Device**.
3. Select a phone profile (e.g., Pixel 7) and click **Next**.
4. Download a system image (API 34 is recommended) and click **Next**, then **Finish**.
5. Click the "Play" button next to your new emulator in the Device Manager to start it.

## Step 4: Build and Run

1. In the top toolbar, ensure **"app"** is selected in the Run Configurations dropdown.
2. Next to it, select your target device (your physical phone or the running emulator).
3. Click the **Run** button (the green "Play" icon, or press `Shift + F10`).
4. Android Studio will compile the code, build the APK, and deploy it to the device.

## Troubleshooting

- **Missing `gradle-wrapper.properties`**: Since we built the skeleton manually, Android Studio will generate the necessary wrapper files automatically when you sync or build the project.
- **SDK not found**: If prompted to set up the Android SDK, follow Android Studio's automated wizard to download the required API level 34 platforms.
