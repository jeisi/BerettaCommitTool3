# BerettaCommitTool3 実装プロンプト

この文書を現在の実装に沿った開発指示と仕様として扱う。変更前に関連する実装とテストを確認し、仕様を変える場合は実装・テスト・この文書を合わせて更新する。

## プロジェクト

- Java 25、JavaFX 27 のデスクトップ GUI アプリ。Maven 座標は `com.slmails.jeisi:BerettaCommitTool3`。
- 起動クラスは `com.slmails.jeisi.App`。画面構造は FXML、デザインは CSS に記述する。
- JUnit 5 と TestFX でテストする。SnakeYAML は `SafeConstructor` を使って設定を読み込む。ControlsFX 11.2.7 の AutoComplete TextField を使用する。
- 基本の Java package は `com.slmails.jeisi` とし、ブランチ関連のモデル・ダイアログ・selection type は `com.slmails.jeisi.branch`、進捗 UI は `com.slmails.jeisi.progress`、コミット UI は `com.slmails.jeisi.status` に配置する。Branch タブのコントローラーは `com.slmails.jeisi.BranchTabController` とする。標準 Maven の `src/main/java`、`src/main/resources`、`src/test/java` 配下に配置する。
- Java のフィールド・ローカル変数は lowerCamelCase にする。既存 FXML `fx:id` は互換性を保つ。

## メインウィンドウ

- タイトルは `BerettaCommitTool: {現在選択されているディレクトリ}`。
- `BorderPane` の上部に `MenuBar`、中央に `SplitPane` を置く。左にリポジトリ一覧、右に `TabPane` を配置する。
- 左ペインは `VBox` とし、上部の `ToolBar` に `Change directory` ボタンを置き、その下に id `RepositoriesListTable` の TableView を配置する。列は `Chk` と `Repository`。
- 右側のタブは `Status`（id: `StatusPane`）、`Sync`、`Branch`（id: `BranchPane`）、`CharSet`。
- Status タブ上部の `ToolBar` に `Refresh`、`commit`、`+`、`-`、`diff` ボタンを配置し、`diff` Button の Tooltip は `git diff <selected file>` とする。Branch タブの内容は `branch-tab.fxml` に分け、`MainWindowController` から `fx:include` する。Branch タブ上部には `Refresh`、`Create branch`、`Change branch` ボタンを配置する。
- Status Menu の項目は `Refresh`、`commit`、`git add <selected file(s)>`、`git restore --staged <selected file(s)>`、`git diff <selected file>` の順とし、それぞれ Status タブの対応処理を呼ぶ。アクセラレータは `Refresh`: F5、`commit`: Alt+C、`git add`: Alt+A、`git restore --staged`: Alt+R、`git diff`: Alt+D。Status Menu は Status タブ選択中のみ表示し、Refresh / add / restore / diff の MenuItem も Status タブ以外では disable にする。
- `Refresh` MenuItem と Refresh Button は同じ Status 再取得処理を使う。`commit` MenuItem と Button は同じ CommitDialog 処理を使う。add / restore MenuItem と Button も各々同じ処理を使う。
- `MenuBar` の `Branch` メニューは初期状態で非表示にする。Branch タブ選択中は表示し、それ以外のタブでは非表示にする。
- 選択後に入力ダイアログなど追加操作が必要な MenuItem の text は末尾を `...` にする。Branch メニューには `git checkout -b ...`、`git checkout ...`、`git branch -d ...` の MenuItem をこの順に配置する。
- `git checkout -b ...` が選択されたら `BranchNameInputDialog` でブランチ名を入力させ、Branch タブ用チェック状態が true のリポジトリで `git checkout -b {ブランチ名}` を実行する。
- `git checkout ...` が選択されたら `BranchSelectionDialog` に CHANGE を指定してブランチ名を選択させ、Branch タブ用チェック状態が true のリポジトリで `git checkout {ブランチ名}` を実行する。
- `git branch -d ...` が選択されたら `BranchSelectionDialog` に DELETE_LOCAL を指定してブランチ名を選択させ、Branch タブ用チェック状態が true のリポジトリで `git branch -d {ブランチ名}` を実行する。
- ディレクトリを変更したらタイトルとリポジトリ一覧を更新する。

