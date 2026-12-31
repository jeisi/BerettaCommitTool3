#! /bin/bash -ex

rm -rf test-01
mkdir test-01
cd test-01

mkdir .config
pushd .config
mkdir BerettaCommitTool3
cd BerettaCommitTool3
cat <<EOF > config.txt
currentDirectory: /home/jeisi/CodexProject/sample-03/src/test/sandbox/test-01/beretta
windowX: 335.0
windowY: 117.0
windowWidth: 1100.0
windowHeight: 737.0
EOF
popd

mkdir beretta
cd beretta
git init

cat <<EOF > .git_repositories.lst
.
common/all
common/ue4
EOF

cat <<EOF > .gitignore
.git_repositories.lst
/common/
EOF

git add .gitignore
git commit -m 'add .gitignore'
git branch develop

mkdir common
cd common
mkdir all
cd all
git init
echo aaa > a.txt
git add a.txt
git commit -m 'add a.txt'
echo ccc > c.txt
cd ..

mkdir ue4
cd ue4
git init
echo bbb > b.txt
git add b.txt
git commit -m 'add b.txt'
echo ddd > d.txt
echo eee > e.txt
cd ..
