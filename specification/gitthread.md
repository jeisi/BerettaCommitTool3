# Git Thread

RepositoriesList が更新されると、RepositoriesList の items 数分の ThreadInfo が生成される。

ThreadInfo は以下のメンバ変数を持つ。
  - java.nio2.Path directory
  - Thread thread

RepositoriesList の各 item の {現在選択されているディレクトリ} + RepositoryInfo.directory を ThreadInfo.directory とする。

呼び出し側が git コマンドを実行したい場合は、Git Thread に対して、実行関数を呼び出し、その際に git コマンドを実行するディレクトリと git コマンドとを引数として渡す。

渡された git コマンドは ThreadInfo.thread のスレッドで実行される。

例えば、c:/dir1 と c:/dir2 で `git status -s` を実行するとする。
その場合、c:/dir1 用の Thread と c:/dir2 用の Thread を作成し、それぞれの Thread で `git status -s` を実行する。
そのため、実行を並列で行うことができ、順々に実行するよりはトータルの実行時間を短くできる。

同じディレクトリに対して git コマンドを実行する場合は、順々に実行される。
例えば、C:/dir1 で `git status -s` と `git add -u` を実行するとする。
呼び出し側は `git status -s` を実行して、その終了を待つことなく `git add -u` を実行することができる。
しかし、Git Thread 側では実行されたコマンドを保持しておき、同一ディレクトリに対するコマンドの場合は、現在実行中のコマンドが完了してから、次に登録されたコマンドを実行するようにして、同時にコマンドが実行されないようにしている。

