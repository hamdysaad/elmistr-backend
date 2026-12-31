#!/usr/bin/env bash
# Deploys the dev branch, as it is on GitHub, to the dev server. In IntelliJ: the "Deploy dev" run configuration.
# Uses the GitHub login of the repository's owner, because only an admin may start a workflow by hand.
set -euo pipefail
cd "$(dirname "$0")/.."

repo=$(git remote get-url origin | sed -E 's#^.*github\.com[:/]##; s#\.git$##')
owner=${repo%%/*}

command -v gh >/dev/null || { echo "Install the GitHub CLI first: brew install gh"; exit 1; }
if ! token=$(gh auth token --hostname github.com --user "$owner" 2>/dev/null); then
  echo "Sign in to GitHub as $owner once, then try again:"
  echo "  env -u GITHUB_TOKEN -u GH_TOKEN gh auth login --hostname github.com --web"
  exit 1
fi
# Goes before a GITHUB_TOKEN of another account.
export GH_TOKEN=$token

git fetch -q origin dev
echo "Deploying: $(git log -1 --format='%h %s' origin/dev)"
[ -z "$(git status --porcelain --untracked-files=no)" ] || echo "Note: your uncommitted changes are not deployed."
git merge-base --is-ancestor HEAD origin/dev || echo "Note: $(git branch --show-current) has commits that are not in dev on GitHub. They are not deployed."

latest() { gh run list -R "$repo" --workflow deploy.yml --event workflow_dispatch -L 1 --json databaseId -q '.[0].databaseId // 0'; }
before=$(latest)
gh workflow run deploy.yml -R "$repo" --ref dev

run=$before
for _ in $(seq 20); do
  sleep 3
  run=$(latest)
  [ "$run" = "$before" ] || break
done
[ "$run" != "$before" ] || { echo "The deploy was started, but it is not in the list yet: https://github.com/$repo/actions"; exit 1; }

echo "https://github.com/$repo/actions/runs/$run"
if gh run watch "$run" -R "$repo" --exit-status --interval 10; then
  echo "Deployed. The dev server is up."
else
  echo "The deploy did not succeed. See the link above."
  exit 1
fi
