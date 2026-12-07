#!/usr/bin/env bash
# Run only on the repository owner's trusted device. No key values are printed.
set +x
set -euo pipefail
umask 077
repo=to-shreds/apks
environment=family-tv-release
base="repos/$repo/environments/$environment"
fail(){ printf '%s\n' "$*" >&2; exit 1; }
for c in gh openssl base64 mktemp; do command -v "$c" >/dev/null || fail "Missing $c. Install it first."; done
unset GH_DEBUG DEBUG
gh auth status -h github.com >/dev/null 2>&1 || gh auth login -h github.com --web --git-protocol https
[[ "$(gh api "repos/$repo" --jq '.permissions.admin // false')" == true ]] || fail "Sign in to a GitHub account that administers $repo."
root_files="$(gh api "repos/$repo/contents?ref=main" --jq '.[].name')"
if grep -Fxq Family-Party-Hub-0.1.0.apk <<<"$root_files" || grep -Fxq Science-Simulator-0.1.0.apk <<<"$root_files"; then
  printf '%s\n' "A version 0.1.0 APK already exists; no release was started. Check APK Shelf and the release history."
  exit 0
fi
# Never replace a previously configured environment or an existing signing identity.
envs="$(gh api "repos/$repo/environments" --paginate --jq '.environments[].name')"
if ! grep -Fxq "$environment" <<<"$envs"; then
  printf '%s' '{"deployment_branch_policy":{"protected_branches":false,"custom_branch_policies":true}}' |
    gh api -X PUT "$base" --input - >/dev/null
fi
policy="$(gh api "$base" --jq '.deployment_branch_policy.custom_branch_policies // false')"
[[ "$policy" == true ]] || fail "The existing environment needs custom branch restrictions. Configure it for main only before continuing."
rules="$(gh api "$base/deployment-branch-policies" --paginate --jq '.branch_policies[] | (.type // "branch") + ":" + .name')"
if [[ -z "$rules" ]]; then
  gh api -X POST "$base/deployment-branch-policies" -f name=main -f type=branch >/dev/null
  rules="$(gh api "$base/deployment-branch-policies" --paginate --jq '.branch_policies[] | (.type // "branch") + ":" + .name')"
fi
[[ "$rules" == branch:main ]] || fail "The existing signing environment allows branches other than main. No secrets changed."
names="$(gh secret list -R "$repo" -e "$environment" --json name --jq '.[].name')"
has(){ grep -Fxq "$1" <<<"$names"; }
if has FAMILY_TV_SIGNING_BUNDLE; then
  printf '%s\n' "Existing permanent signing identity preserved."
elif has FAMILY_TV_KEYSTORE_B64 || has FAMILY_TV_KEYSTORE_PASSWORD; then
  has FAMILY_TV_KEYSTORE_B64 && has FAMILY_TV_KEYSTORE_PASSWORD || fail "Incomplete previous signing setup. Recover the original key before proceeding."
  printf '%s\n' "Existing permanent signing identity preserved."
else
  # One encrypted Actions secret avoids mismatched key/password updates.
  # Temporary private files stay in the owner's app-private home and are erased on exit.
  work="$(mktemp -d "$HOME/.family-tv-signing.XXXXXX")"
  trap 'rm -rf "$work"' EXIT
  recovery="$HOME/.local/share/family-tv-signing"
  mkdir -p "$recovery"
  chmod 700 "$recovery"
  [[ ! -L "$recovery" && ! -L "$recovery/bundle" ]] || fail "Unexpected recovery path. No signing changes made."
  if [[ -f "$recovery/bundle" ]]; then
    # Reuse a locally retained identity if a prior secret-upload attempt failed.
    sed -n '1p' "$recovery/bundle" > "$work/pass"
    sed '1d' "$recovery/bundle" | base64 --decode > "$work/family-tv.p12"
    openssl pkcs12 -in "$work/family-tv.p12" -passin "file:$work/pass" -noout
  else
    openssl rand -hex 32 > "$work/pass"
    cp "$work/pass" "$work/passin"
    openssl req -new -x509 -newkey rsa:3072 -sha256 -days 10000 \
      -subj '/CN=Family Fire TV' -keyout "$work/key.pem" -out "$work/cert.pem" \
      -passout "file:$work/pass" >/dev/null 2>&1
    openssl pkcs12 -export -name family-tv -inkey "$work/key.pem" -in "$work/cert.pem" \
      -passin "file:$work/passin" -passout "file:$work/pass" -out "$work/family-tv.p12"
    openssl pkcs12 -in "$work/family-tv.p12" -passin "file:$work/pass" -noout
    { cat "$work/pass"; base64 < "$work/family-tv.p12" | tr -d '\n'; printf '\n'; } > "$work/bundle"
    (set -o noclobber; cat "$work/bundle" > "$recovery/bundle")
    chmod 600 "$recovery/bundle"
  fi
  gh secret set FAMILY_TV_SIGNING_BUNDLE -R "$repo" -e "$environment" < "$recovery/bundle"
  names="$(gh secret list -R "$repo" -e "$environment" --json name --jq '.[].name')"
  has FAMILY_TV_SIGNING_BUNDLE || fail "GitHub did not confirm the secret; keep the local recovery copy."
  printf '%s\n' "Permanent signing configured. Private recovery copy retained on this device; do not share it."
fi
gh workflow run family-tv-release.yml -R "$repo" --ref main
printf '%s\n' "Release requested. Track it at https://github.com/$repo/actions/workflows/family-tv-release.yml"
