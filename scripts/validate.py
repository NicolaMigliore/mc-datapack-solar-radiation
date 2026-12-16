"""Validate with a Java 25 JDK and an official Minecraft 26.4 server JAR.

Usage: python scripts/validate.py --server-jar /path/to/server.jar
All Minecraft output, packs, and world data stay in a new temporary directory.
Uses Mojang's GameTest entry point; does not start a public multiplayer server.
"""

import argparse
import hashlib
import json
import os
import platform
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
import xml.etree.ElementTree as ET
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]


def pack_fingerprint():
    digest = hashlib.sha256()
    for folder in ("solar-radiation", "solar-radiation-resourcepack"):
        for path in sorted((ROOT / folder).rglob("*")):
            if path.is_file():
                digest.update(path.relative_to(ROOT).as_posix().encode())
                digest.update(b"\0")
                digest.update(path.read_bytes())
    return digest.hexdigest()


def unique_keys(pairs):
    result = {}
    for key, value in pairs:
        if key in result:
            raise ValueError(f"Duplicate JSON key: {key}")
        result[key] = value
    return result


def validate_translations():
    languages = ROOT / "solar-radiation-resourcepack/assets/sr/lang"
    english = json.loads((languages / "en_us.json").read_text(encoding="utf-8"), object_pairs_hook=unique_keys)
    for path in languages.glob("*.json"):
        entries = json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique_keys)
        if not all(isinstance(value, str) for value in entries.values()):
            raise ValueError(f"Non-string translation in {path}")
        if set(entries) - set(english):
            raise ValueError(f"Keys absent from English in {path}: {sorted(set(entries) - set(english))}")

    references = set()

    def component(value, path):
        if isinstance(value, dict):
            if "translate" in value:
                key = value["translate"]
                if key not in english:
                    raise ValueError(f"Missing English translation {key} in {path}")
                if value.get("fallback") != english[key]:
                    raise ValueError(f"Missing or outdated English fallback for {key} in {path}")
                references.add(key)
            for entry in value.values():
                component(entry, path)
        elif isinstance(value, list):
            for entry in value:
                component(entry, path)

    for path in (ROOT / "solar-radiation").rglob("*"):
        if path.suffix == ".json":
            component(json.loads(path.read_text(encoding="utf-8"), object_pairs_hook=unique_keys), path)
        elif path.suffix == ".mcfunction":
            for line in path.read_text(encoding="utf-8").splitlines():
                if line.lstrip().startswith("#") or '"translate"' not in line:
                    continue
                # Tellraw uses an array; bossbar names use an object, after any state predicates.
                start = line.index("[") if "tellraw " in line else line.index("{")
                component(json.loads(line[start:]), path)
    print(f"Validated {len(references)} translation keys and English fallbacks; partial locales are allowed.")


