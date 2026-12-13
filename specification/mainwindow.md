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



## StatusPane

StatusPane の仕様は specification/statuspane.md に記述。

## BranchPane

BranchPane の仕様は specification/branchpane.md に記述。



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
     