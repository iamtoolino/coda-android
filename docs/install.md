# Install Coda

## You need

- A phone, foldable or tablet with Android 16 (API 36) or newer and an arm64 processor.
- A Navidrome server, or another server with the OpenSubsonic API, that the phone can reach.

## Install

1. Download the APK from the [latest release](https://github.com/iamtoolino/coda-android/releases/latest).
2. Open it on the phone, and allow your browser or file manager to install apps when Android asks.
3. Open Coda and enter your server's address, user name and password.

You can leave out `https://`. Coda tries the secure connection first ([how it decides](rules/connection.md#signing-in)).

If your server uses your own certificate authority, add its certificate to Android's user certificates first.

## Update

Install the new APK over the old one. Your sign-in, settings and music stay.

An earlier prototype of Coda has a different app id and can't be updated to this app. Uninstall the prototype and
install Coda fresh.

## Android Auto

Android Auto hides apps that don't come from a store. To show Coda in the car:

1. In the Android Auto settings on the phone, tap the version entry several times to turn on developer mode.
2. In the menu, open the developer settings and turn on **Unknown sources**.
3. Turn Coda on in the list of car apps.

## Good to know

- If Android Auto plays sound over the cable, it pauses the music when it connects. Press Play once.
- Samsung phones hide a paused player after about a minute. The Play button of a headset or the car still
  resumes it.
