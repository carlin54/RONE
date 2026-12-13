#!/usr/bin/env bash
# One command to build and test RONE. Needs a JDK 17 or newer (the code targets Java 8,
# but the tests use newer libraries). Maven is fetched by ./mvnw if it is not installed.
#
#   ./build.sh              clean build, every test, the self-test, and the gadget zip
#   ./build.sh quick        build the gadget zip without running tests
#   ./build.sh test         run the tests only
#   ./build.sh selftest     run the headless self-test on the built gadget
#                           (uses $JAVA8_HOME/bin/java if set, to check on Java 8)
#   ./build.sh screenshots  regenerate doc/images/manual/*.png for the README
#   ./build.sh run          start RONE from the built gadget folder
#
# On Linux without a display the UI tests run under xvfb-run when it is installed,
# and are skipped (not failed) when it is not.
set -euo pipefail
cd "$(dirname "$0")"

if command -v mvn >/dev/null 2>&1; then MVN=(mvn -B); else MVN=(./mvnw -B); fi
GADGET=rone-gadget/target/gadget

with_display() {
  if [[ "$(uname -s)" == Linux && -z "${DISPLAY:-}" ]] && command -v xvfb-run >/dev/null 2>&1; then
    xvfb-run -a -s "-screen 0 1920x1080x24" "$@"
  else
    "$@"
  fi
}

selftest() {
  local java="${JAVA8_HOME:+$JAVA8_HOME/bin/}java"
  echo "== Self-test with $("$java" -version 2>&1 | head -1)"
  (cd "$GADGET" && "$java" -Djava.awt.headless=true -cp RONE-*.jar rone.app.SelfTest)
}

case "${1:-all}" in
  all)
    with_display "${MVN[@]}" clean verify
    selftest
    echo "== Gadget: rone-gadget/target/RONE-gadget-*.zip (unpacked in $GADGET)"
    ;;
  quick)
    "${MVN[@]}" clean package -DskipTests
    echo "== Gadget: rone-gadget/target/RONE-gadget-*.zip"
    ;;
  test)
    with_display "${MVN[@]}" verify
    ;;
  selftest)
    selftest
    ;;
  screenshots)
    "${MVN[@]}" install -DskipTests
    mkdir -p doc/images/manual
    with_display "${MVN[@]}" test -pl rone-app -Dtest=ManualScreenshots \
      -Dsurefire.failIfNoSpecifiedTests=false "-Drone.screenshots=$PWD/doc/images/manual"
    ;;
  run)
    (cd "$GADGET" && java -jar RONE-*.jar)
    ;;
  *)
    sed -n '2,15p' "$0"; exit 2
    ;;
esac