## リポジトリ一覧とモデル

- コントローラーは `ArrayList<RepositoryInfo> repositoriesList` を保持する。`RepositoryInfo` は `String directory`、選択ディレクトリ基準の絶対 `Path fullPath`、タブ名ごとの `checked` 状態、および取得済みの場合に `BranchInfo` を保持する。`setDirectory` 時は fullPath も再計算する。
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
- 出力行通知を指定できる overload を持つ。通知は改行または carriage return ごとに行われるため、通常出力と Git の TTY 非依存進捗出力を処理できる。
- 非同期処理の結果による UI 更新は JavaFX Application Thread 上で行う。

## Status タブ

- `StatusPane` に fx:id `statusTable` の TableView を置く。列は `X`、`Y`、`File`、`Repository`。初期幅は順に 24、24、120、60。X/Y 列のセル内容は中央寄せする。
- `StatusInfo` は `StringProperty x`, `StringProperty y`, `StringProperty file`, `StringProperty repository` を持つ。X/Y の既存 character getter も提供する。TableColumn はプロパティを直接参照し、個別プロパティ更新時に行全体を refresh しない。コントローラーは `HashMap<String, ArrayList<StatusInfo>> statusInfoMap` を持ち、キーは `RepositoryInfo.directory`。
- Status タブ上部の `Refresh` は Status キャッシュを無効化して再取得する。Status タブが選択された時、まだ取得していなければ全リポジトリで `git status -s` を非同期実行する。
- 各出力行の1文字目を X、2文字目を Y、4文字目以降を file とする。repository はリポジトリの directory とする。
- 実行中は該当リポジトリの Repository 列を黄色にし、完了後に黒へ戻す。
- Status タブ用のチェック状態が true のリポジトリの結果を `statusTable` に統合表示する。チェック状態を切り替えたら Status タブがアクティブな場合に表示を即時更新する。非アクティブな場合は、タブがアクティブになった時に表示を更新する。`statusTable` は複数行選択を可能にする。
- 未チェックのリポジトリの結果も取得してキャッシュし、チェック時に表示できるようにする。取得完了後はチェック済みリポジトリの表示を更新する。
- リポジトリ一覧を更新したら Status キャッシュを無効化し、次回 Status 表示時に再取得する。取得完了後のテーブル更新は Status タブがアクティブな場合に行う。
- Status ToolBar のステージ操作は `-` Button を `+` Button の左に置く。`-` は選択が1行なら対象ファイルを1件指定して `git restore --staged -- {file}`、`+` は `git add -- {file}` を実行する。複数行ならリポジトリごとにまとめて一つのコマンドを実行し、ProgressWindow にリポジトリごとの ProgressModel を表示する。複数行処理では Cancel を無効にする。
- `diff -c` Button は `diff` Button の左側に置き、ToolTip を `git diff --cached <selected file>` とする。Status Menu の `git diff --cached <selected file>` MenuItem は `Shift+Alt+D` accelerator を持つ。DiffTool (`winmerge` / `meld` / `p4merge`) が選択済みで Status 行が1行だけ選択され、X が `M` または `A` の場合に表示する。MenuItem は Button が表示される場合に有効とし、どちらも `diffCachedSelectedStatus()` を呼ぶ。
- `diff` Button は DiffTool (`winmerge` / `meld` / `p4merge`) が選択済みで Status 行が1行だけ選択され、X が `U` 以外、Y が `M` または `D` の場合に表示する。Status Menu の `git diff <selected file>` は Button が表示される場合に有効とし、どちらも `diffSelectedStatus()` を呼ぶ。
- diff は対象リポジトリで daemon Thread から `git difftool -y [--cached] --tool=<tool> -- {file}` を実行する。通常 diff と cached diff は選択検証とコマンド実行を共通化する。meld / p4merge は一時 `difftool.<tool>.path` 設定に保存済みフルパスを渡す。Windows の WinMergeU は Git tool 名 `winmerge` と一時 `difftool.winmerge.cmd` 設定で `-e -ub -dl / -dr` オプションを渡す。
- 複数 add は `git add -v -- {files...}` の出力行ごとに進捗を更新する。複数 restore は `git restore --staged --progress -- {files...}` の progress 出力を使う。各リポジトリの Git 操作完了後、そのリポジトリの全対象ファイルを一度の `git status -s --untracked-files=all -- {files...}` で更新する。
- status 出力に対象ファイルがあれば既存 `StatusInfo` の X/Y/File を更新し、出力にない clean ファイルは cache と表示中の TableView から削除する。既存行の並び順は維持し、Repository 列の件数表示も更新する。
- add MenuItem は全選択行の Y が `M`, `D`, `?`, `!` の場合に有効、restore MenuItem は全選択行の X が `M`, `A`, `D` の場合に有効とする。各ボタンと MenuItem は Status タブ外では無効または非表示にする。
- Status の commit は Status 用 checked が true のリポジトリを CommitDialog に渡す。成功結果に対して各リポジトリで `git commit -m {message}`、`git commit --amend -m {message}`、または `git commit --amend --no-edit` を実行する。完了後 Status を再取得し、失敗はまとめて表示する。

