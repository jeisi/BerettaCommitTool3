# BerettaCommitTool3 実装プロンプト

この文書を現在の実装に沿った開発指示と仕様として扱う。変更前に関連する実装とテストを確認し、仕様を変える場合は実装・テスト・この文書を合わせて更新する。

## プロジェクト

- Java 25、JavaFX 27 のデスクトップ GUI アプリ。Maven 座標は `com.slmails.jeisi:BerettaCommitTool3`。
- 起動クラスは `com.slmails.jeisi.App`。画面構造は FXML、デザインは CSS に記述する。
- JUnit 5 と TestFX でテストする。SnakeYAML は `SafeConstructor` を使って設定を読み込む。ControlsFX 11.2.7 の AutoComplete TextField を使用する。
- 基本の Java package は `com.slmails.jeisi` とし、ブランチ関連のモデル・ダイアログ・selection type は `com.slmails.jeisi.branch` に配置する。標準 Maven の `src/main/java`、`src/main/resources`、`src/test/java` 配下に配置する。
- Java のフィールド・ローカル変数は lowerCamelCase にする。既存 FXML `fx:id` は互換性を保つ。

## メインウィンドウ

- タイトルは `BerettaCommitTool: {現在選択されているディレクトリ}`。
- `BorderPane` の上部に `MenuBar`、中央に `SplitPane` を置く。左にリポジトリ一覧、右に `TabPane` を配置する。
- 左ペインは `VBox` とし、上部の `ToolBar` に `Change directory` ボタンを置き、その下に id `RepositoriesListTable` の TableView を配置する。列は `Chk` と `Repository`。
- 右側のタブは `Status`（id: `StatusPane`）、`Sync`、`Branch`（id: `BranchPane`）、`CharSet`。
- Status タブ上部の `ToolBar` に `Refresh` と `commit` ボタンを配置する。Branch タブ上部の `ToolBar` には `Refresh`、`Create branch`、`Change branch` ボタンを配置する。
- `MenuBar` の `Branch` メニューは初期状態で非表示にする。Branch タブ選択中は表示し、それ以外のタブでは非表示にする。
- 選択後に入力ダイアログなど追加操作が必要な MenuItem の text は末尾を `...` にする。Branch メニューには `git checkout -b ...`、`git checkout ...`、`git branch -d ...` の MenuItem をこの順に配置する。
- `git checkout -b ...` が選択されたら `BranchNameInputDialog` でブランチ名を入力させ、Branch タブ用チェック状態が true のリポジトリで `git checkout -b {ブランチ名}` を実行する。
- `git checkout ...` が選択されたら `BranchSelectionDialog` に CHANGE を指定してブランチ名を選択させ、Branch タブ用チェック状態が true のリポジトリで `git checkout {ブランチ名}` を実行する。
- `git branch -d ...` が選択されたら `BranchSelectionDialog` に DELETE_LOCAL を指定してブランチ名を選択させ、Branch タブ用チェック状態が true のリポジトリで `git branch -d {ブランチ名}` を実行する。
- ディレクトリを変更したらタイトルとリポジトリ一覧を更新する。

## リポジトリ一覧とモデル

- コントローラーは `ArrayList<RepositoryInfo> repositoriesList` を保持する。`RepositoryInfo` は `String directory`、タブ名ごとの `checked` 状態、および取得済みの場合に `BranchInfo` を保持する。
- `BranchInfo` は `String repository`、`String currentBranch`、`ArrayList<String> otherBranchList`、`ArrayList<String> remoteBranchList` を持つ。
- 起動時、選択ディレクトリ変更時、一覧更新時に `{選択ディレクトリ}/.git_repositories.lst` を読む。
- ファイルの各非空行から `checked=true` の `RepositoryInfo` を作成し、行の値を `directory` にする。ファイルがなければ `checked=true`, `directory="."` の項目を1件作る。
- 一覧モデルを更新したら `RepositoriesListTable` の項目を更新する。TableView は複数行選択を可能にする。
- チェック列は現在アクティブなタブに対応する `RepositoryInfo.checked` と連動する。読み込み直後は各タブでチェック済みとする。チェック状態はタブごとに独立し、タブを切り替えるとそのタブの状態をチェック列に表示する。行選択状態は各タブの表示対象に影響しない。
- チェック状態の変更による TableView の再構築はアクティブなタブに限る。非アクティブなタブは、そのタブがアクティブになった時に最新状態を反映する。
- `directory` をキーとする `statusInfoMap` の値が存在し、要素数が1以上なら、`repositoryColumn` は太字で `{directory} ({件数})` と表示する。それ以外は directory の文字列を表示する。

