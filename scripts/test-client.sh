#!/usr/bin/env bash
# One test RuneLite with all of your plugin projects in it.
#
#   scripts/test-client.sh              start it with every plugin project found
#   scripts/test-client.sh become-crab  start it with this plugin and only the named folders
#   scripts/test-client.sh --icon       make the Crab Training Lab desktop icon start this
#   scripts/test-client.sh --undo-icon  put the icon back how it was
#   scripts/test-client.sh --split      make a second desktop icon, with a plugin per skill like everyone else gets them
#   scripts/test-client.sh --share      use your normal plugins and settings, and one set of farming times for both
#   scripts/test-client.sh --unshare    go back to settings of its own
#
# On its own it never touches your normal RuneLite. With --share both use one settings folder, and this one gets a profile in it
# called "Plugin test", so switching a plugin off here leaves your own profile alone. Logins aren't shared.
set -euo pipefail
here="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
projects="${NASP_PROJECTS:-$HOME/Projects}"
state="$HOME/.local/share/plugin-test-client"
log="$state/last-start.log"
mkdir -p "$state"

stop() {
	echo "STOPPED: $1"
	command -v notify-send >/dev/null && notify-send "Plugin test client" "$1" || true
	exit 1
}

find_test_home() {
	test_home="${NASP_TEST_HOME:-}"
	if [[ -z "$test_home" ]]; then
		test_home="$(find "$projects" -maxdepth 4 -type d -name .runelite -printf '%T@ %h\n' 2>/dev/null | sort -rn | head -n 1 | cut -d' ' -f2- || true)"
	fi
	[[ -n "$test_home" && "$test_home" != "$HOME" ]] || stop "Could not find your RuneLite test profile in $projects. Nothing was started."
	settings="$test_home/.runelite/profiles2"
	own="$test_home/.runelite/profiles2-own"
}

# --- settings shared with the normal RuneLite ---