def write_json(path, value):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def validate_files():
    count = 0
    for folder in ("solar-radiation", "solar-radiation-resourcepack"):
        for path in (ROOT / folder).rglob("*"):
            if path.suffix in (".json", ".mcmeta"):
                json.loads(path.read_text(encoding="utf-8-sig"))
                count += 1
    functions = ROOT / "solar-radiation/data/sr/function"
    known = {"sr:" + p.relative_to(functions).with_suffix("").as_posix()
             for p in functions.rglob("*.mcfunction")}
    advancement_root = ROOT / "solar-radiation/data/sr/advancement"
    advancements = {"sr:" + p.relative_to(advancement_root).with_suffix("").as_posix()
                    for p in advancement_root.rglob("*.json")}
    for path in functions.rglob("*.mcfunction"):
        for line in path.read_text(encoding="utf-8").splitlines():
            if line.lstrip().startswith("#"):
                continue
            for name in re.findall(r"\bfunction\s+([a-z0-9_.-]+:[a-z0-9_./-]+)", line):
                if name not in known:
                    raise ValueError(f"Missing function {name} in {path}")
            for name in re.findall(r"\badvancement\s+(?:grant|revoke)\s+\S+\s+(?:only|from|through|until)\s+(sr:[a-z0-9_./-]+)(?=\s|$)", line):
                if name not in advancements:
                    raise ValueError(f"Missing advancement {name} in {path}")
    assets = ROOT / "solar-radiation-resourcepack/assets/sr"
    for path in (assets / "items").glob("*.json"):
        model = json.loads(path.read_text())["model"]["model"].split(":")[1]
        if not (assets / "models" / (model + ".json")).is_file():
            raise ValueError(f"Missing item model {model}")
    for path in (assets / "models/item").glob("*.json"):
        for texture in json.loads(path.read_text()).get("textures", {}).values():
            namespace, name = texture.split(":")
            if not (assets.parent / namespace / "textures" / (name + ".png")).is_file():
                raise ValueError(f"Missing item texture {texture}")
    equipment = json.loads((assets / "equipment/hazmat_suit.json").read_text())
    for layer, textures in equipment["layers"].items():
        for texture in textures:
            namespace, name = texture["texture"].split(":")
            if not (assets.parent / namespace / "textures/entity/equipment" / layer / (name + ".png")).is_file():
                raise ValueError(f"Missing equipment texture {texture}")
    for path in (assets / "post_effect").glob("*.json"):
        effect = json.loads(path.read_text())
        targets = set(effect.get("targets", {})) | {"minecraft:main"}
        for render_pass in effect["passes"]:
            if render_pass["output"] not in targets:
                raise ValueError(f"Missing post-effect target in {path}")
            for key, extension in (("vertex_shader", ".vsh"), ("fragment_shader", ".fsh")):
                namespace, shader = render_pass[key].split(":")
                if namespace == "sr" and not (assets / "shaders" / (shader + extension)).is_file():
                    raise ValueError(f"Missing shader {shader} in {path}")
            for source in render_pass.get("inputs", []):
                if source.get("target") not in targets:
                    raise ValueError(f"Missing post-effect input target in {path}")
    visuals = (functions / "scripts/radiation/update_visuals.mcfunction").read_text()
    for effect in re.findall(r"posteffect (?:add|remove) @s (sr:[a-z0-9_/-]+)", visuals):
        if not (assets / "post_effect" / (effect.split(":")[1] + ".json")).is_file():
            raise ValueError(f"Missing post effect {effect}")
    print(f"Parsed {count} JSON/metadata files; function references resolved.")
    validate_translations()


