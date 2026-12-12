# メインウィンドウ仕様

## タイトルバー

タイトルバーに表示される内容は「BerettaCommitTool: {現在選択されているディレクトリ}」とする。


## 画面構成

- BorderPane
   - Top:
      - HBox
            - Button
	        - text: Change directory
	    - Button
	        - text: Refresh all
	    - Button
	        - text: commit

   - Center:
      - SplitPane
          - Node 1
	     - Table
	         - id: RepositoriesListTable
	         - Column
		    - column name: Chk
		 - Column
		    - column name: Repository
          - Node 2
	     - TabPane
	        - Tab
		   - text: Status
		   - id: StatusPane
		- Tab
		   - text: Sync
		- Tab
		   - text: Branch
		- Tab
		   - text: CharSet


## RepositoriesList

アプリが起動した直後、及び {現在選択されているディレクトリ} が変更になった場合は RepositoriesList を更新する。

RepositoriesList は java.util.ArrayList<RepositoryInfo> をメンバ変数に持つ。

RepositoryInfo は以下のメンバ変数を持つ。
  - boolean checked
  - String directory

{現在選択されているディレクトリ} に .git_repositories.lst ファイルが存在すれば、それを読み込む。
  - .git_repositories.lst には、各行にディレクトリ名が記述されている。
  - そのディレクトリ名を m_dir に入れ、m_bChecked が true の状態の RepositoriesInfo を作成する。
  - その作成した RepositoriesInfo を RepositoliesList に add する。

{現在選択されているディレクトリ} に .git_repositories.lst ファイルが存在しない場合。
  - 「.」を m_dir とし、m_bChecked が true の状態の RepositoriesInfo を作成する。
  - その作成した RepositoriesInfo を RepositoliesList に add する。



RepositoriesList の内容が更新されたら、RepositoriesListTable の内容を更新する。



## StatusPane

StatusPane の仕様は specification/statuspane.md に記述。


## 設定ファイル

設定ファイルは以下のファイル。
  - unix 系 (ubuntu や Mac 等) では ~/.config/BerettaCommitTool3/config.txt
  - Windows では、~/AppData/BerettaCommitTool3/config.txt

メインウィンドウが開く時に設定ファイルは読み込まれる。

メインウィンドウが閉じる時に設定ファイルは書き込まれる。

設定ファイルには yaml 形式で保存される。

設定ファイルには以下の項目が記録される。
  - {現在選択されているディレクトリ}
      - 読み込む時に {現在選択されているディレクトリ} の値がなければ、{現在選択されているディレクトリ} にはホームディレクトリを割り当てる。
  - ウィンドウの位置・サイズ
  - StatusTable の各列のサイズ
     - 配列形式で記録。
     