## Branch タブ

- Branch タブの UI は `branch-tab.fxml` に置き、その controller は `BranchTabController` とする。`MainWindowController` は `fx:include` で読み込み、タブ選択、リポジトリ一覧更新、共通 GitThread / AppConfig を橋渡しする。
- `BranchPane` に fx:id `branchTable` の TableView を置く。初期列は `Repository`, `Current Branch`、幅は順に 120, 120。
- Branch タブ上部の `Refresh` が押された時、Branch タブ用チェック状態が true のリポジトリに対して `git branch -a` を非同期実行する。Branch タブが選択された時も、未取得なら同じコマンドを実行する。実行中は該当 Repository 列を黄色にし、完了時に黒へ戻す。
- `* ` で始まる行は2文字目以降を currentBranch とする。`  .* -> .*` に一致する行は無視する。`  remotes/` で始まる行は `remoteBranchList` に、それ以外の `  ` で始まる行は `otherBranchList` に追加する。ブランチ名から先頭の種別表示を除く。
- 取得した BranchInfo はコントローラーの `branchInfoList` と対応する `RepositoryInfo.branchInfo` の両方に保持する。
- `BranchTable` には Branch タブ用チェック状態が true で、取得済み情報があるリポジトリだけを表示する。チェックを外すと行を隠し、再びチェックするとキャッシュ済み情報を再表示する。取得時に未チェックだったリポジトリは情報がないため表示しない。後でチェックを付けても自動取得せず、次の `Refresh` 対象になった後に表示する。
- チェック状態の変更ではアクティブなタブの TableView だけを更新する。Branch タブが非アクティブな間の取得完了では BranchTable を再構築せず、Branch タブがアクティブになった時にチェック状態を反映する。
- 3列目以降にはタイトル `Branch` の列を作り、列ごとにブランチ名を対応させる。対象 BranchInfo のローカルまたはリモート一覧に名前があればセルにブランチ名を表示し、なければ空欄にする。
- `branchFilterTextField` に文字が入力されたら、ブランチ名に入力文字列を含む列だけを表示する。1列目の `branchRepositoryColumn` と2列目の `currentBranchColumn` は常時表示する。入力が空の場合はすべてのブランチ列を表示する。
- 列はローカルブランチ名をソートしたもの、続いてリモートブランチ名をソートしたものの順に並べる。どの BranchInfo にも存在しないブランチ列は表示しない。
- Repository 行の既定表示順はリポジトリ一覧の表示順とする。BranchTable で列ソートが指定されている場合は、そのソート順を優先する。

## CommitDialog

