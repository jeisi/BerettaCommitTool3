## リポジトリ一覧

- `RepositoriesList` は `ArrayList<RepositoryInfo>`。
- `RepositoryInfo` は `boolean checked` と `String directory` を持つ。
- 起動時、選択ディレクトリ変更時、および一覧更新時に `{選択ディレクトリ}/.git_repositories.lst` を読む。
- ファイルの各非空行から `checked=true` の `RepositoryInfo` を作成する。行の値を `directory` とする。
- ファイルが存在しない場合は `checked=true`, `directory="."` の項目を1件作成する。
- 一覧モデルが変わったら `RepositoriesListTable` を更新する。
- 複数行選択を可能にし、選択されたリポジトリを Status 表示に使う。

- RepositoriesListTable の repositoryColumn の cell 表示に関して、その行のディレクトリをキーとする statusInfoMap の Value となる ArrayList<StatusInfo> が存在していて、その要素数が 1 以上であれば、cell の表示を太字で「`directory` (`ArrayList の要素数`)」にする。
