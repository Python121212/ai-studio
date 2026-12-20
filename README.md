# AI Studio for Android

日本語で気軽に相談できる、シンプルなAndroid向けAIチャットアプリです。

## 使い方

1. GitHubの **Actions → Build Android APK** を開き、成功した実行の **Artifacts → AI-Studio-release-signed-apk** をダウンロードします（リリース署名の設定が必要）。ZIPを展開して `app-release.apk` をAndroid端末にインストールしてください。提供元不明のアプリのインストール許可が必要な場合があります。
2. アプリ右上の設定からOpenAI APIキーを入力して保存します。ChatGPTのサブスクリプションとは別に、API利用登録・料金が必要です。
3. メッセージを入力して送信します。モデルは設定で変更できます。

APIキーは端末のAndroid Keystoreで保護して保存し、バックアップには含まれません。会話履歴は端末内に保存されます。メッセージは回答のためOpenAI APIへ送信されるため、機密情報の入力には注意してください。APIキーを設定していない場合、AIとの通信は行いません。

## リリース署名の設定

リリースAPKには所有者が管理する永続的な署名鍵が必要です。署名鍵やパスワードをGitやチャットに載せないでください。鍵は安全な場所にバックアップし、将来の更新でも同じ鍵を使ってください。鍵を紛失すると、通常は同じアプリとして更新できなくなります。既存の公開アプリを更新する場合は、既存の正しい署名鍵を使ってください。Google Play App Signingでは、Play Consoleのアップロード鍵に関する指示も確認してください。

新規の鍵が必要な場合の例（JDKのkeytoolを使い、安全なローカル環境で実行）:

```sh
keytool -genkeypair -v -keystore ai-studio-upload.p12 -storetype PKCS12 \
  -alias ai-studio -keyalg RSA -keysize 3072 -validity 10000
```

対話形式でパスワード等を設定し、キーストアとパスワードを安全に保管してください。PKCS12ではキーパスワードとストアパスワードを同じにします。

GitHubリポジトリの **Settings → Secrets and variables → Actions → New repository secret** で、次の4つを登録します。

| Secret名 | 値 |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | キーストアファイルのBase64（例: `openssl base64 -A -in ai-studio-upload.p12`） |
| `ANDROID_KEYSTORE_PASSWORD` | キーストアのパスワード |
| `ANDROID_KEY_ALIAS` | 鍵のエイリアス（例では `ai-studio`） |
| `ANDROID_KEY_PASSWORD` | 鍵のパスワード |

その後 **Actions → Build Android APK → Run workflow** で対象ブランチを選んで実行してください。pushや手動実行でSecretsが揃っていれば、署名・検証済みAPKが `AI-Studio-release-signed-apk` として30日間保存されます。Secretsが未設定ならリリースAPKは作成されません。pull requestでは署名鍵を使用しません。

### GitHub Releasesへの公開

署名用Secretsを登録後、**Actions → Build Android APK → Run workflow** で `main` ブランチを選び、`publish_release` をオンにして未使用の `release_tag`（例: `v1.0.0`）を指定します。署名と検証に成功した場合に限り、APKを添付したGitHub Releaseを作成します。タグが既に存在する場合は別のバージョンを指定してください。公開はmainからの手動実行に限定されます。

既にデバッグ版をインストールしている場合、署名が異なるため直接上書きできません。リリース版をインストールする前にデバッグ版をアンインストールする必要があり、その際にアプリ内の会話・設定も削除されます。

## ローカルビルド

Android SDK 35とJDK 17が必要です。

```sh
./gradlew assembleDebug
```

リリースビルドは上記4つの値をそれぞれ `ANDROID_KEYSTORE_PATH`（Base64ではなくキーストアのファイルパス）、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD` 環境変数に設定し、`./gradlew assembleRelease` を実行します。APKは `app/build/outputs/apk/release/app-release.apk` に生成されます。

CIではデバッグAPKも作成します。署名設定の検証には使い捨てのテスト鍵を使用し、そのテストAPKは配布しません。