- `CommitDialog` は `com.slmails.jeisi.status` package に置き、`AppConfig`、owner `Window`、`List<RepositoryInfo>` を受け取る。owner / AppConfig / list が null の場合は例外とし、リポジトリリストをコピーして保持する。
- メッセージ入力は TextArea。最近のコミットメッセージは最大20件保持し、「最近のコミットメッセージ」MenuButton で選択する。項目は先頭30字を表示し、全文を Tooltip に表示する。履歴は `commitMessageHistory` 設定キーに新しい順で保存し、重複は先頭へ移動する。
- Dialog 表示後は TextArea にフォーカスする。Ctrl+Enter（JavaFX `SHORTCUT_DOWN` により macOS は Cmd+Enter）で OK 処理を呼び、通常の Enter / Shift+Enter は改行として扱う。
- `amend` を選ぶと、各リポジトリの `.git/COMMIT_EDITMSG` を読み込む。単一リポジトリなら内容をそのまま表示し、複数なら `[ {directory} ]` と本文を `\n---\n\n` で連結する。amend 中は TextArea と履歴 MenuButton を disable にし、`edit msg` CheckBox を表示する。edit msg を選ぶと編集可能にする。
- OK 時は各リポジトリで一時メッセージファイルを作成し、`git hook run --ignore-missing commit-msg -- {message-file}` を実行する。最初の失敗だけ Alert 表示し Dialog は開いたままにする。すべて成功した時だけ CommitRequest(message, amend, editMessage) を返す。Cancel は空の Optional を返す。
- Dialog の座標・サイズは `CommitDialog.rectangle` に保存する。CommitDialog から返された CommitRequest に基づく実際の `git commit` は MainWindowController が行う。

## ProgressWindow

- `ProgressWindow` と `ProgressModel` は `com.slmails.jeisi.progress` package に置く。Window は AppConfig と owner Window を受け取り、ListView の各行に title、countText、ProgressBar を表示する。
- `ProgressModel` は正の maxValue、0〜maxValue に clamp する `setCurrentValue(int)` を持ち、countText と progress を同時に更新する。プロパティ更新と UI 操作は JavaFX Application Thread 上で行う。
- 全 Item が progress 1.0 以上または canceled になり、表示から最低1秒経過したら自動で閉じる。Cancel は各 model の cancelRequested を立てる。呼び元がキャンセル完了後 canceled を立てる。
- window rectangle は `ProgressWindow.rectangle` に保存する。Status の複数ファイル add/restore では ProgressWindow の Cancel を無効化する。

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
- YAML には `currentDirectory`、`registeredDirectories`、`statusColumnWidths`、最大20件の `commitMessageHistory`、および `{windowName}.rectangle: [x, y, width, height]` を保存する。メインウィンドウ名は `MainWindow`、ディレクトリ選択ダイアログ名は `DirectorySelectionDialog`、ブランチ名ダイアログ名は `BranchNameInputDialog`、ブランチ選択ダイアログ名は `BranchSelectionDialog`、CommitDialog 名は `CommitDialog`、ProgressWindow 名は `ProgressWindow`。
- `currentDirectory` がない、不正、または存在しないディレクトリを指す場合はホームディレクトリを使う。`statusTable` の列幅は配列形式。
- `AppConfig(null)` はファイル I/O を行わないインメモリー設定として使用できる。テストなどで `setWindowRectangle` / `getWindowRectangle` のみを使う。null の設定先に `save` しようとすると IOException になる。
- AppConfig のウィンドウ矩形はメインウィンドウ終了時に YAML へ保存する。各ダイアログの矩形も同じ AppConfig インスタンスに記録し、その後メインウィンドウ終了時に一緒に保存する。
- MenuBar の `Tool` メニューに `Preferences ...` を置く。Preference Dialog では Font サイズ、`git` / `gitk` / `WinMergeU` / `meld` / `p4merge` のパス、DiffTool と MergeTool の選択、マージ時のデフォルトコミットメッセージのコメント行を外す設定を編集する。OK で保存し Cancel では破棄する。
- Font サイズの未設定時はアプリ既定のサイズを使う。選択肢は 8〜32 pt の 1 pt 刻みと 10.5 pt。ツールパスが空の候補は DiffTool / MergeTool の RadioButton を disable にする。
- YAML には任意の `fontSize`、`programs` map (`git`、`gitk`、`WinMergeU`、`meld`、`p4merge` のフルパス)、`diffTool` (`winmerge` / `meld` / `p4merge`)、`mergeTool`、`removeMergeMessageComments` を保存する。マージ処理が追加された際にコメント行設定を適用する。旧トップレベル `*Path` キーは読み込まない。
- `AppConfig.load()` は `programs` の null / 未設定値を Unix 系では `which`、Windows では `where.exe` で検索する。Windows で `where.exe` が見つけられない場合は、`ProgramFiles` / `ProgramFiles(x86)` / `LOCALAPPDATA` / `SystemDrive` から組み立てた対象プログラムごとの標準インストール先を順に検索する。最初の実在ファイルを絶対パスで採用し、見つからない場合は空文字列にする。明示的な空文字列は保持する。
- DiffTool / MergeTool に保存選択がなく、有効な候補がある場合は左端の有効候補を初期選択する。`removeMergeMessageComments` が未設定の場合は true とする。
- `git` が未設定なら起動時に FileChooser で実行ファイルを選択させる。Cancel 時はエラーを表示して終了する。MainWindow の全 Git コマンドと CommitDialog の hook 検証は設定済み `programs.git` を実行する。
- 設定された Font サイズは共通の UI 適用処理を通じて MainWindow、すべての Dialog と Alert、および ProgressWindow のルートに適用する。未設定時はルートの明示サイズを解除し、既定の CSS サイズを使う。