# Settings folders of every RuneLite outside of Projects, the one used last first.
find_normal() {
	local place
	for place in "$HOME/.runelite" "$HOME/.var/app" "$HOME/.local/share" "$HOME/Games" "$HOME/.wine"; do
		[[ -e "$place" ]] && find "$place" -maxdepth 9 -type f -path '*/.runelite/profiles2/profiles.json' -printf '%h\n' 2>/dev/null
	done | while IFS= read -r folder; do
		[[ "$(realpath "$folder")" == "$(realpath "$projects")"/* ]] && continue
		printf '%s %s\n' "$(find "$folder" -maxdepth 1 -name '*.properties' -printf '%T@\n' 2>/dev/null | sort -rn | head -n 1)" "$(realpath "$folder")"
	done | sort -rn | cut -d' ' -f2- | awk '!seen[$0]++'
}

must_be_closed() {
	! pgrep -f 'net\.runelite\.|RuneLite\.jar|RuneLite\.AppImage|--developer-mode' >/dev/null || stop "Close every RuneLite first, then try again. Nothing was changed."
}

if [[ "${1:-}" == "--share" ]]; then
	find_test_home
	[[ ! -L "$settings" ]] || stop "It's already sharing: $(readlink "$settings")"
	[[ ! -e "$own" ]] || stop "There's already a $own, so I'm not sure what to do. Nothing was changed."
	must_be_closed
	if [[ -n "${NASP_NORMAL_SETTINGS:-}" ]]; then
		normals=("$NASP_NORMAL_SETTINGS")
	else
		mapfile -t normals < <(find_normal)
	fi
	((${#normals[@]})) && [[ -f "${normals[0]}/profiles.json" ]] || stop "I couldn't find your normal RuneLite's settings. Nothing was changed."
	normal="${normals[0]}"
	backup="$state/normal-settings-$(date +%Y%m%d-%H%M%S)"
	cp -a "$normal" "$backup"
	echo "Your normal RuneLite: $normal"
	for other in "${normals[@]:1}"; do echo "  (also found, and not used: $other)"; done
	echo "Backup of it:         $backup"
	mkdir -p "$settings"
	python3 "$here/scripts/share-settings.py" import "$normal" "$settings" || stop "Couldn't bring over the farming times. Nothing was switched over."
	python3 "$here/scripts/share-settings.py" profile "$normal" "$settings" || stop "Couldn't make the test profile. Nothing was switched over."
	mv "$settings" "$own"
	ln -s "$normal" "$settings"
	echo "Done. Start it from the icon like always. scripts/test-client.sh --unshare goes back."
	exit 0
fi

if [[ "${1:-}" == "--unshare" ]]; then
	find_test_home
	[[ -L "$settings" ]] || stop "It isn't sharing, so there's nothing to undo."
	must_be_closed
	rm "$settings"
	[[ ! -d "$own" ]] || mv "$own" "$settings"
	echo "Done. The test client has its own settings again, from before you shared them."
	echo "Your normal RuneLite keeps its settings. You can delete the profile \"Plugin test\" there."
	exit 0
fi

# --- desktop icon ---

find_icons() {
	local desktop
	desktop="$(xdg-user-dir DESKTOP 2>/dev/null || echo "$HOME/Desktop")"
	find -L "$desktop" "$HOME/Desktop" "$HOME/.local/share/applications" -maxdepth 2 -name '*.desktop' -type f 2>/dev/null \
		-exec grep -l -i -E '^Name=.*(crab|combat) training lab' {} + | while IFS= read -r f; do realpath "$f"; done | sort -u
}

if [[ "${1:-}" == "--icon" ]]; then
	mapfile -t icons < <(find_icons)
	((${#icons[@]})) || stop "I couldn't find a desktop icon named Crab Training Lab. Nothing was changed."
	for icon in "${icons[@]}"; do
		backup="$state/$(echo "$icon" | tr '/ ' '__').bak"
		[[ -e "$backup" ]] || cp "$icon" "$backup"
		echo "Icon:    $icon"
		echo "Was:     $(grep -m1 '^Exec=' "$icon" || echo 'no Exec line')"
		# Rewriting in place keeps the file's permissions and its "allowed to launch" mark.
		new="$(awk -v exec="Exec=\"$here/scripts/test-client.sh\"" '
			/^\[/ { main = ($0 == "[Desktop Entry]") }
			main && /^Exec=/ { if (!done) print exec; done = 1; next }
			main && /^(TryExec|Path)=/ { next }
			{ print }' "$icon")"
		printf '%s\n' "$new" >"$icon"
		echo "Now:     $(grep -m1 '^Exec=' "$icon")"
	done
	echo "Done. scripts/test-client.sh --undo-icon puts it back."
	exit 0
fi

if [[ "${1:-}" == "--undo-icon" ]]; then
	mapfile -t icons < <(find_icons)
	restored=0
	for icon in "${icons[@]}"; do
		backup="$state/$(echo "$icon" | tr '/ ' '__').bak"
		if [[ -e "$backup" ]]; then
			cat "$backup" >"$icon"
			rm "$backup"
			echo "Put back: $icon"
			restored=1
		fi
	done
	((restored)) || stop "There was nothing to put back."
	exit 0
fi

# --- a plugin per skill ---

# Gets a branch into a folder of its own, or updates it if it's there.
get_branch() {
	local folder="$projects/$1" branch="$2"
	if [[ ! -e "$folder" ]]; then
		git clone --quiet --branch "$branch" "$(git -C "$here" remote get-url origin)" "$folder" || stop "Couldn't download $1. No icon was made."
	else
		git -C "$folder" remote set-branches --add origin "$branch" && git -C "$folder" fetch --quiet origin || stop "Couldn't update $folder. No icon was made."
		git -C "$folder" switch --quiet "$branch" || stop "There are changes of your own in $folder. No icon was made."
		git -C "$folder" merge --ff-only --quiet "origin/$branch" || stop "Couldn't update $folder. No icon was made."
	fi
	echo "$1: $(git -C "$folder" log -1 --format='%h %s') [$branch]"
}

if [[ "${1:-}" == "--split" ]]; then
	get_branch nasp-farming dev/nasp-farming
	get_branch nasp-sailing dev/nasp-sailing
	get_branch nasp-construction dev/nasp-construction
	desktop="$(xdg-user-dir DESKTOP 2>/dev/null || echo "$HOME/Desktop")"
	mkdir -p "$desktop"
	icon="$desktop/NASP Split Test.desktop"
	cat >"$icon" <<-END
		[Desktop Entry]
		Type=Application
		Name=NASP Split Test
		Comment=RuneLite with NASP-Farming, NASP-Sailing and NASP-Construction, like everyone else gets them
		Exec="$projects/nasp-farming/scripts/test-client.sh"
		Icon=$projects/nasp-farming/icon.png
		Terminal=false
	END
	chmod +x "$icon"
	touch "$state/split-made"
	command -v notify-send >/dev/null && notify-send "Plugin test client" "There's a new icon on your desktop: NASP Split Test" || true
	echo "Done. There's an icon on your desktop called NASP Split Test. Your other icon still starts the version with every skill."
	exit 0
fi

# --- start ---

exec > >(tee "$log") 2>&1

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
[[ -n "$java_home" ]] || stop "Could not find Java 17 to 23. Nothing was started."

find_test_home

# Gets the newest version: from the branch the folder is on, and from main if that has gone further since. A branch with work of
# its own stays as it is, and git never touches changed files.
update() {
	local newer
	git -C "$1" fetch --quiet origin || echo "  (couldn't look for updates to $(basename "$1"))"
	for newer in '@{upstream}' origin/main; do
		if git -C "$1" merge-base --is-ancestor HEAD "$newer" 2>/dev/null; then
			git -C "$1" merge --ff-only --quiet "$newer" || echo "  (couldn't update $(basename "$1"), using what's there. The reason is above)"
		fi
	done
}

version_of() { sed -n 's/^version=//p'; }

describe() {
	printf '  %-28s %s\n' "$(sed -n 's/^displayName=//p' "$1/runelite-plugin.properties")" \
		"$(git -C "$1" log -1 --format='%h %s' 2>/dev/null) [$(git -C "$1" branch --show-current 2>/dev/null)]"
}

# Every project under Projects with a plugin of ours. If there are copies, the one with the newest commit wins.
declare -A folder_for newest_for
while IFS= read -r about; do
	folder="$(cd "$(dirname "$about")" && pwd)"
	plugin="$(sed -n 's/^plugins=//p' "$about")"
	[[ "$folder" != "$here" && "$plugin" == com.keida.* && "$plugin" != com.keida.nasp* ]] || continue
	if (($#)); then
		wanted=0
		for name in "$@"; do [[ "$(basename "$folder")" == "$name" ]] && wanted=1; done
		((wanted)) || continue
	fi
	date="$(git -C "$folder" log -1 --format=%ct 2>/dev/null || echo 0)"
	if [[ -z "${folder_for[$plugin]:-}" ]] || ((date > newest_for[$plugin])); then
		folder_for[$plugin]="$folder"
		newest_for[$plugin]="$date"
	fi
done < <(find "$projects" -maxdepth 4 -name runelite-plugin.properties -not -path '*/build/*' -not -path '*/.*/*' 2>/dev/null | sort)

echo "Plugins:"
update "$here"
describe "$here"
version="$(version_of <"$here/runelite-plugin.properties")"
newest="$(git -C "$here" show origin/main:runelite-plugin.properties 2>/dev/null | version_of || true)"
if [[ -n "$newest" && "$newest" != "$version" && "$(printf '%s\n' "$version" "$newest" | sort -V | tail -n 1)" == "$newest" ]]; then
	echo "NOT THE NEWEST: this is $version, and $newest is out."
	command -v notify-send >/dev/null && notify-send -u critical "Plugin test client" "This is version $version of the skilling plugin, and $newest is out. It couldn't be updated. Details are in $log" || true
fi
alongside=""
for plugin in "${!folder_for[@]}"; do
	folder="${folder_for[$plugin]}"
	update "$folder"
	describe "$folder"
	alongside="$alongside:$folder"
done
echo "Java:         $java_home"
echo "Test profile: $test_home"
shared=()
if [[ -L "$settings" ]]; then
	[[ -f "$settings/profiles.json" ]] || stop "The settings of your normal RuneLite aren't at $(readlink "$settings") any more. Nothing was started."
	python3 "$here/scripts/share-settings.py" profile "$(realpath "$settings")" "$own" || stop "Couldn't get the profile for the test client ready. Details are in $log"
	shared=("-PtestProfile=Plugin test")
	echo "Settings:     shared with $(readlink "$settings")"
fi
echo "Starting. The first time takes a few minutes."
command -v notify-send >/dev/null && notify-send "Plugin test client" "Starting with $((${#folder_for[@]} + 1)) plugins, skilling plugin $version" || true

export JAVA_HOME="$java_home"
cd "$here"
./gradlew --no-daemon testClient "-PtestClient=${alongside#:}" "-PdevHome=$test_home" "${shared[@]}" \
	|| stop "The test client closed with an error. Details are in $log"