## Git コマンド実行

- コントローラーは共通の `GitThread` を使う。実行ディレクトリは `{選択ディレクトリ}` と `RepositoryInfo.directory` を結合して解決する。
- 呼び出し側は実行ディレクトリと Git コマンドの引数リストを渡し、非同期実行を依頼する。
- 異なるディレクトリのコマンドは並行実行する。同じディレクトリのコマンドはキューに登録し、先行コマンド終了後に順番に実行する。同一ディレクトリでコマンドを同時実行しない。
- シェル文字列ではなく引数リストでプロセスを起動し、終了コードと統合された標準出力・標準エラーを呼び出し元へ返す。
- 非同期処理の結果による UI 更新は JavaFX Application Thread 上で行う。

## Status タブ

- `StatusPane` に id `StatusTable` の TableView を置く。列は `X`、`Y`、`File`、`Repository`。初期幅は順に 24、24、120、60。
- `StatusInfo` は `char x`, `char y`, `String file`, `String repository` を持つ。コントローラーは `HashMap<String, ArrayList<StatusInfo>> statusInfoMap` を持ち、キーは `RepositoryInfo.directory`。
- Status タブ上部の `Refresh` は Status キャッシュを無効化して再取得する。Status タブが選択された時、まだ取得していなければ全リポジトリで `git status -s` を非同期実行する。
- 各出力行の1文字目を X、2文字目を Y、4文字目以降を file とする。repository はリポジトリの directory とする。
- 実行中は該当リポジトリの Repository 列を黄色にし、完了後に黒へ戻す。
- Status タブ用のチェック状態が true のリポジトリの結果を `StatusTable` に統合表示する。チェック状態を切り替えたら Status タブがアクティブな場合に表示を即時更新する。非アクティブな場合は、タブがアクティブになった時に表示を更新する。
- 未チェックのリポジトリの結果も取得してキャッシュし、チェック時に表示できるようにする。取得完了後はチェック済みリポジトリの表示を更新する。
- リポジトリ一覧を更新したら Status キャッシュを無効化し、次回 Status 表示時に再取得する。取得完了後のテーブル更新は Status タブがアクティブな場合に行う。

## Branch タブ

- `BranchPane` に id `BranchTable` の TableView を置く。初期列は `Repository`, `Current Branch`、幅は順に 120, 120。
- Branch タブ上部の `Refresh` が押された時、Branch タブ用チェック状態が true のリポジトリに対して `git branch -a` を非同期実行する。Branch タブが選択された時も、未取得なら同じコマンドを実行する。実行中は該当 Repository 列を黄色にし、完了時に黒へ戻す。
- `* ` で始まる行は2文字目以降を currentBranch とする。`  .* -> .*` に一致する行は無視する。`  remotes/` で始まる行は `remoteBranchList` に、それ以外の `  ` で始まる行は `otherBranchList` に追加する。ブランチ名から先頭の種別表示を除く。
- 取得した BranchInfo はコントローラーの `branchInfoList` と対応する `RepositoryInfo.branchInfo` の両方に保持する。
- `BranchTable` には Branch タブ用チェック状態が true で、取得済み情報があるリポジトリだけを表示する。チェックを外すと行を隠し、再びチェックするとキャッシュ済み情報を再表示する。取得時に未チェックだったリポジトリは情報がないため表示しない。後でチェックを付けても自動取得せず、次の `Refresh` 対象になった後に表示する。
- チェック状態の変更ではアクティブなタブの TableView だけを更新する。Branch タブが非アクティブな間の取得完了では BranchTable を再構築せず、Branch タブがアクティブになった時にチェック状態を反映する。
- 3列目以降にはタイトル `Branch` の列を作り、列ごとにブランチ名を対応させる。対象 BranchInfo のローカルまたはリモート一覧に名前があればセルにブランチ名を表示し、なければ空欄にする。
- `branchFilterTextField` に文字が入力されたら、ブランチ名に入力文字列を含む列だけを表示する。1列目の `branchRepositoryColumn` と2列目の `currentBranchColumn` は常時表示する。入力が空の場合はすべてのブランチ列を表示する。
- 列はローカルブランチ名をソートしたもの、続いてリモートブランチ名をソートしたものの順に並べる。どの BranchInfo にも存在しないブランチ列は表示しない。
- Repository 行の既定表示順はリポジトリ一覧の表示順とする。BranchTable で列ソートが指定されている場合は、そのソート順を優先する。

