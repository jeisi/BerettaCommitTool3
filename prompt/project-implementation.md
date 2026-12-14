# BerettaCommitTool3 実装プロンプト

この文書をプロジェクトの開発指示と最新仕様として扱ってください。実装前に既存コードと関連テストを確認してください。`specification/` 内の文書と矛盾がある場合は、この文書を優先してください。仕様を変更した場合は、関連する実装とテストも必要な範囲で更新してください。

## プロジェクト

- JavaFX 27 のデスクトップ GUI アプリ。Maven 座標は `com.slmails.jeisi:BerettaCommitTool3`。
- 起動クラスは `com.slmails.jeisi.App`。画面構造は FXML、デザインは CSS に記述する。
- JUnit 5 と TestFX でテストする。SnakeYAML で YAML 設定を読み書きし、読み込みには安全な Constructor を使う。
- Java package は `com.slmails.jeisi`。標準 Maven の `src/main/java`、`src/main/resources`、`src/test/java` 配下に配置する。
- Java のフィールド・ローカル変数は lowerCamelCase にする。既存 FXML `fx:id` は互換性を保つ。

## メインウィンドウ

- タイトルは `BerettaCommitTool: {現在選択されているディレクトリ}`。
- 中央に `SplitPane` を置き、左にリポジトリ一覧、右に `TabPane` を配置する。
- 左ペインは `VBox` とし、上部の `ToolBar` に `Change directory` ボタンを置き、その下に id `RepositoriesListTable` の TableView を配置する。列は `Chk` と `Repository`。
- 右側のタブは `Status`（id: `StatusPane`）、`Sync`、`Branch`、`CharSet`。
- Status タブ上部の `ToolBar` に `Refresh` と `commit` ボタンを配置する。Branch タブ上部の `ToolBar` には `Refresh` ボタンを配置する。
- ディレクトリを変更したらタイトルとリポジトリ一覧を更新する。

## リポジトリ一覧

- コントローラーは `ArrayList<RepositoryInfo> repositoriesList` を保持する。`RepositoryInfo` は `String directory` と、タブ名ごとの `checked` 状態を持つ。
- 起動時、選択ディレクトリ変更時、一覧更新時に `{選択ディレクトリ}/.git_repositories.lst` を読む。
- ファイルの各非空行から `checked=true` の `RepositoryInfo` を作成し、行の値を `directory` にする。ファイルがなければ `checked=true`, `directory="."` の項目を1件作る。
- 一覧モデルを更新したら `RepositoriesListTable` の項目を更新する。TableView は複数行選択を可能にする。
- チェック列は現在アクティブなタブに対応する `RepositoryInfo.checked` と連動する。`.git_repositories.lst` から読み込んだ直後は各タブでチェック済みとする。チェック状態はタブごとに独立し、タブを切り替えるとそのタブのチェック状態をチェック列に表示する。行選択状態は各タブの表示対象に影響しない。
- チェック状態の変更による TableView の再構築はアクティブなタブに限る。非アクティブなタブは、そのタブがアクティブになった時に最新のチェック状態を反映する。
- `directory` をキーとする `statusInfoMap` の値が存在し、要素数が1以上なら、`repositoryColumn` は太字で `{directory} ({件数})` と表示する。それ以外は directory の文字列を表示する。

## Git コマンド実行

- リポジトリ一覧が更新されたら、各リポジトリに対応する Git コマンド実行管理を用意する。実行ディレクトリは `{選択ディレクトリ}` と `RepositoryInfo.directory` を結合して解決する。
- 呼び出し側は実行ディレクトリと Git コマンドの引数リストを渡し、非同期実行を依頼する。
- 異なるディレクトリのコマンドは並行実行する。同じディレクトリのコマンドはキューに登録し、先行コマンド終了後に順番に実行する。同一ディレクトリでコマンドを同時実行しない。
- シェル文字列ではなく引数リストでプロセスを起動し、終了コードと標準出力・標準エラーを呼び出し元へ返す。
- 非同期処理の結果による UI 更新は JavaFX Application Thread 上で行う。

## Status タブ

- `StatusPane` に id `StatusTable` の TableView を置く。列は `X`、`Y`、`File`、`Repository`。初期幅は順に 24、24、120、60。
- `StatusInfo` は `char x`, `char y`, `String file`, `String repository` を持つ。コントローラーは `HashMap<String, ArrayList<StatusInfo>> statusInfoMap` を持ち、キーは `RepositoryInfo.directory`。
- Status タブ上部の `Refresh` は Status キャッシュをクリアして再取得する。Status タブが選択された時、まだ取得していなければ各リポジトリで `git status -s` を非同期実行する。
- 各出力行の1文字目を X、2文字目を Y、4文字目以降を file とする。repository はリポジトリの directory とする。
- 実行中は該当リポジトリの Repository 列を黄色にし、完了後に黒へ戻す。
- Status タブ用のチェック状態が true のリポジトリの結果を `StatusTable` に統合表示する。チェックボックスを切り替えたら Status タブがアクティブな場合に表示を即時更新する。Status タブが非アクティブな場合は、タブがアクティブになった時に表示を更新する。
- 未チェックのリポジトリの結果も取得してキャッシュし、チェック時に表示できるようにする。取得完了後はチェック済みリポジトリの表示を更新する。
- リポジトリ一覧を更新したら Status キャッシュを無効化し、次回 Status 表示時に再取得する。
- Status 取得完了後のテーブル更新は Status タブがアクティブな場合に行う。

