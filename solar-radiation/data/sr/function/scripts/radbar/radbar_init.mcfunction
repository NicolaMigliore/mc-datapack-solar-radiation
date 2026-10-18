# Preserve existing UUID bars and their offline-owner registry on reload.
execute unless data storage sr:radbar players run data modify storage sr:radbar players set value []
function sr:scripts/radbar/cleanup_legacy
function sr:scripts/radbar/radbar_main
