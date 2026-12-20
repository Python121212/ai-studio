# AI Studio for Android

日本語で気軽に相談できる、シンプルなAndroid向けAIチャットアプリです。

## 使い方

1. GitHubの **Actions → Build Android APK** を開き、成功した実行の **Artifacts → AI-Studio-debug-apk** をダウンロードします。ZIPを展開して `app-debug.apk` をAndroid端末にインストールしてください。提供元不明のアプリのインストール許可が必要な場合があります。
2. アプリ右上の設定からOpenAI APIキーを入力して保存します。ChatGPTのサブスクリプションとは別に、API利用登録・料金が必要です。
3. メッセージを入力して送信します。モデルは設定で変更できます。

APIキーは端末のAndroid Keystoreで保護して保存し、バックアップには含まれません。会話履歴は端末内に保存されます。メッセージは回答のためOpenAI APIへ送信されるため、機密情報の入力には注意してください。APIキーを設定していない場合、AIとの通信は行いません。

## ビルド

Android SDK 35とJDK 17が必要です。

```sh
./gradlew assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`。このAPKはデバッグ署名されており、公開配布用のリリース署名ではありません。

GitHub Actionsはpush、pull request、手動実行でビルドし、APKを30日間アーティファクトとして保存します。
