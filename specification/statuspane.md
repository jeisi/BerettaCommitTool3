# Status タブ

- Status タブ内に id `StatusTable` の TableView を置く。列は `X`、`Y`、`File`、`Repository`。初期幅は順に 24、24、120、60。
- `StatusInfo` は `char X`、`char Y`、`String file`、`String repository` を持つ。
- コントローラーは `HashMap<String, ArrayList<StatusInfo>> statusInfoMap` を保持する。キーは `RepositoryInfo.directory`。
- Status タブが選択された時、まだ Status 情報を取得していなければ各リポジトリで `git status -s` を Git Thread に依頼する。
- 実行中は該当する Repository 列の文字色を黄色にし、完了時に黒へ戻す。
- `git status -s` の各出力行について、1文字目を X、2文字目を Y、4文字目以降を file、リポジトリの directory を repository にする。
- 左の選択行に対応する StatusInfo を StatusTable に表示する。複数行が選択されている場合は、各リポジトリの内容を統合して表示する。
- リポジトリ一覧を更新した場合は Status キャッシュを無効化し、次に Status が選択された際に再取得する。

- Status タブが active の時に、`Refresh all` ボタンが押されたら、statusInfoMap の内容をクリアし、Status タブが新規に active になった場合と同様に、更新を行う。