## BranchNameInputDialog

- `BranchNameInputDialog` は `ArrayList<RepositoryInfo>`、`AppConfig`、owner の `Window` をコンストラクタで受け取る。RepositoryInfo のリストはコピーして内部に保持する。owner が null の場合は例外を投げる。
- ダイアログのタイトルは `Create branch`、ヘッダーは `ブランチの作成`。ブランチ名を入力する TextField、OK、Cancel ボタンを置き、ダイアログはリサイズ可能にする。
- ダイアログ表示時はブランチ名の TextField にフォーカスを合わせる。
- ControlsFX AutoComplete TextField を使う。候補は各 RepositoryInfo の BranchInfo に含まれる current、local、remote ブランチ名から作る。Branch タブ用 checked が false のリポジトリに存在し、checked が true のいずれのリポジトリにも存在しない名前を候補とする。候補は重複を除き、文字列順に並べる。
- ControlsFX のコレクション用既定候補プロバイダーを使う。入力文字列を含む候補を、大文字・小文字を区別せず表示する。候補を選んでも、候補にない文字列をそのまま入力してもよい。
- OK で入力文字列を `Optional<String>` に入れて返し、Cancel では空の Optional を返す。`showAndWait()` は結果を待ち、`show()` は非ブロッキングで表示する。
- `dialog.initOwner(owner)` を行う。保存済み座標・サイズは表示前に設定する。
- ダイアログを閉じる際、`onHiding` で現在のウィンドウ座標・サイズを `AppConfig` の `BranchNameInputDialog.rectangle` に記録し、AutoComplete binding を破棄する。

## BranchSelectionDialog

- `BranchSelectionDialog` は `ArrayList<RepositoryInfo>`、`BranchSelectionType`、`AppConfig`、owner の `Window` をコンストラクタで受け取る。RepositoryInfo のリストはコピーして内部に保持し、owner が null の場合は例外を投げる。
- VBox の上段に単一選択の ListView、下段に `filter` Label と TextField を持つ HBox を配置する。候補は selection type ごとの規則で抽出し、重複を除いて文字列順に表示する。
- `CHANGE` の候補は各 BranchInfo の local branch と remote branch から remote prefix `remotes/{remote}/` を除いた名前を合わせ、current branch を除外する。`DELETE_LOCAL` は local branch、`DELETE_REMOTE` は remote branch を候補にする。
- いずれの selection type でも、Branch タブ用チェック状態が true の全リポジトリの候補の積集合を表示する。チェック済みリポジトリがない場合は候補を空にする。
- filter TextField に入力された文字列を含むブランチだけを ListView に表示する。OK は行が選択されるまで無効とし、選択されたブランチ名を返す。Cancel は空の Optional を返す。
- ListView の候補行をダブルクリックした場合、その行を選択して OK を押した時と同じように確定する。
- 保存済みの座標・サイズを表示前に設定する。矩形が未保存の場合の既定サイズは幅 640、高さ 480 とする。閉じる際に現在の矩形を `BranchSelectionDialog.rectangle` に記録する。

## DirectorySelectionDialog

- `DirectorySelectionDialog` は `AppConfig` と owner の `Window` をコンストラクタで受け取る。owner または AppConfig が null の場合は例外を投げる。
- ListView に AppConfig に登録された既存ディレクトリを表示する。`alphabetical order` は ASCII 順、`sort by newest` は直近に選択したディレクトリが先頭となる順にする。既定の並びは `sort by newest` とする。
- `新規` はディレクトリ選択ダイアログを開き、選択されたディレクトリを一覧の先頭に登録して選択後、OK と同様に確定する。`削除` は選択行を一覧から削除する。
- ListView の選択がない時は OK と `削除` を無効にする。行のダブルクリックは OK と同じ処理を行う。Cancel は空の Optional を返す。
- 選択結果は Optional の Path として返す。確定したディレクトリを登録一覧の先頭に移動し、閉じる時に登録一覧と `DirectorySelectionDialog.rectangle` を AppConfig に記録する。
- メインウィンドウの Change directory 操作はこのダイアログを使う。登録ディレクトリ一覧は `registeredDirectories` 設定キーに保存する。

