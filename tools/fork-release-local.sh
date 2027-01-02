#!/usr/bin/env bash
# Local stand-in for .github/workflows/fork-release.yml while GitHub Actions is disabled for this
# repository (since 4.12.2026, "Actions has been disabled for this repository"). Same rules: a new
# upstream release is merged with the fork's main, built, signed with the fork's key and published
# as a release of this repository, which the in-app updater reads. Run by a systemd user timer.
set -euo pipefail
REPO_DIR="$(cd "$(dirname "$0")/.." && pwd)"
FORK=powl999/melo
UPSTREAM=aarush-io/melo
WORK="${XDG_CACHE_HOME:-$HOME/.cache}/melo-fork-release"
export GH_REPO=$FORK

upstream_tag=$(gh api "repos/$UPSTREAM/releases/latest" --jq .tag_name)
ours=$(gh api "repos/$FORK/releases/latest" --jq .tag_name 2>/dev/null) || ours=""
base() { echo "$1" | sed -E 's/^v//; s/^([0-9]+\.[0-9]+\.[0-9]+).*/\1/'; }
patch() { echo "$1" | sed -E 's/^v?[0-9]+\.[0-9]+\.[0-9]+\.?//'; }
fork_patch=0
if [ -n "$ours" ] && [ "$(printf '%s\n%s\n' "$(base "$upstream_tag")" "$(base "$ours")" | sort -V | tail -1)" = "$(base "$ours")" ]; then
  if [ "${FORCE:-false}" != "true" ]; then
    echo "Up to date: upstream $upstream_tag, fork $ours"; exit 0
  fi
  # Fork-only rebuild (workflow_dispatch force): fourth part on top of the fork version.
  p=$(patch "$ours"); fork_patch=$(( ${p:-0} + 1 )); version="$(base "$ours").$fork_patch"
else
  version=$(base "$upstream_tag")
fi
echo "Building v$version on upstream $upstream_tag"

git -C "$REPO_DIR" fetch -q origin
git -C "$REPO_DIR" fetch -q --no-tags upstream "refs/tags/$upstream_tag:refs/upstream-tags/$upstream_tag"
rm -rf "$WORK"; git -C "$REPO_DIR" worktree prune
git -C "$REPO_DIR" worktree add -q --detach "$WORK" "refs/upstream-tags/$upstream_tag"
trap 'git -C "$REPO_DIR" worktree remove --force "$WORK" 2>/dev/null || true' EXIT
cd "$WORK"
git -c user.name="Melo fork release" -c user.email="noreply@github.com" merge -q --no-edit origin/main || {
  git merge --abort || true
  gh issue create --title "Fork release blocked: merge conflict with $upstream_tag" \
    --body "The fork changes no longer merge cleanly onto upstream $upstream_tag. Merge upstream into main and resolve the conflicts." || true
  exit 1
}
code=$(grep -E '^\s*versionCode = [0-9]+' app/build.gradle.kts | head -1 | grep -oE '[0-9]+')
ln -s "$REPO_DIR/.signing" .signing
# local.properties (SDK path) is gitignored and thus absent in the fresh worktree.
[ -e local.properties ] || cp "$REPO_DIR/local.properties" local.properties
./gradlew -q --no-daemon :app:assemblePhoneRelease \
  -PmeloVersionName="$version" -PmeloVersionCode=$(( code * 100 + fork_patch )) -PmeloUpdateRepository="$FORK"
apk="$WORK/Melo-v$version.apk"; cp app/build/outputs/apk/phone/release/app-phone-release.apk "$apk"
notes=$(gh api "repos/$UPSTREAM/releases/tags/$upstream_tag" --jq .body || echo "")
printf '%s\n\n---\nFork build of upstream %s with Android Auto support.\n' "$notes" "$upstream_tag" > notes.md
# the merge goes to main as well, so the next fork build starts from it
git push -q origin HEAD:main
gh release create "v$version" "$apk" --title "Melo v$version" --notes-file notes.md --target main
echo "Published v$version"
