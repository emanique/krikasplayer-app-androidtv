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
  <a href="https://github.com/emanique/krikasplayer-local-server">🟠 Local Server</a>
</p>

**A native player for TVs and TV boxes**, in Kotlin and Jetpack Compose, with a streaming server written in Rust inside the app.

> **🇵🇹 Português:** app nativa para Android TV e boxes, com servidor próprio incluído. Também funciona com o servidor central na rede de casa: em Settings → Streaming Server, carregue em “Search for servers on the network”. Os addons dele (MyPlaylist, Central Subtitle e IPTV) instalam-se sozinhos.

> [!IMPORTANT]
> **Do you have version 1.5.1 or older? Version 1.5.2 does not replace it: it installs as a new app, beside the old one.** Do not uninstall the old app before you have signed in on the new one: accounts kept only on this TV or box are deleted with it. Follow [these steps](#-coming-from-an-older-version), only this once.
>
> **🇵🇹 Tem a versão 1.5.1 ou anterior? A 1.5.2 não a substitui: instala-se como app nova, ao lado da antiga.** Não desinstale a antiga antes de entrar na conta na nova: as contas guardadas só nesta TV ou box apagam-se com ela. Siga [estes passos](#-vir-da-151-ou-anterior), só desta vez.

## ✨ Features

| | |
| --- | --- |
| 🛋️ **Made for the TV** | Menus, search, details and player follow the remote control |
| 📅 **Calendar** | New episodes of the series in your library, month by month |
| 🎬 **Two players** | ExoPlayer and MPV, with hardware decoding |
| ⭐ **Featured now** | A highlight at the top of Home, as in the other apps |
| 🎞️ **MyPlaylist** | The films kept by the chosen server, as a catalogue in every account and profile |
| ▶️ **Continue Watching** | Goes on where you stopped, with the same source, also when you started on another device of the account |
| 🧹 **Tidy rows** | Remove a title from Continue Watching by holding OK on the card; live channels have a row of their own |
| 📡 **Live TV** | The IPTV channels of the central server, with their guide in the player; go back in the broadcast and return to live |
| 💬 **Subtitles** | Size, colours and position, and live Portuguese ones made by the central server |
| 👤 **Accounts** | Kept by your own server: there is no outside service. Several main accounts, each with its profiles |
| 👥 **Profiles** | Those of the account; sub-profiles get the add-ons of the main one and keep their own |
| 📊 **Server Config** | Dashboard, cache and settings of the server, without leaving the app |
| 💾 **Little space** | A film larger than the free space still plays. With the cache off, nothing is kept but the position, so you go on from where you stopped |

## 🧰 Add-ons that come with the server

The central server brings its own add-ons. The apps and the web player ask it which ones it has and install them by themselves: there is no address to copy. They sit beside the add-ons of your account, which stay as they are.

| Add-on | What it gives you | Where it shows up |
| --- | --- | --- |
| 🎞️ **MyPlaylist** | The films and series the server already has, ready to play without looking for a source again | A catalogue in Home and Discover |
| 💬 **Central Subtitle** | Portuguese subtitles made from English films: live while you watch, or for the whole film. Also the subtitles you upload | The subtitle menu of the player |
| 📡 **IPTV** | The live channels of your own lists, with their programme guide | Discover, with one entry for each list and its groups as a filter |

<details>
<summary><b>📡 More about IPTV</b></summary>

- **Your lists:** an M3U link, an M3U file or an Xtream account. The guide comes with the list, or from an XMLTV address of your choice.
- **Your order:** hide groups or channels, rename them and put the favourites first.
- **Private:** the address and the account stay on the server. The players only ever talk to it.
- **One connection for each channel:** several people on the same channel count as one for the provider, and the connection closes soon after the last one leaves.
- **Original quality:** the channel is only converted when the player cannot show it as it comes.
- **Where to set it up:** in the web player, **Settings → Server Config → IPTV**. After that you can watch in all the apps.

No channels or lists are included: a new installation starts empty.

</details>

## 🧩 The KriKas Player ecosystem

Five repositories, one system. Each app works alone with the server it has inside, or together with the central server of the house. The highlighted box is this repository.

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
| 🟠 [Local Server](https://github.com/emanique/krikasplayer-local-server) | The streaming engine: inside the three apps, and the base of the central server |

### What each screen can do

| | 🔵 Windows | 🟢 Android | 🩷 Android TV | 🌐 Web player |
| --- | :---: | :---: | :---: | :---: |
| Works without a central server | ✅ | ✅ | ✅ | |
| Finds the central server on the network | ✅ | ✅ | ✅ | comes from it |
| MyPlaylist: the films the server keeps, in every account | ✅ | ✅ | ✅ | ✅ |
| Continue Watching: same source and same minute on any screen of the account | ✅ | ✅ | ✅ | ✅ |
| Continue Watching: remove a title, and a row of its own for live TV | ✅ | ✅ | ✅ | ✅ |
| Accounts and profiles kept by your own server | ✅ | ✅ | ✅ | ✅ |
| Live TV with programme guide (IPTV) | ✅ | ✅ | ✅ | ✅ |
| Installs the add-ons of the server by itself | ✅ | ✅ | ✅ | ✅ |
| Server Config: dashboard, cache and settings | ✅ | ✅ | ✅ | ✅ |
| Server Config: IPTV lists | | | | ✅ |
| Live Portuguese subtitles, made by the central server | ✅ | ✅ | ✅ | ✅ |
| Video converted by the central server when needed | ✅ | ✅ | ✅ | ✅ |
| Updates | by itself | by itself | by itself | with the server |

## 🚀 Install

You need a TV or box with Android TV or Google TV, version 7.0 or newer.

1. On the TV, install a browser or an app such as **Downloader** from the store of the TV.
2. In it, open [the latest release](https://github.com/emanique/krikasplayer-app-androidtv/releases/latest) and download the APK for your device:

   | File | For |
   | --- | --- |
   | `…-armeabi-v7a-release.apk` | 32-bit boxes, such as the Xiaomi Mi Box. If you are not sure, start with this one |
   | `…-arm64-v8a-release.apk` | 64-bit boxes and TVs |

3. Open the file. The first time, Android asks for permission to install apps from that source: allow it, go back and choose **Install**.
4. Open **KriKas Player** and create your account. It is kept in the server you chose, or on the TV itself: there is no outside service.

If Android says that the app is not compatible or was not installed, try the other file.

### ⬆️ Update

**From 1.5.1 or older, see [Coming from an older version](#-coming-from-an-older-version) first.** From 1.5.2 onwards, the app looks for new versions in the releases of this repository and offers them; Android asks you to confirm each one. You can also install the new APK over the old one. The account and the settings stay. **Do not uninstall before updating.**

## 🔁 Coming from an older version

**From 1.5.1 or older:** version 1.5.2 changed the internal name of the app, to `com.krikasplayer.app`, so Android treats it as a new one. This happens only once:

1. Accounts kept only on this TV or box stay in the old app. To take them along, change to a central server in the old app first: it asks whether to bring the library, the add-ons and the profiles.
2. Install the new version, from the offer in the old app or from [the latest release](https://github.com/emanique/krikasplayer-app-androidtv/releases/latest). It appears beside the old one, with the same name.
3. Close the old app, open the new one, choose your server and sign in.
4. Check that your library is there, and only then uninstall the old one. To tell them apart, see the version in the details of each app, in the Android settings.

From then on the app updates over itself, as described above.

### 🇵🇹 Vir da 1.5.1 ou anterior

A versão 1.5.2 mudou o nome interno da app e o Android trata-a como uma app nova. Acontece uma única vez:

1. As contas guardadas só nesta TV ou box ficam na app antiga. Para as trazer, mude primeiro, na app antiga, para um servidor central: ela pergunta se quer levar a biblioteca, os addons e os perfis.
2. Instale a versão nova, pela oferta da app antiga ou pela [última versão](https://github.com/emanique/krikasplayer-app-androidtv/releases/latest). Aparece ao lado da antiga, com o mesmo nome.
3. Feche a antiga, abra a nova, escolha o servidor e entre na conta.
4. Confirme que a biblioteca lá está e só então desinstale a antiga. Para as distinguir, veja a versão nos detalhes de cada app, nas definições do Android.

## 🔗 Use it with the central server

A new installation uses the server inside the app, so there is nothing to set up. To share one library between all your screens:

1. Install the [Central Server](https://github.com/emanique/krikasplayer-central-server) on a computer that stays on.
2. In the app, open **Settings → Streaming Server** and press **Search for servers on the network**, or type the address.
3. Choose the server that was found. The one inside the app then stays off. The app keeps the certificate of that server by itself, and warns you if it ever changes.

## 🗑️ Uninstall

Open the **Settings** of the TV, then **Apps → See all apps → KriKas Player → Uninstall**. The names change a little from one brand to another.

| What | After uninstalling |
| --- | --- |
| The app, the server inside it and its cache | Deleted from the TV or box |
| Accounts and library **kept on the TV or box** | Deleted with the app, and cannot be recovered |
| Accounts and library **kept on a central server** | Stay on that server. Install again, sign in, and they are there |

> [!TIP]
> To keep a library that is only on this TV or box, change to a central server before uninstalling: the app asks whether to bring the library, the add-ons and the profiles. Profiles with a PIN are not brought.

<details>
<summary><b>🇵🇹 Instalar e desinstalar, em português</b></summary>

**Instalar:** na TV, abra a última versão num browser ou na app **Downloader**, descarregue o APK (`armeabi-v7a` para a maioria das boxes de 32 bits, `arm64-v8a` para as de 64) e abra-o. Autorize a instalação a partir dessa origem e escolha **Instalar**.

**Actualizar:** a partir da 1.5.2, a app avisa quando há uma versão nova e actualiza-se por cima.

**Vir da 1.5.1 ou anterior:** siga [estes passos](#-vir-da-151-ou-anterior), uma única vez.

**Desinstalar:** **Definições → Aplicações → Ver todas as aplicações → KriKas Player → Desinstalar**.

O que está guardado só neste aparelho (contas e biblioteca) apaga-se com a app. O que está no servidor central fica lá: basta voltar a instalar e entrar na conta.

</details>

## 🛠️ Build

Needs JDK 21 and the Android SDK (platform 37, NDK 29.0.13846066).

```bash
git clone https://github.com/emanique/krikasplayer-app-androidtv
cd krikasplayer-app-androidtv
.github/scripts/get-server.sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

`get-server.sh` downloads the server already compiled from the [Local Server](https://github.com/emanique/krikasplayer-local-server), in the version written in `server.txt`. Without it, a new install stops at "stream_server JNI library is unavailable".

| Path | |
| --- | --- |
| `app/` | The app, with the same code as the [Android App](https://github.com/emanique/krikasplayer-app-android) |
| `server.txt` | The version of the streaming server |
| `core/` | The Kotlin bridge to the core, already compiled; `core/` also has its source |
| `third_party/mpv-android-lib/` | MPV for Android, see its LICENSE |

### Publish a version

Pushing a tag `vX.Y.Z` builds the app and publishes the signed APKs. It needs three repository secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD` (of the keystore and of the key) and `ANDROID_KEY_ALIAS`.

## 📄 Licences and credits

[Licences and credits](THIRD-PARTY.md).

---

<p align="center"><sub>Independent community project.</sub></p>
