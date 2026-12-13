# Branch タブ

- Branch タブ内に id `BranchTable` の TableView を置く。初期の列は `Repository`, `Current Branch`。初期幅は順に 120, 120。
- `BranchInfo` は `String repository`, `String currentBranch`, `ArrayList<String> otherBranchList`, `ArrayList<String> remoteBranchList` を持つ。
- コントローラーは `ArrayList<BranchInfo> branchInfoList` を保持する。
- Branch タブが選択された時、まだ Branch 情報を取得していなければ各リポジトリで `git branch -a` を Git Thread に依頼する。
- 実行中は該当する Repository 列の文字色を黄色にし、完了時に黒へ戻す。
- `git branch -a` の各出力行に対して以下のルールを適用し、BranchInfoを作成し、branchInfoList に add する。
    - 3 文字目以降をブランチ名とする。
    - 正規表現の `  .* -> .*` に適合する行は無視。
    - 行頭が `* ` で始まっている行のブランチ名は BranchInfo.currentBranch にセット。
    - 行頭が `  remotes/` で始まっている行のブランチ名は BranchInfo.rmeoteBranchList に add する。
    - 行頭が `  ` で始まっている行のブランチ名は BranchInfo.otherBranchList に add する。
- 3 列目以降は列のタイトルは `Branch` で、列とブランチ名が紐づいている。
   - BranchInfo の otherBranchList か remoteBranchList がその列に紐づいているブランチを持っているなら、セルにブランチ名を表示する。
   - 持っていないなら、セルは空白。
   - すべての BranchInfo が列に紐づいているブランチを持っていないなら、その列は非表示になる。
   - 列の並び順はまず、otherBranchList の内容をブランチ名でソートした順番になり、その次に remoteBranchList の内容をブランチ名でソートした順番となる。