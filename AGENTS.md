# AGENTS.md --- プロジェクト開発ルール

## 開発方針
- JavaFX 27 を用いた GUI アプリの作成
- maven を使用してビルド・実行・テストをできるようにする
   - groupId: com.slmails.jeisi
   - artifactId: BerettaCommitTool3
- 画面の構造は FXML に記述
- 画面のデザインは CSS に記述
- JUnit 5 による単体テスト
- TextFX による GUI テスト

## 仕様

### App.java

App.java が起動用ファイル。
App.java はメインウインドウを立ち上げる

### メインウィンドウ

仕様は specification/mainwindow.md に記述。

### Git Thread

仕様は specification/gitthread.md に記述。
