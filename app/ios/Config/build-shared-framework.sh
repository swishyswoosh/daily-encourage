#!/bin/sh
set -eu

repo=$(cd "$SRCROOT/../.." && pwd)
case "$CONFIGURATION" in
    Debug) taskConfiguration=Debug; outputConfiguration=debugFramework ;;
    Release) taskConfiguration=Release; outputConfiguration=releaseFramework ;;
    *) echo "error: Unsupported Xcode configuration: $CONFIGURATION" >&2; exit 1 ;;
esac

# Xcode can ask for both simulator architectures in a generic simulator build.
frameworkName=DailyEncouragementCore
firstFramework=
secondFramework=
set --
for architecture in $ARCHS; do
    case "$PLATFORM_NAME:$architecture" in
        iphoneos:arm64) taskTarget=IosArm64; outputTarget=iosArm64 ;;
        iphonesimulator:arm64) taskTarget=IosSimulatorArm64; outputTarget=iosSimulatorArm64 ;;
        iphonesimulator:x86_64) taskTarget=IosX64; outputTarget=iosX64 ;;
        *) echo "error: Unsupported iOS architecture: $PLATFORM_NAME $architecture" >&2; exit 1 ;;
    esac
    set -- "$@" "link${taskConfiguration}Framework${taskTarget}"
    framework="$repo/shared/build/bin/$outputTarget/$outputConfiguration/$frameworkName.framework"
    if [ -z "$firstFramework" ]; then
        firstFramework=$framework
    else
        secondFramework=$framework
    fi
done
if [ "$#" -eq 0 ]; then
    echo "error: Xcode did not select an architecture for the Kotlin framework." >&2
    exit 1
fi

"$repo/gradlew" --project-dir "$repo/shared" --console=plain "$@"
mkdir -p "$BUILT_PRODUCTS_DIR"
staging=$(mktemp -d "$BUILT_PRODUCTS_DIR/KotlinFramework.XXXXXX")
trap 'rm -rf "$staging"' EXIT HUP INT TERM
/usr/bin/ditto "$firstFramework" "$staging/$frameworkName.framework"
if [ -n "$secondFramework" ]; then
    /usr/bin/xcrun lipo -create "$firstFramework/$frameworkName" "$secondFramework/$frameworkName" \
        -output "$staging/$frameworkName.framework/$frameworkName"
fi
destination="$BUILT_PRODUCTS_DIR/$frameworkName.framework"
rm -rf "$destination"
mv "$staging/$frameworkName.framework" "$destination"
