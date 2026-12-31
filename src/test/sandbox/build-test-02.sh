#! /bin/bash -e

rm -rf test-02
mkdir test-02
cd test-02

git init

cat <<'EOF' > .git/hooks/commit-msg
#!/usr/bin/env bash
set -euo pipefail

COMMIT_MSG_FILE="$1"
FIRST_LINE="$(head -n 1 "$COMMIT_MSG_FILE" | tr -d '\r')"

PATTERN='^v?[0-9]+\.[0-9]+\.[0-9]+([-.][0-9A-Za-z.]+)? .+$'

if [[ ! "$FIRST_LINE" =~ $PATTERN ]]; then
  echo "エラー: コミットメッセージの1行目は「{バージョン} {内容}」形式で記述してください。" >&2
  echo "例: v1.2.0 ログイン処理を追加" >&2
  echo "現在の1行目: ${FIRST_LINE:-<空行>}" >&2
  exit 1
fi
EOF
chmod +x .git/hooks/commit-msg

echo aaa > a.txt
git add a.txt
git commit -m 'v1.0.0 add a.txt'

for i in {01..20}; do
    echo "test file $i" > "test_${i}.txt"
done