## Branch タブ

- Branch タブに id `BranchTable` の TableView を置く。初期列は `Repository`, `Current Branch`、幅は順に 120, 120。
- `BranchInfo` は `String repository`, `String currentBranch`, `ArrayList<String> otherBranchList`, `ArrayList<String> remoteBranchList` を持つ。コントローラーは `ArrayList<BranchInfo> branchInfoList` を保持する。
- Branch タブ上部の `Refresh` が押された時、Branch タブ用チェック状態が true のリポジトリに対して `git branch -a` を非同期実行する。Branch タブが選択された時も、まだ取得していないチェック済みリポジトリについて同じコマンドを実行する。実行中は該当 Repository 列を黄色にし、完了時に黒へ戻す。
- `BranchTable` には Branch タブ用チェック状態が true で、取得済み情報があるリポジトリだけを表示する。チェックを外すと行を隠し、再びチェックするとキャッシュ済み情報を再表示する。取得時に未チェックだったリポジトリは情報がないため表示しない。後でチェックを付けても自動取得せず、次の `Refresh` 対象になった後に表示する。
- チェック状態の変更ではアクティブなタブの TableView だけを更新する。Branch タブが非アクティブな間の取得完了では BranchTable を再構築せず、Branch タブがアクティブになった時にチェック状態を反映する。
- `* ` で始まる行は2文字目以降を currentBranch とする。`  .* -> .*` に一致する行は無視する。`  remotes/` で始まる行は `remoteBranchList` に、それ以外の `  ` で始まる行は `otherBranchList` に追加する。ブランチ名は先頭の種別表示を除いた部分とする。
- 3列目以降にはタイトル `Branch` の列を作り、各列をブランチ名に対応させる。対象 branch list にその名前があればセルにブランチ名を表示し、なければ空欄にする。
- 列は `otherBranchList` のブランチ名をソートしたもの、続いて `remoteBranchList` のブランチ名をソートしたものの順に並べる。どの BranchInfo にも存在しないブランチ列は表示しない。
- Repository 行の既定表示順はリポジトリ一覧の表示順とする。BranchTable で列ソートが指定されている場合は、そのソート順を優先する。

## 設定ファイル

- 通常起動の設定ファイルは Unix 系では `~/.config/BerettaCommitTool3/config.txt`、Windows では `~/AppData/BerettaCommitTool3/config.txt`。
- メインウィンドウを開く時に読み込み、閉じる時に YAML 形式で書き込む。保存時は親ディレクトリを作成する。
- `currentDirectory`, `windowX`, `windowY`, `windowWidth`, `windowHeight`, `statusColumnWidths` を保存する。StatusTable の列幅は配列形式。
- `currentDirectory` がない、不正、または存在しないディレクトリを指す場合はホームディレクトリを使う。設定が欠落・不正・読み込み不能でも既定値で起動する。
- `AppConfig` は設定ファイルの `Path` を持つインスタンスとし、読み込みと保存で同じインスタンスを使う。グローバルな可変パスやシングルトンでテスト間の状態を共有しない。
- 起動引数 `--config-file <path>` が指定された場合はそのファイルを読み書きし、指定がなければ OS ごとの既定パスを使う。
- TestFX ではテスト用 `Path` を持つ `AppConfig` を `App` のテスト用起動処理に注入できる。実ユーザーの設定に依存したり書き込んだりしない。

## TestFX と sandbox

- GUI テストでは TestFX から `App` の起動処理を通し、必要に応じてテスト用 `AppConfig` を注入する。
- `src/test/sandbox/build-test-01.sh` が作る fixture を使うテストは、事前に sandbox ディレクトリでスクリプトを実行して fixture を生成する。スクリプトは既存の `test-01` を削除して作り直すため、テストから暗黙に実行しない。
- TestFX は非同期の Git 結果が UI に反映されるまで待ってから内容を検証する。

## 実装と報告

- 仕様変更では FXML、CSS、コントローラー、モデル、設定、テストを必要な範囲で一緒に更新する。
- Maven コンパイルやテストはユーザーの依頼と作業指示に沿って実行し、結果と未確認事項を明記する。
- `mvn javafx:run` は JavaFX の画面表示が可能な環境で実行する。
