#!/usr/bin/env bash
# Runs the leaf experiment beside the normal application. It never touches the project aquawise-ms4-complete.
set -Eeuo pipefail
cd "$(dirname "$0")/../.."
export MSYS_NO_PATHCONV=1
project=aquawise-leaf-ai
here=validation/leaf-ai
dc(){ docker compose -p "$project" --project-directory Backend -f Backend/docker-compose.yml -f "$here/compose.isolated.yml" "$@"; }
# The login page and the browser use other ports here, so two shared files are copied and only their ports change.
prepare(){
  mkdir -p Backend/isolated
  sed 's/localhost:4200/localhost:4300/g' Documentation/aquawise-realm.json > Backend/isolated/aquawise-realm.json
  sed 's#^server {#server {\n    sub_filter_types application/javascript;\n    sub_filter_once off;\n    sub_filter "localhost:8180" "localhost:8280";#' \
    Frontend/nginx.conf > Backend/isolated/nginx.conf
}
root(){ if command -v cygpath >/dev/null; then cygpath -am "$PWD"; else echo "$PWD"; fi; }
inside(){ docker run --rm --network "${project}_default" -v "$(root)/Documentation/aquawise-realm.json:/realm.json:ro" \
  -v "$(root)/Backend/leaf-screening/tests/images:/images:ro" -i "$(dc images -q leaf-screening)" python -u - "$@"; }
case "${1:-}" in
  start) prepare; dc build; dc up -d --no-build --wait --wait-timeout 600; echo 'Open http://localhost:4300 (a private window keeps the two logins apart).' ;;
  test) inside < validation/ms4/scenario.py; inside < "$here/leaf_scenario.py" ;;
  no-model) prepare; LEAF_MODEL_PATH=/missing.onnx dc up -d --no-build --no-deps --wait leaf-screening ;;
  model) prepare; dc up -d --no-build --no-deps --wait leaf-screening ;;
  status) dc ps ;;
  stop) dc stop ;;
  *) echo 'Use start | test | no-model | model | status | stop'; exit 2 ;;
esac