def create_tests(packs):
    pack = packs / "sr-validation"
    write_json(pack / "pack.mcmeta", {"pack": {
        "description": "Solar Radiation integration tests",
        "min_format": [129, 0], "max_format": [129, 0]}})
    data = pack / "data/sr_validation"
    write_json(data / "test_instance/totem_advancement.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:totem_advancement", "max_ticks": 60,
        "setup_ticks": 120, "structure": "minecraft:empty"})
    write_json(data / "test_instance/translations.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:translations", "max_ticks": 60,
        "setup_ticks": 120, "structure": "minecraft:empty"})
    write_json(data / "test_environment/smoke.json", {
        "type": "minecraft:function", "setup": "sr_validation:setup"})
    write_json(data / "test_instance/smoke.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "minecraft:always_pass", "max_ticks": 1,
        "setup_ticks": 180, "structure": "minecraft:empty"})
    write_json(data / "test_instance/potion_use.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:potion_use", "max_ticks": 60,
        "setup_ticks": 140, "structure": "minecraft:empty"})
    write_json(data / "test_instance/hazmat_equipment.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:hazmat_equipment", "max_ticks": 60,
        "setup_ticks": 120, "structure": "minecraft:empty"})
    write_json(data / "test_instance/radiation_visuals.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:radiation_visuals", "max_ticks": 60,
        "setup_ticks": 120, "structure": "minecraft:empty"})
    write_json(data / "test_instance/radiation_death.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:radiation_death", "max_ticks": 100,
        "setup_ticks": 120, "structure": "minecraft:empty"})
    write_json(data / "test_instance/multiplayer_radbar.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:multiplayer_radbar", "max_ticks": 100,
        "setup_ticks": 220, "structure": "minecraft:empty"})
    write_json(data / "test_instance/decontamination_trades.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:decontamination_trades", "max_ticks": 60,
        "setup_ticks": 120, "structure": "minecraft:empty"})
    write_json(data / "test_instance/exposure.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:exposure", "max_ticks": 60,
        "setup_ticks": 120, "structure": "minecraft:empty"})
    write_json(data / "test_instance/radiation_dimensions.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:radiation_dimensions", "max_ticks": 60,
        "setup_ticks": 200, "structure": "minecraft:empty"})
    functions = data / "function"
    functions.mkdir(parents=True)
    (functions / "setup.mcfunction").write_text(
        "forceload add 0 0\nschedule function sr_validation:smoke 2s\n", encoding="utf-8")
    shutil.copyfile(ROOT / "tests/smoke.mcfunction", functions / "smoke.mcfunction")
    armor = []
    for part, slot, durability in (("helmet", "head", 165), ("chestplate", "chest", 240),
                                   ("leggings", "legs", 225), ("boots", "feet", 195)):
        recipe = json.loads((ROOT / f"solar-radiation/data/sr/recipe/hazmat_{part}.json").read_text())
        item = recipe["result"]
        for damage in (0, durability - 1):
            components = dict(item["components"], damage=damage)
            spec = ",".join("minecraft:" + k.split(":")[-1] + "=" + json.dumps(v, separators=(",", ":"))
                            for k, v in components.items())
            armor += [f'item replace entity @e[tag=sr_validation,limit=1] armor.{slot} with {item["id"]}[{spec}]',
                      f'execute as @e[tag=sr_validation,limit=1] run item modify entity @s armor.{slot} sr:damage_hazmat_{part}']
            if damage:
                # The modifier's entity context observes the equipped item from
                # before modification. The next exposure update removes it.
                armor.append(f'execute as @e[tag=sr_validation,limit=1] run item modify entity @s armor.{slot} sr:damage_hazmat_{part}')
                armor.append(f'execute if items entity @e[tag=sr_validation,limit=1] armor.{slot} * run say SR_VALIDATION_FAIL: {part} breakage')
            else:
                armor.append(f'execute unless items entity @e[tag=sr_validation,limit=1] armor.{slot} {item["id"]}[minecraft:damage~{{min:1}}] run say SR_VALIDATION_FAIL: {part} durability')
    (functions / "armor.mcfunction").write_text("\n".join(armor) + "\n", encoding="utf-8")
    create_brewing_tests(functions)
    create_reagent_tests(data)


def create_reagent_tests(data):
    # Exercise the production powder crafting and brewing recipes.
    write_json(data / "test_instance/custom_reagent.json", {
        "type": "minecraft:function", "environment": "sr_validation:smoke",
        "function": "sr_validation:custom_reagent", "max_ticks": 60,
        "setup_ticks": 100, "structure": "minecraft:empty"})


