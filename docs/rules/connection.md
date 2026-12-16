# Behaviour rules: sign-in and connection

## Signing in

| ID | Rule |
|---|---|
| BP-C-1 | An address without `http://` or `https://` is tried with https first. |
| BP-C-2 | Coda falls back to http only if https is refused, times out or is clearly answered in plain http. It never falls back after a certificate error, nor for a server that has worked over https until that server is removed from the recent servers. |
| BP-C-3 | Looking for the server sends no credentials. |
| BP-C-4 | Before the first unencrypted sign-in, Coda explains that the connection has no encryption and asks. |
| BP-C-5 | A redirect is followed only on the same host, and never from https to http. |
| BP-C-6 | With a saved sign-in, Coda opens at once and checks it in the background. Only a rejected password asks for a new sign-in. A server that can't be reached doesn't. |

## Waiting for the server

| ID | Rule |
|---|---|
| BP-C-8 | If the next song isn't on the phone and the server doesn't answer, Coda waits at the end of the current song and continues without user action. Media controls show buffering, not an error. |
| BP-C-9 | While waiting, Coda retries after 1, 2, 4, 8, 16 and then every 30 seconds. A network switch retries at once. |
| BP-C-10 | After 10 minutes of waiting, Coda stops retrying on a timer and releases its locks. It tries again on Play, Retry or a real network switch, and then starts by itself when the server answers. |
| BP-C-11 | Pause while waiting cancels the automatic start. Play turns it back on. |
| BP-C-12 | A song that fails three times before any sound, while the server answers, counts as broken (BP-P-6). |

## Offline

| ID | Rule |
|---|---|
| BP-C-20 | One shared connection state drives the library, playback and storage. |
| BP-C-21 | Short interruptions, such as a switch from Wi-Fi to mobile data, change nothing. |
| BP-C-22 | With a network but no answer from the server, Coda offers to switch to offline. It doesn't switch without being asked, except in the car and for voice requests (BP-U-42). |
| BP-C-23 | Coda returns online after two successful answers, so it doesn't flicker. |
| BP-C-24 | A Wi-Fi network without internet access counts as usable, because the server may be on it. A captive portal doesn't. |

## Background work

| ID | Rule |
|---|---|
| BP-C-30 | With the screen off and music playing, requests are bundled at track changes. There are no periodic saves and no "now playing" reports. |
| BP-C-31 | If the server doesn't answer, background requests share one backoff: 30 seconds, doubling up to 10 minutes. A network change or any answer resets it. While a car browses, Coda checks at least once a minute besides. |
| BP-C-32 | About a minute after a pause, Coda releases the stream, its connections and the foreground service. Play continues at the same position. A phone call doesn't count as a pause. |
| BP-C-33 | Small signal changes never cause a request. |
| BP-C-34 | Waveforms and seek bar motion run only while Coda is visible and the screen is on. |
