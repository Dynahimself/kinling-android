#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build
exec 9>build/remote.lock
flock 9
host=${BUILD_HOST:-}
if [[ -z $host ]]; then
    for candidate in desktop laptop; do
        if ssh -o BatchMode=yes -o ConnectTimeout=4 "$candidate" true 2>/dev/null; then
            host=$candidate
            break
        fi
    done
fi
[[ "$host" == desktop || "$host" == laptop ]] || { echo "Need a reachable desktop or laptop" >&2; exit 1; }
stage=.cache/kinling-build
echo "Building Kinling on $host"
if (( !$# )); then set -- testDebugUnitTest --rerun assembleDebug assembleRelease; fi
rsync -az --delete --exclude=.git --exclude=build --exclude=.gradle --exclude=.kotlin \
    --exclude=local.properties --exclude='*.jks' --exclude='*.keystore' --exclude=keystore.properties \
    ./ "$host:$stage/"
printf -v tasks ' %q' "$@"
result=0
ssh "$host" "bash -s --$tasks" <<'REMOTE' || result=$?
set -euo pipefail
umask 077
cd "$HOME/.cache/kinling-build"
export ANDROID_HOME="$HOME/Android/Sdk"
java=/nix/store/74icc1j3bvsjqs51mih1qh9gafawpdq2-openjdk-21.0.13.0.2+1/bin/java
if [[ ! -x $java ]]; then
    for java in /nix/store/*openjdk-21*/bin/java; do [[ -x "$java" ]] && break; done
fi
test -x "$java"
export JAVA_HOME="${java%/bin/java}"
export PATH="$JAVA_HOME/bin:$PATH"
dist="$HOME/.gradle/kinling"
mkdir -p "$dist"
gradle="$dist/gradle-9.5.0/bin/gradle"
if [[ ! -x "$gradle" ]]; then
    zip="$dist/gradle-9.5.0-bin.zip"
    curl -fsSL --retry 3 https://services.gradle.org/distributions/gradle-9.5.0-bin.zip -o "$zip"
    echo "553c78f50dafcd54d65b9a444649057857469edf836431389695608536d6b746  $zip" | sha256sum -c -
    unzip -qo "$zip" -d "$dist"
    rm "$zip"
fi
release=false
debug=false
for task in "$@"; do
    case "${task##*:}" in
        assembleDebug|packageDebug) debug=true ;;
        assembleRelease|packageRelease|bundleRelease) release=true ;;
        assemble|build) release=true; debug=true ;;
    esac
done
if $release; then
    config="$HOME/.config/kinling"
    mkdir -p "$config"
    props="$config/keystore.properties"
    store="$config/release.jks"
    if [[ ! -e "$store" && ! -e "$props" ]]; then
        sealed=$(head -c 36 /dev/urandom | base64 | systemd-creds encrypt --user --name=kinling - - | base64 -w0)
        printf 'storeFile=%s\nkeyAlias=kinling\nsealedPassword=%s\n' "$store" "$sealed" > "$props.new"
        KINLING_SIGNING_SECRET=$(echo "$sealed" | base64 -d | systemd-creds decrypt --user --name=kinling - -)
        export KINLING_SIGNING_SECRET
        keytool -genkeypair -alias kinling -keyalg RSA -keysize 3072 -validity 10000 \
            -keystore "$store" -storetype PKCS12 -storepass:env KINLING_SIGNING_SECRET \
            -dname "CN=Kinling, O=Dyna" -noprompt
        mv "$props.new" "$props"
    fi
    test -s "$store" && test -s "$props" || { echo 'Incomplete signing credentials' >&2; exit 1; }
    KINLING_SIGNING_SECRET=$(sed -n 's/^sealedPassword=//p' "$props" | base64 -d | systemd-creds decrypt --user --name=kinling - -)
    test -n "$KINLING_SIGNING_SECRET"
    export KINLING_SIGNING_SECRET
fi
nice -n 10 ionice -c 3 "$gradle" --max-workers=4 --no-daemon \
    -Dorg.gradle.jvmargs="-Xmx3072m -XX:MaxMetaspaceSize=768m" "$@"
unset KINLING_SIGNING_SECRET
sdk="$ANDROID_HOME/build-tools/36.1.0"
[[ -x "$sdk/dexdump" ]] || sdk="$ANDROID_HOME/build-tools/36.0.0"
verify_apk() {
    local apk="app/build/outputs/apk/$1/app-$1.apk" entries abi
    java -jar "$sdk/lib/apksigner.jar" verify --verbose --print-certs "$apk"
    "$sdk/aapt2" dump badging "$apk" | grep -E '^(package:|minSdkVersion:|targetSdkVersion:|application:|launchable-activity:)'
    "$sdk/dexdump" "$apk" | awk '
        /Class descriptor.*Ldev\/dyna\/kinling\/MainActivity;/ { activity=1; in_workdb=0; print }
        /Class descriptor.*Ldev\/dyna\/kinling\/KinlingApp;/ { app=1; in_workdb=0; print }
        /Class descriptor.*Landroidx\/work\/impl\/WorkDatabase_Impl;/ { in_workdb=1; print; next }
        /Class descriptor/ { in_workdb=0 }
        in_workdb && /name.*: .<init>./ { workdb_init=1 }
        END { exit !(activity && app && workdb_init) }'
    # Saved state brings these back by name.
    "$sdk/dexdump" "$apk" | awk '
        /Class descriptor/ { split($0, at, "\047"); class=at[2] }
        /name +: / { split($0, at, "\047"); seen[class at[2]]=1 }
        END {
            count=split("Tab;PLAY Tab;TELEMETRY Tab;SETTINGS OpenSheet;NONE OpenSheet;FAIRNESS OpenSheet;NEW_RUN " \
                "settings/SettingsTab;THEME settings/SettingsTab;PIECES settings/SettingsTab;FEEL settings/SettingsTab;DATA", names, " ")
            for (i=1; i<=count; i++) if (!("Ldev/dyna/nullblock/ui/" names[i] in seen)) { print "Renamed: " names[i]; lost=1 }
            if (!lost) print "Verified saved enum names"
            exit lost
        }'
    entries=$(unzip -Z1 "$apk")
    for abi in arm64-v8a x86_64 x86; do
        grep -q "^lib/$abi/.*\.so$" <<<"$entries" || { echo "Missing $abi" >&2; exit 1; }
        echo "Verified $abi"
    done
    stat -c '%n: %s bytes' "$apk"
}
if $debug; then verify_apk debug; fi
if $release && [[ " $* " != *"bundleRelease"* ]]; then
    test -s app/build/outputs/mapping/release/mapping.txt
    verify_apk release
fi
REMOTE
if ssh "$host" "test -d $stage/app/build"; then
    mkdir -p app/build
    rsync -az --delete --include='/reports/***' --include='/test-results/***' --include='/screenshots/***' \
        --include='/outputs/' --include='/outputs/apk/***' --include='/outputs/mapping/***' \
        --exclude='*' "$host:$stage/app/build/" app/build/
fi
exit "$result"