def create_brewing_tests(functions):
    def spec(item, count=None):
        if isinstance(item, str):
            item = {"id": item}
        components = item.get("components", {})
        predicates = [k + "=" + json.dumps(v, separators=(",", ":"))
                      for k, v in components.items()]
        if count is not None:
            predicates.append(f"count={count}")
        suffix = ",".join(predicates)
        return item["id"] + ("[" + suffix + "]" if suffix else "")

    def stage_item(recipe):
        return json.loads((ROOT / f"solar-radiation/data/sr/recipe/brewing/{recipe}.json").read_text())["output"]

    def write(name, commands):
        (functions / (name + ".mcfunction")).write_text("\n".join(commands) + "\n", encoding="utf-8")

    def fuel(x):
        # Same fuel and brewing machinery as normal play, accelerated for tests.
        return [f"setblock {x} 99 4 minecraft:stone", f"setblock {x} 100 4 minecraft:brewing_stand",
                f"item replace block {x} 100 4 container.4 with minecraft:blaze_powder[minecraft:brewing_fuel={{uses:20,speed_multiplier:400.0}}]"]

    unstable = stage_item("unstable_copper_solution")
    drink = stage_item("decontamination_potion")
    splash = stage_item("splash_decontamination_potion")
    powder = json.loads((ROOT / "solar-radiation/data/sr/recipe/decontamination_powder.json")
                        .read_text())["result"]
    water = {"id": "minecraft:potion", "components": {"minecraft:potion_contents": {"potion": "minecraft:water"}}}
    weakness = {"id": "minecraft:potion", "components": {"minecraft:potion_contents": {"potion": "minecraft:weakness"}}}
    renamed = json.loads(json.dumps(weakness))
    renamed["components"]["minecraft:custom_name"] = unstable["components"]["minecraft:custom_name"]
    start = fuel(0)
    for slot in range(3):
        start.append(f"item replace block 0 100 4 container.{slot} with {spec(water)}")
    start.append("item replace block 0 100 4 container.3 with minecraft:fermented_spider_eye 2")
    # These stands must never brew: no stage skipping or name-only spoofing.
    negatives = [(water, powder), (weakness, "minecraft:raw_copper"), (weakness, "minecraft:bone_meal"),
                 (renamed, "minecraft:bone_meal"), (unstable, "minecraft:gunpowder")]
    for x, (item, reagent) in enumerate(negatives, 3):
        start += fuel(x) + [f"item replace block {x} 100 4 container.0 with {spec(item)}",
                           f"item replace block {x} 100 4 container.3 with {spec(reagent)} 2"]
    start.append("schedule function sr_validation:brewing_weakness 10t")
    write("brewing_start", start)

    for name, item, reagent, next_name in [
        ("weakness", weakness, powder, "unstable"),
        ("unstable", unstable, "minecraft:bone_meal", "drinkable"),
        ("drinkable", drink, "minecraft:gunpowder", "splash"),
        ("splash", splash, None, None),
    ]:
        commands = []
        for slot in range(3):
            commands.append(f"execute unless items block 0 100 4 container.{slot} {spec(item)} run say SR_VALIDATION_FAIL: {name} bottle {slot}")
        consumed = {"weakness": "minecraft:fermented_spider_eye", "unstable": powder,
                    "drinkable": "minecraft:bone_meal", "splash": "minecraft:gunpowder"}[name]
        commands.append(f"execute unless items block 0 100 4 container.3 {spec(consumed, count=1)} run say SR_VALIDATION_FAIL: {name} reagent consumption")
        for x, (unchanged, original_reagent) in enumerate(negatives, 3):
            commands += [f"execute unless items block {x} 100 4 container.0 {spec(unchanged)} run say SR_VALIDATION_FAIL: forbidden recipe {x}",
                         f"execute unless items block {x} 100 4 container.3 {spec(original_reagent, count=2)} run say SR_VALIDATION_FAIL: forbidden reagent consumption {x}"]
        if reagent:
            if name in ("unstable", "drinkable"):
                sample_slot = 2 if name == "unstable" else 1
                commands.append(f"item replace block 0 100 0 container.{sample_slot} from block 0 100 4 container.0")
            commands += [f"item replace block 0 100 4 container.3 with {spec(reagent)} 2",
                         f"schedule function sr_validation:brewing_{next_name} 10t"]
        else:
            commands.append("say SR_VALIDATION_COMPLETE")
        write("brewing_" + name, commands)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--server-jar", required=True, type=Path)
    parser.add_argument("--client-jar", type=Path,
                        help="Optional installed 26.4 client JAR: validate post-effect codecs and compile shaders")
    args = parser.parse_args()
    server = args.server_jar.resolve()
    with zipfile.ZipFile(server) as jar:
        if "META-INF/versions.list" not in jar.namelist():
            raise ValueError("Use the official bundled server.jar")
        if jar.read("META-INF/versions.list").decode().strip().split("\t")[1] != "26.4":
            raise ValueError("The smoke tests require the Minecraft 26.4 server")
    validate_files()
    tested_fingerprint = pack_fingerprint()
    # The GameTest runner replaces its universe path. Always give it a fresh
    # child of this newly created directory, never a user-supplied world path.
    work = Path(tempfile.mkdtemp(prefix="solar-radiation-test-"))
    packs = work / "packs"
    shutil.copytree(ROOT / "solar-radiation", packs / "solar-radiation")
    create_tests(packs)
    print(f"Validation artifacts: {work}", flush=True)
    # Run a small Java source launcher so GameTest can exercise real player
    # consumption and splash handling against the actual brewed item stacks.
    classpath = []
    with zipfile.ZipFile(server) as jar:
        for name in jar.namelist():
            if name.startswith(("META-INF/libraries/", "META-INF/versions/")) and name.endswith(".jar"):
                target = (work / name).resolve()
                if not target.is_relative_to(work):
                    raise ValueError(f"Unsafe bundled path: {name}")
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(jar.read(name))
                classpath.append(str(target))
    launcher = work / "PotionGameTests.java"
    shutil.copyfile(ROOT / "tests/PotionGameTests.java", launcher)
    command = ["java", "-Xmx1G", "-Dsr.validation.lang=" + str(ROOT / "solar-radiation-resourcepack/assets/sr/lang"),
               "--class-path", os.pathsep.join(classpath), str(launcher),
               "--packs", str(packs), "--universe", str(work / "world"),
               "--tests", "sr_validation:*", "--report", str(work / "report.xml")]
    with (work / "output.log").open("w", encoding="utf-8") as output:
        result = subprocess.run(command, cwd=work, stdout=output, stderr=subprocess.STDOUT, timeout=180)
    log = (work / "output.log").read_text(encoding="utf-8")
    problems = [line for line in log.splitlines()
                if "/ERROR]" in line or "SR_VALIDATION_FAIL" in line
                or "Failed to load" in line or "Couldn't load" in line
                or "Found validation problem" in line]
    report = work / "report.xml"
    cases = ET.parse(report).findall(".//testcase") if report.exists() else []
    expected = {"sr_validation:smoke", "sr_validation:potion_use", "sr_validation:custom_reagent",
                "sr_validation:hazmat_equipment", "sr_validation:radiation_visuals",
                "sr_validation:radiation_death", "sr_validation:multiplayer_radbar",
                "sr_validation:decontamination_trades", "sr_validation:exposure",
                "sr_validation:radiation_dimensions", "sr_validation:translations", "sr_validation:totem_advancement"}
    tests_passed = (len(cases) == len(expected) and {case.get("name") for case in cases} == expected
                    and all(case.find("failure") is None and case.find("error") is None for case in cases))
    if result.returncode or problems or "SR_VALIDATION_COMPLETE" not in log or not tests_passed:
        print("\n".join(problems) or log[-6000:])
        raise SystemExit(f"Validation failed; see {work / 'output.log'}")
    print("Minecraft 26.4 loaded the datapack without errors; all smoke checks passed.")
    if args.client_jar:
        validate_client_shaders(args.client_jar.resolve(), work)
    if pack_fingerprint() != tested_fingerprint:
        raise SystemExit("Pack files changed during validation; rerun before building.")
    write_json(work / "validation.json", {
        "passed": True, "minecraft": "26.4", "pack_sha256": tested_fingerprint,
        "tests_passed": len(cases), "client_codecs_and_shaders": bool(args.client_jar),
        "server_log": str(work / "output.log"), "report": str(report),
        "client_visuals": "Require an in-game check; headless validation does not render the UI."})


