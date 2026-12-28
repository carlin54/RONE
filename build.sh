#!/usr/bin/env bash
# One command to build and test RONE. Needs a JDK 17 or newer (the code targets Java 8,
# but the tests use newer libraries). Maven is fetched by ./mvnw if it is not installed.
#
#   ./build.sh              clean build, every test, the self-test, and the gadget zip
#   ./build.sh quick        build the gadget zip without running tests
#   ./build.sh release      copy the built zip to download/ and put its SHA-256 in the README
#   ./build.sh test         run the tests only
#   ./build.sh selftest     run the headless self-test on the built gadget
#                           (uses $JAVA8_HOME/bin/java if set, to check on Java 8)
#   ./build.sh screenshots  regenerate doc/images/manual/*.png for the README
#   ./build.sh run          start RONE from the built gadget folder
#   ./build.sh livecheck    run every plugin search against the live services
#                           (needs internet; uses $JAVA8_HOME/bin/java if set)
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
    echo "== Gadget: rone-gadget/target/619b7ead-7275-41f3-b130-604bdb743946.zip (unpacked in $GADGET)"
    ;;
  quick)
    "${MVN[@]}" clean package -DskipTests
    echo "== Gadget: rone-gadget/target/619b7ead-7275-41f3-b130-604bdb743946.zip"
    ;;
  release)
    zip=619b7ead-7275-41f3-b130-604bdb743946.zip
    cp "rone-gadget/target/$zip" "download/$zip"
    if command -v sha256sum >/dev/null 2>&1; then sum=$(sha256sum "download/$zip"); else sum=$(shasum -a 256 "download/$zip"); fi
    sed -i.bak -E "s/^SHA-256: \`[0-9a-f]{64}\`/SHA-256: \`${sum%% *}\`/" README.md && rm README.md.bak
    echo "== download/$zip, SHA-256 ${sum%% *} (written to README.md)"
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
  livecheck)
    [[ -d "$GADGET" ]] || "${MVN[@]}" package -DskipTests
    rm -rf target/livecheck && mkdir -p target/livecheck
    cp=$(ls "$GADGET"/RONE-*.jar "$GADGET"/plugins/*.jar | tr '\n' ':')
    javac --release 8 -nowarn -d target/livecheck -cp "$cp" tools/livecheck/rone/plugins/LiveCheck.java
    (cd target/livecheck && jar cf ../livecheck.jar .)
    java="${JAVA8_HOME:+$JAVA8_HOME/bin/}java"
    "$java" -cp "${cp}target/livecheck.jar" rone.plugins.LiveCheck
    ;;
  *)
    sed -n '2,17p' "$0"; exit 2
    ;;
esac