## 設定

- 通常起動の設定ファイルは Unix 系では `~/.config/BerettaCommitTool3/config.txt`、Windows では `~/AppData/BerettaCommitTool3/config.txt`。
- `AppConfig` は設定ファイルの Path を持つインスタンスとし、読み込みと保存に同じインスタンスを使う。起動引数 `--config-file <path>` があれば指定ファイルを使い、なければ OS ごとの既定パスを使う。
- YAML は `SafeConstructor` で読み込む。不在・不正・読み込み不能時は既定値を使い、保存時は親ディレクトリを作る。
- YAML には `currentDirectory`、`registeredDirectories`、`statusColumnWidths`、および `{windowName}.rectangle: [x, y, width, height]` を保存する。メインウィンドウ名は `MainWindow`、ディレクトリ選択ダイアログ名は `DirectorySelectionDialog`、ブランチ名ダイアログ名は `BranchNameInputDialog`、ブランチ選択ダイアログ名は `BranchSelectionDialog`。
- `currentDirectory` がない、不正、または存在しないディレクトリを指す場合はホームディレクトリを使う。StatusTable の列幅は配列形式。
- `AppConfig(null)` はファイル I/O を行わないインメモリー設定として使用できる。テストなどで `setWindowRectangle` / `getWindowRectangle` のみを使う。null の設定先に `save` しようとすると IOException になる。
- AppConfig のウィンドウ矩形はメインウィンドウ終了時に YAML へ保存する。各ダイアログの矩形も同じ AppConfig インスタンスに記録し、その後メインウィンドウ終了時に一緒に保存する。

## TestFX と sandbox

- GUI テストは TestFX の `ApplicationExtension` を使う。メインアプリのテストではテスト用 AppConfig を `App` に注入する。ダイアログの座標テストでは `AppConfig(null)` を使い、ファイル I/O をしない。
- `MainWindowTest.start()` は `src/test/sandbox` を作業ディレクトリとして `bash build-test-01.sh` を実行してから設定ファイルを読み込む。スクリプトは `test-01` を削除・再生成し、ローカル Git リポジトリと untracked files、`develop` ブランチを作る。
- MainWindowTest は Status の untracked file 表示、リポジトリチェックの切り替え、Branch タブでの `develop` 表示、外部 `git branch -d develop` と Refresh 後に行が消えることを確認する。
- BranchNameInputDialogTest は owner Stage を用意してダイアログに owner として渡す。AppConfig に矩形を事前設定し、ダイアログを表示して Cancel で閉じる。表示中の owner と座標、および閉じた後に AppConfig に記録された X・Y が設定値と一致することを確認する。ドラッグ操作は行わない。
- BranchSelectionDialogBooter は owner Stage と候補ブランチを用意してダイアログを表示する。手動でダイアログを閉じた時にテストを終了する。
- DirectorySelectionDialogBooter は owner Stage と複数の登録ディレクトリを用意してダイアログを表示する。手動でダイアログを閉じた時にテストを終了する。
- BranchSelectionDialogInteractionTest は候補行をダブルクリックし、選択したブランチ名が返ることを確認する。
- BranchSelectionDialogCandidatesTest は selection type ごとの候補抽出、checked な全リポジトリとの積集合、未チェックリポジトリの除外、checked がない場合に候補が空になることを確認する。
- 非同期 Git 結果やウィンドウ表示は、TestFX の操作と待機を使ってから確認する。画面表示と OS ウィンドウマネージャーを必要とするテストは GUI を利用できる環境で実行する。

## 実装と報告

- 仕様変更では必要な範囲で FXML、CSS、コントローラー、モデル、設定、テストを一緒に更新する。
- Maven コンパイルやテストは依頼と作業指示に沿って実行し、結果と未確認事項を明記する。
- `mvn javafx:run` は JavaFX の画面表示が可能な環境で実行する。