## TestFX と sandbox

- GUI テストは TestFX の `ApplicationExtension` を使う。メインアプリのテストではテスト用 AppConfig を `App` に注入する。ダイアログの座標テストでは `AppConfig(null)` を使い、ファイル I/O をしない。
- `MainWindowTest.start()` は `src/test/sandbox` を作業ディレクトリとして `bash build-test-01.sh` を実行してから設定ファイルを読み込む。スクリプトは `test-01` を削除・再生成し、ローカル Git リポジトリと untracked files、`develop` ブランチを作る。
- MainWindowTest は Status の untracked file 表示、リポジトリチェックの切り替え、Branch タブでの `develop` 表示、外部 `git branch -d develop` と Refresh 後に行が消えることを確認する。
- BranchNameInputDialogTest は owner Stage を用意してダイアログに owner として渡す。AppConfig に矩形を事前設定し、ダイアログを表示して Cancel で閉じる。表示中の owner と座標、および閉じた後に AppConfig に記録された X・Y が設定値と一致することを確認する。ドラッグ操作は行わない。
- BranchSelectionDialogBooter は owner Stage と候補ブランチを用意してダイアログを表示する。手動でダイアログを閉じた時にテストを終了する。
- DirectorySelectionDialogBooter は owner Stage と複数の登録ディレクトリを用意してダイアログを表示する。手動でダイアログを閉じた時にテストを終了する。
- CommitDialogBooter は owner Stage と RepositoryInfo を用意して CommitDialog を表示する。Cancel または hook 検証成功後に OK を押した時に終了する。
- ProgressWindowBooter は owner Stage と複数の ProgressModel を用意し、進捗更新と Cancel 要求後の完了を表示確認する。
- PreferenceDialogDefaultsTest は DiffTool / MergeTool の未選択時に左端の設定済み候補を選ぶこと、保存済み選択の維持、コメント除去 CheckBox の既定 checked と保存済み false を確認する。
- MainWindowStatusButtonsTest は add/restore tooltip の `selected file(s)` 文言、選択状態に応じたボタン表示を確認する。
- BranchSelectionDialogInteractionTest は候補行をダブルクリックし、選択したブランチ名が返ることを確認する。
- BranchSelectionDialogCandidatesTest は selection type ごとの候補抽出、checked な全リポジトリとの積集合、未チェックリポジトリの除外、checked がない場合に候補が空になることを確認する。
- 非同期 Git 結果やウィンドウ表示は、TestFX の操作と待機を使ってから確認する。画面表示と OS ウィンドウマネージャーを必要とするテストは GUI を利用できる環境で実行する。

## 実装と報告

- 仕様変更では必要な範囲で FXML、CSS、コントローラー、モデル、設定、テストを一緒に更新する。
- Maven コンパイルやテストは依頼と作業指示に沿って実行し、結果と未確認事項を明記する。
- `mvn javafx:run` は JavaFX の画面表示が可能な環境で実行する。
