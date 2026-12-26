#!/usr/bin/env bash
# Starts a test RuneLite with Not Another Skilling Plugin in it.
# It reuses the test profile and Java of an existing plugin project, so your normal RuneLite is never touched.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
projects="${NASP_PROJECTS:-$HOME/Projects}"

java_home="${NASP_JAVA_HOME:-}"
if [[ -z "$java_home" ]]; then
	while IFS= read -r javac; do
		version="$("$javac" -version 2>&1 | sed -nE 's/.*javac ([0-9]+).*/\1/p')"
		if [[ -n "$version" ]] && ((version >= 17 && version <= 23)); then
			java_home="$(cd "$(dirname "$javac")/.." && pwd)"
			break
		fi
	done < <(find -L "$projects" /usr/lib/jvm "$HOME/.jdks" "$HOME/.gradle/jdks" "$HOME/.local/share" "$HOME/.sdkman/candidates/java" \
		-maxdepth 6 -type f -path '*/bin/javac' 2>/dev/null || true)
fi
if [[ -z "$java_home" ]]; then
	echo "STOPPED: could not find Java 17 to 23. Nothing was started."
	exit 1
fi

test_home="${NASP_TEST_HOME:-}"
if [[ -z "$test_home" ]]; then
	test_home="$(find "$projects" -maxdepth 4 -type d -name .runelite -printf '%T@ %h\n' 2>/dev/null | sort -rn | head -n 1 | cut -d' ' -f2- || true)"
fi
if [[ -z "$test_home" || "$test_home" == "$HOME" ]]; then
	echo "STOPPED: could not find your RuneLite test profile in $projects. Nothing was started."
	exit 1
fi

if ! git -C "$here" pull --ff-only --quiet; then
	echo "Could not get the newest version, starting the one you have."
fi
echo "Version:      $(git -C "$here" log -1 --format='%h %s')"
echo "Java:         $java_home"
echo "Test profile: $test_home"
echo "Starting. The first time takes a few minutes."
export JAVA_HOME="$java_home"
cd "$here"
exec ./gradlew --no-daemon run "-PdevHome=$test_home"
