#!/usr/bin/env bash
set -Eeuo pipefail
cd "$(dirname "$0")/../.."
[[ -f Backend/docker-compose.yml ]] || exit 1
export MSYS_NO_PATHCONV=1
# Another project name is used only for a second, separate copy on the same computer.
project=${AQUAWISE_PROJECT:-aquawise-ms4-complete}
old=aquawise-cp2
dc(){ docker compose -p "$project" -f Backend/docker-compose.yml "$@"; }
known(){ docker ps -aq --filter "label=com.docker.compose.project=$1"; }
restore_previous(){
  dc stop
  local ids
  ids=$(known "$old")
  if [[ -n "$ids" ]]; then
    # Use existing containers and their original configuration. No volume removal.
    docker compose -p "$old" -f Backend/docker-compose.yml start
  fi
}
# Runs a Python script inside the Docker network, in the image of the leaf service. Python is not needed on this computer.
inside(){
  local root="$PWD"
  if command -v cygpath >/dev/null; then root=$(cygpath -am "$PWD"); fi
  docker run --rm --network "${project}_default" -e PYTHONPATH=/checks \
    -v "$root/Documentation/aquawise-realm.json:/realm.json:ro" -v "$root/validation/api:/checks:ro" \
    -v "$root/Backend/leaf-screening/tests/images:/images:ro" -i "$(docker inspect -f '{{.Image}}' "$(dc ps -q leaf-screening)")" python -B -u - "$@"
}
case "${1:-}" in
 build)
  docker info >/dev/null
  dc config --quiet
  echo 'Running the Java reactor tests in a disposable Java 17 Maven container.'
  root="$PWD"
  if command -v cygpath >/dev/null; then root=$(cygpath -am "$PWD"); fi
  docker run --rm -v "$root:/input:ro" -v "$project-maven:/root/.m2" maven:3.9-eclipse-temurin-17-alpine sh -ec '
    mkdir /build && cd /build
    cp /input/pom.xml . && cp -R /input/Backend .
    mvn -B -ntp clean test'
  dc build
  echo 'BUILD OK. The original containers are unchanged.'
  ;;
 start)
  dc config --quiet
  if [[ -n "$(docker ps -q --filter "label=com.docker.compose.project=$old")" ]]; then
    echo 'Temporarily stopping the original AquaWise stack to free the ports.'
    docker compose -p "$old" -f Backend/docker-compose.yml stop
    trap 'echo "Could not start the new stack. Restoring the original stack."; restore_previous; exit 1' ERR
  fi
  dc up -d --no-build --wait --wait-timeout 600
  trap - ERR
  dc ps
  echo 'STACK UP. Now run check.cmd test.'
  ;;
 test)
  echo 'Creates dedicated test farms, plots, a planting, a journal entry and leaf checks. Only its own plan will be deleted.'
  if [[ "${2:-}" == no-model ]]; then
    # Hides the model file for a moment: colours must still work. The container is then created again from its image.
    trap 'dc up -d --no-build --no-deps --force-recreate --wait leaf-screening' EXIT
    dc exec -T leaf-screening mv /app/app/model/convnext-tiny-field-int8.onnx /tmp/
    dc restart leaf-screening
    dc up -d --no-build --no-deps --wait leaf-screening
    inside no-model < validation/leaf-ai/leaf_scenario.py
  else
    inside < validation/ms4/scenario.py
    inside < validation/leaf-ai/leaf_scenario.py
    inside < validation/api/api_audit.py
  fi
  ;;
 demo-data) inside "${2:-farmer}" < validation/demo/demo_data.py ;;
 status) dc ps -a ;;
 restore) restore_previous ;;
 bundle)
  branch=$(git branch --show-current)
  [[ -n "$branch" && -z "$(git status --porcelain)" ]] || { echo 'Commit your changes first, on a branch.'; exit 1; }
  out="$HOME/AquaWise-$(git rev-parse --short HEAD).bundle"
  [[ ! -e "$out" ]] || { echo "File exists: $out"; exit 1; }
  git bundle create "$out" "refs/heads/$branch"
  git bundle verify "$out"
  echo "Git source and history only: $out"
  ;;
 *) echo 'Use build | start | status | test | test no-model | demo-data | restore | bundle'; exit 2 ;;
esac
