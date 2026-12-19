package com.slmails.jeisi.branch;

public enum BranchSelectionType {
    CHANGE,                 // git checkout コマンド用のブランチ選択時に使用
    DELETE_LOCAL,           // git branch -d コマンドで削除するローカルブランチ選択時に使用
    DELETE_REMOTE,          // git push --delete コマンドで削除するリモートブランチ選択時に使用
}
