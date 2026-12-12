# BerettaCommitTool3 実装プロンプト

このリポジトリで作業する Codex は、以下をプロジェクトの開発指示と仕様として扱ってください。実装前に `specification/` の各ファイルを読み、既存コードを確認してください。仕様にある既存画面や機能を壊さず、変更内容に合わせて関連するテストと Maven 設定を更新してください。

## プロジェクト

- JavaFX 27 を使うデスクトップ GUI アプリ。
- Maven でビルド・実行する。
- Maven 座標は `com.slmails.jeisi:BerettaCommitTool3`。
- `App.java` が起動クラスで、メインウィンドウを表示する。
- 画面構造は FXML、デザインは CSS に記述する。
- JUnit 5 の単体テストと TestFX の GUI テストを用いる。
- SnakeYAML を使って YAML 設定を読み書きする。読み込みには安全な Constructor を使う。
- Java package は `com.slmails.jeisi`。標準 Maven の `src/main/java`、`src/main/resources`、`src/test/java` 配下に配置する。

## メインウィンドウ

- タイトルは `BerettaCommitTool: {現在選択されているディレクトリ}`。
- `BorderPane` の上部に `Change directory`、`Refresh all`、`commit` ボタンを配置する。
- 中央に `SplitPane` を置き、左にリポジトリ一覧、右に `TabPane` を配置する。
- リポジトリ一覧の TableView の id は `RepositoriesListTable`。列は `Chk` と `Repository`。
- 右側のタブは `Status`（id: `StatusPane`）、`Sync`、`Branch`、`CharSet`。
- ディレクトリを変更したらタイトルとリポジトリ一覧を更新する。

## リポジトリ一覧

詳細は specification/repositorieslist.md に記述。

## Git Thread

- 各リポジトリの実行ディレクトリは `{選択ディレクトリ}` と `RepositoryInfo.directory` を結合して解決する。
- 各ディレクトリの `ThreadInfo` はそのディレクトリ用の `Path directory` と `Thread thread` を持ち、コマンドを処理する。
- 呼び出し側はディレクトリと Git コマンドを渡して非同期実行を依頼できる。
- 異なるディレクトリの Git コマンドは並行実行する。
- 同じディレクトリの Git コマンドはキューに登録し、先行コマンド終了後に順番に実行する。同じリポジトリ内でコマンドを同時実行しない。
- コマンドはシェル文字列ではなく引数リストで起動し、終了コードと標準出力・標準エラーを呼び出し元へ返す。
- UI コントロールの更新は JavaFX Application Thread 上で行う。

## Status タブ

- Status タブ内に id `StatusTable` の TableView を置く。列は `X`、`Y`、`File`、`Repository`。初期幅は順に 24、24、120、60。
- `StatusInfo` は `char X`、`char Y`、`String file`、`String repository` を持つ。
- コントローラーは `HashMap<String, ArrayList<StatusInfo>> statusInfoMap` を保持する。キーは `RepositoryInfo.directory`。
- Status タブが選択された時、まだ Status 情報を取得していなければ各リポジトリで `git status -s` を Git Thread に依頼する。
- 実行中は該当する Repository 列の文字色を黄色にし、完了時に黒へ戻す。
- `git status -s` の各出力行について、1文字目を X、2文字目を Y、4文字目以降を file、リポジトリの directory を repository にする。
- 左の選択行に対応する StatusInfo を StatusTable に表示する。複数行が選択されている場合は、各リポジトリの内容を統合して表示する。
- リポジトリ一覧を更新した場合は Status キャッシュを無効化し、次に Status が選択された際に再取得する。

## 設定ファイル

- Unix 系: `~/.config/BerettaCommitTool3/config.txt`
- Windows: `~/AppData/BerettaCommitTool3/config.txt`
- メインウィンドウを開く時に読み込み、閉じる時に書き込む。親ディレクトリがなければ作成する。
- YAML で、現在選択中のディレクトリ、ウィンドウの位置・サイズ、StatusTable の各列幅を保存する。列幅は配列形式。
- 現在のディレクトリの設定値がない場合はホームディレクトリを使う。
- 推奨キー形式: `currentDirectory`, `windowX`, `windowY`, `windowWidth`, `windowHeight`, `statusColumnWidths`。
- 欠落・不正な値があっても安全な既定値を使い、アプリを起動できるようにする。

## 実装と報告

- 仕様の変更があれば FXML、CSS、コントローラー、モデル、設定、テストを必要な範囲で一緒に更新する。
- 変更後は必要な Maven コンパイルやユーザーが求めたテストを実行し、結果と未確認事項を明記する。
- `mvn javafx:run` は JavaFX の画面表示が可能な環境で実行する。
