# StatusPane

Status Tab は Table を持つ。
  - id: StatusTable

Table は 4 列持つ。
  - Column
     - column name: X
     - default width: 16
  - Column
     - column name: Y
     - default width: 16
  - Column
     - column name: File
     - default width: 60
  - Column
     - column name: Repository
     - default width: 48

StatusInfo は以下のメンバ変数を持つ。
  - char X
  - char Y
  - String file
  - String repository

HashMap<String, ArrayList<StatusInfo>> statusInfoMap をメンバ変数として持つ。
  - HashMap のキーの String は、RepositoriesInfo.directory の値

Status Tab が active になった時に、statusInfoList が null の場合は、以下を実行。
  - RepositoriesListTable の repositoryColumn の文字を、表示するテキストを RepositoriesInfo.directory にして、色を黄色にする
  - RepositoriesList の各 item に対して、Git Thread で `git status -s` を実行。
  - Git Thread の実行が完了したら、その Git Thread のディレクトリに対応する行の RepositoriesListTable の repositoryColumn の文字を黒色に戻す。
  - `git status -s` の実行結果から、各行の 1 文字目を X に、2 文字目を Y に、4 文字目以降を file に、RepositoriesInfo.directory の値を repository として StatusInfo を生成。
  - その statusInfo を RepositoriesInfo.directory の値をキーとする ArrayList<StatusInfo> に add する。
  - RepositoriesListTable で選択されている行の directory に対応する ArrayList<StatusInfo> の内容を StatusTable に表示する。
  - RepositoriesListTable で複数行が選択されている場合は、それらの directory に対応する ArrayList<StatusInfo> の内容を統合して StatusTable に表示する。