def validate_client_shaders(client, work):
    # Use the installed client's codec, shaderc compiler, and libraries. No
    # client window is opened; this checks compilation, not in-game appearance.
    metadata = json.loads(client.with_suffix(".json").read_text(encoding="utf-8"))
    if metadata["id"] != "26.4":
        raise ValueError("Use an installed Minecraft 26.4 client")
    library_root = client.parent.parent.parent / "libraries"
    classpath = [str(client)]
    native_classifier = {"nt": "natives-windows"}.get(os.name, "natives-linux")
    if sys.platform == "darwin":
        native_classifier = "natives-macos"
    if platform.machine().lower() in ("arm64", "aarch64"):
        native_classifier += "-arm64"
    for library in metadata["libraries"]:
        name = library["name"].split(":")
        if len(name) > 3 and name[3].startswith("natives-") and name[3] != native_classifier:
            continue
        artifact = library.get("downloads", {}).get("artifact", {})
        path = library_root / artifact.get("path", "missing")
        if path.is_file():
            classpath.append(str(path))
    source = work / "ShaderValidation.java"
    shutil.copyfile(ROOT / "tests/ShaderValidation.java", source)
    subprocess.run(["java", "--enable-native-access=ALL-UNNAMED", "--class-path", os.pathsep.join(classpath), str(source),
                    str(ROOT / "solar-radiation-resourcepack"), str(client)],
                   cwd=work, check=True, timeout=90)


if __name__ == "__main__":
    main()
