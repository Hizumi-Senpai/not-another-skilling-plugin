#!/usr/bin/env bash
# Starts a test RuneLite with only Not Another Skilling Plugin in it, and none of the other projects.
exec "$(dirname "${BASH_SOURCE[0]}")/test-client.sh" no-other-projects
