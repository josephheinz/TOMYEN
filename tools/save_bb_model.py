"""Post-processes Blockbench export_model output files into clean Minecraft 26.3 TOMYEN block models."""
import copy, json, os, sys

MODELS = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                      "src", "main", "resources", "assets", "tomyen", "models", "block")
ITEM_MODELS = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                           "src", "main", "resources", "assets", "tomyen", "models", "item")

DEFAULT_DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]}
}

ITEM_DISPLAYS = {
    "hardware": {
        "gui": {"rotation": [26, 145, 0], "translation": [0, 0.5, 0], "scale": [0.95, 0.95, 0.95]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.5, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
        "thirdperson_righthand": {"rotation": [15, 90, 0], "translation": [0, 1.5, 1], "scale": [0.6, 0.6, 0.6]},
        "firstperson_righthand": {"rotation": [10, 115, 0], "translation": [1, 2, 0], "scale": [0.65, 0.65, 0.65]},
        "firstperson_lefthand": {"rotation": [10, -65, 0], "translation": [1, 2, 0], "scale": [0.65, 0.65, 0.65]}
    },
    "sword": {
        "gui": {"rotation": [0, 0, -45], "translation": [0, -1, 0], "scale": [0.65, 0.65, 0.65]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.45, 0.45, 0.45]},
        "fixed": {"rotation": [0, 180, -45], "translation": [0, -1, 0], "scale": [0.75, 0.75, 0.75]},
        "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 3.5, 1], "scale": [0.85, 0.85, 0.85]},
        "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, 3.5, 1], "scale": [0.85, 0.85, 0.85]},
        "firstperson_righthand": {"rotation": [-12, 90, 0], "translation": [1.5, 3, 1], "scale": [0.75, 0.75, 0.75]},
        "firstperson_lefthand": {"rotation": [-12, -90, 0], "translation": [1.5, 3, 1], "scale": [0.75, 0.75, 0.75]}
    },
    "drill": {
        "gui": {"rotation": [20, 140, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.5, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
        "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 1.5, 2], "scale": [0.8, 0.8, 0.8]},
        "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, 1.5, 2], "scale": [0.8, 0.8, 0.8]},
        "firstperson_righthand": {"rotation": [-8, 100, 0], "translation": [1.5, 2.5, 0.5], "scale": [0.75, 0.75, 0.75]},
        "firstperson_lefthand": {"rotation": [-8, -80, 0], "translation": [1.5, 2.5, 0.5], "scale": [0.75, 0.75, 0.75]}
    },
    "bow": {
        "gui": {"rotation": [0, 0, -45], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 180, -45], "translation": [0, 0, 0], "scale": [0.85, 0.85, 0.85]},
        "thirdperson_righthand": {"rotation": [0, 90, 0], "translation": [0, 1, 1], "scale": [0.9, 0.9, 0.9]},
        "thirdperson_lefthand": {"rotation": [0, -90, 0], "translation": [0, 1, 1], "scale": [0.9, 0.9, 0.9]},
        "firstperson_righthand": {"rotation": [0, 95, 0], "translation": [1, 2, 0], "scale": [0.8, 0.8, 0.8]},
        "firstperson_lefthand": {"rotation": [0, -85, 0], "translation": [1, 2, 0], "scale": [0.8, 0.8, 0.8]}
    }
}

def load_export(export_file):
    with open(export_file, "r", encoding="utf-8") as f:
        wrapper = json.load(f)
    model = json.loads(wrapper["content"])
    # Namespace textures cleanly to tomyen:block/...
    tex = {}
    for k, v in model.get("textures", {}).items():
        tex[k] = v if ":" in v else f"tomyen:block/{v}"
    tex["particle"] = tex.get("0", "tomyen:block/dc_dark_steel")
    model["textures"] = tex
    for el in model.get("elements", []):
        faces = el.get("faces", {})
        el["faces"] = {d: fd for d, fd in faces.items() if fd.get("texture") != "#missing"}
    model["display"] = DEFAULT_DISPLAY
    return model

def save_model(name, model, is_item=False):
    out_dir = ITEM_MODELS if is_item else MODELS
    os.makedirs(out_dir, exist_ok=True)
    with open(os.path.join(out_dir, f"{name}.json"), "w", encoding="utf-8") as f:
        json.dump(model, f, indent=2)
        f.write("\n")

def swap_tex(model, old_val, new_val, light_override=None):
    m = copy.deepcopy(model)
    target_key = None
    for k, v in m["textures"].items():
        if v.endswith("/" + old_val) or v == old_val:
            m["textures"][k] = f"tomyen:block/{new_val}"
            target_key = "#" + k
    if light_override is not None and target_key:
        for el in m["elements"]:
            if any(face.get("texture") == target_key for face in el.get("faces", {}).values()):
                if light_override > 0:
                    el["light_emission"] = light_override
                else:
                    el.pop("light_emission", None)
    return m

if __name__ == "__main__":
    mode = sys.argv[1]
    src = sys.argv[2]
    base = load_export(src)
    if mode == "server_rack":
        leds = {0: ("dc_led_off", 0), 1: ("dc_led_green", 15), 2: ("dc_led_amber", 15), 3: ("dc_led_red", 15)}
        for filled in range(5):
            for status, (led_tex, light) in leds.items():
                m = swap_tex(base, "dc_led_green", led_tex, light)
                keep = []
                for el in m["elements"]:
                    nm = el.get("name", "")
                    if nm.startswith("blade"):
                        bay = int(nm[5])
                        if bay > filled:
                            continue
                    keep.append(el)
                m["elements"] = keep
                save_model(f"server_rack_f{filled}_s{status}", m)
        print("Saved 20 3D Blockbench server_rack models!")
    elif mode == "single":
        out_name = sys.argv[3]
        save_model(out_name, base)
        print(f"Saved 3D Blockbench model {out_name}!")
    elif mode == "item":
        out_name = sys.argv[3]
        preset = sys.argv[4] if len(sys.argv) > 4 else "hardware"
        base["display"] = ITEM_DISPLAYS.get(preset, ITEM_DISPLAYS["hardware"])
        save_model(out_name, base, is_item=True)
        print(f"Saved 3D Blockbench item model {out_name} ({preset})!")
    elif mode == "item_variants":
        # item_variants <src> <preset> <old_tex> <out1:new1:light1> ...
        preset = sys.argv[3]
        old_tex = sys.argv[4]
        base["display"] = ITEM_DISPLAYS.get(preset, ITEM_DISPLAYS["hardware"])
        for spec in sys.argv[5:]:
            out_name, new_tex, light = spec.split(":")
            m = swap_tex(base, old_tex, new_tex, int(light))
            save_model(out_name, m, is_item=True)
        print(f"Saved {len(sys.argv)-5} 3D Blockbench item variants!")
    elif mode == "variants":
        # variants <src> <old_tex> <out1:new1:light1> <out2:new2:light2> ...
        old_tex = sys.argv[3]
        for spec in sys.argv[4:]:
            out_name, new_tex, light = spec.split(":")
            m = swap_tex(base, old_tex, new_tex, int(light))
            save_model(out_name, m)
        print(f"Saved {len(sys.argv)-4} 3D Blockbench variants!")
