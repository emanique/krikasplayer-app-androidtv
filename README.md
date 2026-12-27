<p align="center">
  <img src=".github/readme/banner.png" alt="KriKas Player Android TV App" width="100%">
</p>

<p align="center">
  <a href="https://github.com/emanique/krikasplayer-app-androidtv/releases/latest"><img alt="Latest version" src="https://img.shields.io/github/v/release/emanique/krikasplayer-app-androidtv?style=for-the-badge&label=version&color=be185d"></a>
  <img alt="Android TV 7.0+" src="https://img.shields.io/badge/Android_TV-7.0%2B-334155?style=for-the-badge&logo=android&logoColor=white">
  <img alt="Kotlin Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack_Compose-334155?style=for-the-badge&logo=kotlin&logoColor=white">
  <img alt="Player ExoPlayer + MPV" src="https://img.shields.io/badge/Player-ExoPlayer_%2B_MPV-334155?style=for-the-badge">
</p>

<p align="center">
  <a href="https://github.com/emanique/krikasplayer-central-server">🟣 Central Server</a> ·
  <a href="https://github.com/emanique/krikasplayer-app-windows">🔵 Windows App</a> ·
  <a href="https://github.com/emanique/krikasplayer-app-android">🟢 Android App</a> ·
  <b>🩷 Android TV App</b> ·
  <a href="https://github.com/emanique/stremio-native-local-server">🟠 Local Server</a>
</p>

**A native player for TVs and TV boxes, compatible with Stremio accounts and add-ons**, in Kotlin and Jetpack Compose, with a streaming server written in Rust inside the app.

> **🇵🇹 Português:** app nativa para Android TV e boxes, compatível com contas e addons da Stremio, com servidor próprio incluído. Também funciona com o servidor central na rede de casa: em Settings → Streaming Server, carregue em “Search for servers on the network”. Os addons dele (MyPlaylist, Central Subtitle e IPTV) instalam-se sozinhos.

## ✨ Features

| | |
| --- | --- |
| 🛋️ **Made for the TV** | Menus, search, details and player follow the remote control |
| 📅 **Calendar** | New episodes of the series in your library, month by month |
| 🎬 **Two players** | ExoPlayer and MPV, with hardware decoding |
| ⭐ **Featured now** | A highlight at the top of Home, as in the other apps |
| 🎞️ **MyPlaylist** | The films kept by the chosen server, as a catalogue in every account and profile |
| ▶️ **Continue Watching** | Opens the source the server already has, also for a film started on another device (central server 1.0.8 or newer) |
| 📡 **Live TV** | The IPTV channels of the central server, with their guide |
| 💬 **Subtitles** | Size, colours and position, and live Portuguese ones made by the central server |
| 👥 **Profiles** | Those of the account; sub-profiles get the add-ons of the main one and keep their own |
| 📊 **Server Config** | Dashboard, cache and settings of the server, without leaving the app |

## 🧰 Add-ons that come with the server

The central server brings its own add-ons, in the format of Stremio. The apps and the web player ask it which ones it has and install them by themselves: there is no address to copy. They sit beside the add-ons of your account, which stay as they are.

| Add-on | What it gives you | Where it shows up |
| --- | --- | --- |
| 🎞️ **MyPlaylist** | The films and series the server already has, ready to play without looking for a source again | A catalogue in Home and Discover |
| 💬 **Central Subtitle** | Portuguese subtitles made from English films: live while you watch, or for the whole film. Also the subtitles you upload | The subtitle menu of the player |
| 📡 **IPTV** | The live channels of your own lists, with their programme guide | Discover, with one entry for each list and its groups as a filter |

<details>
<summary><b>📡 More about IPTV</b> (central server 1.0.9 or newer)</summary>

- **Your lists:** an M3U link, an M3U file or an Xtream account. The guide comes with the list, or from an XMLTV address of your choice.
- **Your order:** hide groups or channels, rename them and put the favourites first.
- **Private:** the address and the account stay on the server. The players only ever talk to it.
- **One connection for each channel:** several people on the same channel count as one for the provider, and the connection closes soon after the last one leaves.
- **Original quality:** the channel is only converted when the player cannot show it as it comes.
- **Where to set it up:** in the web player, **Settings → Server Config → IPTV**. After that you can watch in all the apps, from Windows 1.1.4 and Android 1.3.5 on.

No channels or lists are included: a new installation starts empty.

</details>

## 🧩 The KriKas Player ecosystem

Five repositories, one system. The shared engine keeps its old name, Stremio Native Local Server. Each app works alone with the server it has inside, or together with the central server of the house. The highlighted box is this repository.

```mermaid
flowchart TB
    subgraph screens["📺 Where you watch"]
        direction LR
        win["🔵 Windows App"]
        phone["🟢 Android App"]
        tv["🩷 Android TV App"]
        web["🌐 Any browser"]
    end
    central["🟣 Central Server<br/>films, live TV, subtitles,<br/>web player, conversion"]
    local["🟠 Local Server<br/>shared streaming engine"]

    win & phone & tv -->|"home network"| central
    web -->|"web player"| central
    local -.->|"built into"| win & phone & tv
    local -.->|"base of"| central

    style central fill:#7c3aed,color:#ffffff,stroke:#7c3aed,stroke-width:1px
    style win fill:#1d4ed8,color:#ffffff,stroke:#1d4ed8,stroke-width:1px
    style phone fill:#15803d,color:#ffffff,stroke:#15803d,stroke-width:1px
    style tv fill:#be185d,color:#ffffff,stroke:#facc15,stroke-width:5px
    style local fill:#c2410c,color:#ffffff,stroke:#c2410c,stroke-width:1px
    style web fill:#475569,color:#ffffff,stroke:#475569
```

Solid lines are used while you watch; dotted lines are code shared when each project is built.

| Repository | What it does |
| --- | --- |
| 🟣 [Central Server](https://github.com/emanique/krikasplayer-central-server) | Keeps the films on one computer and serves them to the whole house, with a web player for any browser |
| 🔵 [Windows App](https://github.com/emanique/krikasplayer-app-windows) | Desktop app for Windows 10 and 11 |
| 🟢 [Android App](https://github.com/emanique/krikasplayer-app-android) | App for phones and tablets |
| 🩷 **Android TV App** (this one) | App for TVs and TV boxes, used with the remote control |
| 🟠 [Local Server](https://github.com/emanique/stremio-native-local-server) | The streaming engine: inside the three apps, and the base of the central server |

### What each screen can do

| | 🔵 Windows | 🟢 Android | 🩷 Android TV | 🌐 Web player |
| --- | :---: | :---: | :---: | :---: |
| Works without a central server | ✅ | ✅ | ✅ | |
| Finds the central server on the network | ✅ | ✅ | ✅ | comes from it |
| MyPlaylist: the films the server keeps, in every account | ✅ | ✅ | ✅ | ✅ |
| Continue Watching uses the source the server already has | ✅ | ✅ | ✅ | ✅ |
| Live TV with programme guide (IPTV) | ✅ | ✅ | ✅ | ✅ |
| Installs the add-ons of the server by itself | ✅ | ✅ | ✅ | ✅ |
| Server Config: dashboard, cache and settings | ✅ | ✅ | ✅ | ✅ |
| Server Config: IPTV lists | | | | ✅ |
| Live Portuguese subtitles, made by the central server | ✅ | ✅ | ✅ | ✅ |
| Video converted by the central server when needed | ✅ | ✅ | ✅ | ✅ |
| Updates | by itself | by itself | by itself | with the server |

## 🚀 Install

1. On the TV, open the browser or an app such as Downloader and go to [the latest release](https://github.com/emanique/krikasplayer-app-androidtv/releases/latest).
2. Get the APK for your device:

   | File | For |
   | --- | --- |
   | `…-armeabi-v7a-release.apk` | 32-bit boxes, such as the Xiaomi Mi Box |
   | `…-arm64-v8a-release.apk` | 64-bit boxes and TVs |

3. Open it. Android asks once for permission to install apps from that source.
4. Sign in with your Stremio account.

> [!NOTE]
> The app looks for new versions in the releases of this repository, and Android asks you to confirm each one.

## 🔁 Coming from Stremio Native

KriKas Player is the new name of Stremio Native. The installed app offers this version as an update, and keeps the account and the settings.

## 🔗 Use it with the central server

A new installation uses the server inside the app, so there is nothing to set up. To share one library between all your screens:

1. Install the [Central Server](https://github.com/emanique/krikasplayer-central-server) on a computer that stays on.
2. In the app, open **Settings → Streaming Server** and press **Search for servers on the network**, or type the address.
3. Choose the server that was found. The one inside the app then stays off.

## 🛠️ Build

Needs JDK 21 and the Android SDK (platform 37, NDK 29.0.13846066).

```bash
git clone --recurse-submodules https://github.com/emanique/krikasplayer-app-androidtv
cd krikasplayer-app-androidtv
.github/scripts/get-server.sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

`get-server.sh` downloads the server already compiled from the [Local Server](https://github.com/emanique/stremio-native-local-server), in the version written in `server.txt`. Without it, a new install stops at "stream_server JNI library is unavailable".

| Path | |
| --- | --- |
| `app/` | The app, with the same code as the [Android App](https://github.com/emanique/krikasplayer-app-android) |
| `server.txt` | The version of the streaming server |
| `streamio-core-kotlin/` | Kotlin bridge to the Stremio core (submodule) |
| `third_party/mpv-android-lib/` | MPV for Android, see its LICENSE |

### Publish a version

Pushing a tag `vX.Y.Z` builds the app and publishes the signed APKs. It needs three repository secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD` (of the keystore and of the key) and `ANDROID_KEY_ALIAS`.

## 📄 Credits

Based on [Stremio Mobile for Android](https://github.com/stremio-native/stremio-android) by Matthew Shaji (perpetus), whose history is kept in this repository.

---

<p align="center"><sub>Independent community project, compatible with Stremio but not affiliated with or endorsed by it. Stremio is a trademark of its owner.</sub></p>
