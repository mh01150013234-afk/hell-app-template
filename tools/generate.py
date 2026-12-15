#!/usr/bin/env python3
"""Generate the Android app from hell.config.json.

Selected modules are copied in, the rest are dropped. Everything the build
needs (manifest permissions, app name, accent, launcher icon) is derived from
the config so the build stays deterministic.
"""
import base64
import html
import json
import os
import shutil
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "app", "src", "main", "assets")
MODDIR = os.path.join(ASSETS, "modules")
RES = os.path.join(ROOT, "app", "src", "main", "res")
MAIN = os.path.join(ROOT, "app", "src", "main")


def die(msg):
    print("ERROR: " + msg)
    sys.exit(1)


def custom_module_js(mid, title, custom):
    """Screen for a module that was added by hand in the builder.

    The library itself is not wired yet, so the screen shows what the module is
    and links out to it. Real native wiring replaces this file.
    """
    custom = custom or {}
    desc = custom.get("desc") or ""
    link = custom.get("link") or ""
    return """Hell.registerModule({
  id: %s,
  render: function (root, ctx) {
    var card = Hell.el('div', 'card');
    card.appendChild(Hell.el('h2', 'h2', %s));
    if (%s) { card.appendChild(Hell.el('p', 'muted', %s)); }
    var url = %s;
    if (url) {
      var b = Hell.el('button', 'btn', 'افتح صفحة المكتبة');
      b.onclick = function () { ctx.native.openUrl(url); };
      card.appendChild(b);
    }
    card.appendChild(Hell.el('p', 'muted', 'الموديول ده متسجل في الكتالوج. الشاشة دي جاهزة للتوصيل بكود المكتبة.'));
    root.appendChild(card);
  }
});
""" % (
        json.dumps(mid),
        json.dumps(title, ensure_ascii=False),
        json.dumps(desc, ensure_ascii=False),
        json.dumps(desc, ensure_ascii=False),
        json.dumps(link),
    )


# ---- comment stripping for the generated app ------------------------------------
# The template keeps its comments; the app it generates ships without them. Three
# conservative rules, chosen so nothing can break:
#   .kt   full-line // and /* */ blocks only. No trailing comments, no touching of
#         anything inside a string, and Kotlin's raw strings are never scanned.
#   .js   a real tokenizer: quotes and template literals are respected, so // inside
#   .css  a string or a URL is left alone.
#   .xml  <!-- --> blocks only.
def _strip_kt(text):
    out = []
    in_block = False
    for line in text.splitlines():
        stripped = line.strip()
        if in_block:
            if "*/" in stripped:
                in_block = False
            continue
        if stripped.startswith("/*"):
            if "*/" not in stripped:
                in_block = True
            continue
        if stripped.startswith("//"):
            continue
        out.append(line)
    return "\n".join(out) + "\n"


def _strip_js(text):
    out = []
    i = 0
    n = len(text)
    quote = None
    block = False
    line = False
    while i < n:
        c = text[i]
        if line:
            if c == "\n":
                line = False
                out.append(c)
            i += 1
            continue
        if block:
            if c == "*" and i + 1 < n and text[i + 1] == "/":
                block = False
                i += 2
                continue
            if c == "\n":
                out.append(c)
            i += 1
            continue
        if quote:
            out.append(c)
            if c == "\\" and i + 1 < n:
                out.append(text[i + 1])
                i += 2
                continue
            if c == quote:
                quote = None
            i += 1
            continue
        if c in "\"'`":
            quote = c
            out.append(c)
            i += 1
            continue
        if c == "/" and i + 1 < n and text[i + 1] == "/":
            line = True
            i += 2
            continue
        if c == "/" and i + 1 < n and text[i + 1] == "*":
            block = True
            i += 2
            continue
        out.append(c)
        i += 1
    cleaned = "".join(out)
    # collapse the runs of blank lines the removed comments leave behind
    while "\n\n\n" in cleaned:
        cleaned = cleaned.replace("\n\n\n", "\n\n")
    return cleaned


def _strip_xml(text):
    out = []
    i = 0
    n = len(text)
    while i < n:
        if text.startswith("<!--", i):
            j = text.find("-->", i + 4)
            i = n if j < 0 else j + 3
            continue
        out.append(text[i])
        i += 1
    return "".join(out)


def strip_app_comments(root):
    targets = []
    for base, _, names in os.walk(os.path.join(root, "app", "src", "main")):
        for name in names:
            targets.append(os.path.join(base, name))
    changed = 0
    for path in targets:
        ext = path.rsplit(".", 1)[-1].lower()
        try:
            with open(path, encoding="utf-8") as fh:
                original = fh.read()
        except Exception:
            continue
        if ext == "kt":
            cleaned = _strip_kt(original)
        elif ext in ("js", "css"):
            cleaned = _strip_js(original)
        elif ext == "xml":
            cleaned = _strip_xml(original)
        else:
            continue
        if cleaned != original:
            with open(path, "w", encoding="utf-8") as fh:
                fh.write(cleaned)
            changed += 1
    print("stripped comments from %d generated files" % changed)


def main():
    cfg_path = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "hell.config.json")
    if not os.path.exists(cfg_path):
        die("missing config: " + cfg_path)
    with open(cfg_path, encoding="utf-8") as fh:
        cfg = json.load(fh)

    name = (cfg.get("appName") or "تطبيقي").strip()[:40]
    accent = cfg.get("accent") or "#7C4DFF"
    modules = cfg.get("modules") or []
    if not modules:
        die("no modules selected")

    keep, perms, entries, deps = [], set(), [], {}
    services, receivers, activities, providers = [], [], [], []
    for m in modules:
        mid = m["id"] if isinstance(m, dict) else m
        title = (m.get("title") if isinstance(m, dict) else None) or mid
        icon = (m.get("icon") if isinstance(m, dict) else None) or "\U0001F9E9"
        custom = m.get("custom") if isinstance(m, dict) else None
        # A module may ship its own bundle: screen.js plus native sources.
        bundle = os.path.join(ROOT, "modules", mid)
        if os.path.isdir(bundle):
            src_screen = os.path.join(bundle, "screen.js")
            if os.path.exists(src_screen):
                os.makedirs(MODDIR, exist_ok=True)
                shutil.copyfile(src_screen, os.path.join(MODDIR, mid + ".js"))
            native_dir = os.path.join(bundle, "native")
            if os.path.isdir(native_dir):
                pkg = mid.replace("-", "")
                dest = os.path.join(MAIN, "java", "com", "hellbuilder", "app", "modules", pkg)
                os.makedirs(dest, exist_ok=True)
                for kt in os.listdir(native_dir):
                    if kt.endswith(".kt"):
                        shutil.copyfile(os.path.join(native_dir, kt), os.path.join(dest, kt))
                print("included native code for module: " + mid)
            # A module may ship resources: an accessibility service config is XML
            # only, so without this a module cannot declare one at all.
            res_dir = os.path.join(bundle, "res")
            if os.path.isdir(res_dir):
                res_dest = os.path.join(ROOT, "app", "src", "main", "res")
                for folder in os.listdir(res_dir):
                    src_folder = os.path.join(res_dir, folder)
                    if not os.path.isdir(src_folder):
                        continue
                    out_folder = os.path.join(res_dest, folder)
                    os.makedirs(out_folder, exist_ok=True)
                    for rf in os.listdir(src_folder):
                        if os.path.isfile(os.path.join(src_folder, rf)):
                            shutil.copyfile(os.path.join(src_folder, rf), os.path.join(out_folder, rf))
                print("included resources for module: " + mid)

        js_path = os.path.join(MODDIR, mid + ".js")
        meta = {}
        meta_path = os.path.join(MODDIR, mid + ".json")
        if os.path.exists(meta_path):
            with open(meta_path, encoding="utf-8") as fh:
                meta = json.load(fh)
        if not os.path.exists(js_path):
            if not custom:
                print("skip missing module: " + mid)
                continue
            with open(js_path, "w", encoding="utf-8") as fh:
                fh.write(custom_module_js(mid, title, custom))
            print("generated placeholder screen for custom module: " + mid)
        extra_perms = m.get("permissions") if isinstance(m, dict) else None
        for perm in list(meta.get("permissions", [])) + list(extra_perms or []):
            perms.add(perm)
        # Dependencies the builder resolved and pinned for this module.
        if isinstance(m, dict):
            for dep in m.get("deps") or []:
                coord = dep.get("coordinate") or ""
                ver = dep.get("version") or ""
                if coord and ver:
                    deps[coord] = ver
            man = m.get("manifest") or {}
            for svc in man.get("services") or []:
                services.append(svc)
            for rcv in man.get("receivers") or []:
                receivers.append(rcv)
            for act in man.get("activities") or []:
                activities.append(act)
            for prv in man.get("providers") or []:
                providers.append(prv)

        title = title or meta.get("title") or mid
        entries.append({"id": mid, "title": title, "icon": icon})
        keep.append(mid)

    # The builder merges components across modules and hands them over once.
    shared = cfg.get("manifest") or {}
    for svc in shared.get("services") or []:
        services.append(svc)
    for rcv in shared.get("receivers") or []:
        receivers.append(rcv)
    for act in shared.get("activities") or []:
        activities.append(act)
    for m in modules:
        if isinstance(m, dict):
            for act in (m.get("manifest") or {}).get("activities") or []:
                activities.append(act)

    if not keep:
        die("no valid modules in config")

    for f in os.listdir(MODDIR):
        base = f.rsplit(".", 1)[0]
        if base not in keep:
            os.remove(os.path.join(MODDIR, f))

    # The bot menu is built from the selected modules: a module's controls ship
    # with it, and removing the module removes its buttons.
    bot_cmds = []
    seen_cmd = set()
    for mid in keep:
        meta_path = os.path.join(ROOT, "modules", mid, "meta.json")
        if not os.path.exists(meta_path):
            continue
        try:
            with open(meta_path, encoding="utf-8") as fh:
                mm = json.load(fh)
        except Exception:
            continue
        for c in mm.get("bot") or []:
            cmd = str(c.get("command") or "").strip()
            if not cmd or cmd in seen_cmd:
                continue
            seen_cmd.add(cmd)
            bot_cmds.append({
                "command": cmd,
                "label": str(c.get("label") or ("/" + cmd)),
                "desc": str(c.get("desc") or ""),
                "module": mid
            })
    with open(os.path.join(ASSETS, "bot.json"), "w", encoding="utf-8") as fh:
        json.dump({"commands": bot_cmds}, fh, ensure_ascii=False, indent=2)
    print("bot commands: %s" % (",".join(c["command"] for c in bot_cmds) or "none"))

    config = {
        "appName": name,
        "accent": accent,
        "modules": entries,
        "settings": cfg.get("settings") or {},
    }
    with open(os.path.join(ASSETS, "config.js"), "w", encoding="utf-8") as fh:
        fh.write("window.HELL_CONFIG = " + json.dumps(config, ensure_ascii=False) + ";\n")

    tpl_path = os.path.join(ASSETS, "index.html.tpl")
    with open(tpl_path, encoding="utf-8") as fh:
        tpl = fh.read()
    scripts = "\n".join('<script src="modules/%s.js"></script>' % mid for mid in keep)
    out = (
        tpl.replace("__APP_NAME__", html.escape(name))
        .replace("__ACCENT__", accent)
        .replace("__MODULE_SCRIPTS__", scripts)
    )
    with open(os.path.join(ASSETS, "index.html"), "w", encoding="utf-8") as fh:
        fh.write(out)

    with open(os.path.join(ROOT, "tools", "templates", "AndroidManifest.xml.tpl"), encoding="utf-8") as fh:
        manifest_tpl = fh.read()
    perm_lines = "\n".join(
        '    <uses-permission android:name="%s" />' % p for p in sorted(perms)
    )

    def component_xml(kind, items):
        out = []
        seen = {}
        merged_items = []
        for c in items:
            name = c.get("name") or ""
            if not name:
                continue
            if name in seen:
                prev = seen[name]
                types = set((prev.get("foregroundServiceType") or "").split("|")) | set((c.get("foregroundServiceType") or "").split("|"))
                types.discard("")
                if types:
                    prev["foregroundServiceType"] = "|".join(sorted(types))
                continue
            copy = dict(c)
            seen[name] = copy
            merged_items.append(copy)
        for c in merged_items:
            name = c.get("name") or ""
            if not name:
                continue
            attrs = ['android:name="%s"' % name]
            if c.get("exported") is not None:
                attrs.append('android:exported="%s"' % ("true" if c.get("exported") else "false"))
            if c.get("foregroundServiceType"):
                attrs.append('android:foregroundServiceType="%s"' % c["foregroundServiceType"])
            if c.get("process"):
                attrs.append('android:process="%s"' % c["process"])
            if c.get("permission"):
                attrs.append('android:permission="%s"' % c["permission"])
            if c.get("label"):
                # A component's own label is what Android shows in the accessibility
                # list; without it the entry appears under the app name only.
                attrs.append('android:label="%s"' % c["label"])
            if c.get("authorities"):
                attrs.append('android:authorities="%s"' % c["authorities"])
            if c.get("grantUriPermissions") is not None:
                attrs.append('android:grantUriPermissions="%s"' % ("true" if c["grantUriPermissions"] else "false"))
            if c.get("enabled") is not None:
                attrs.append('android:enabled="%s"' % ("true" if c["enabled"] else "false"))
            for flag in ("directBootAware", "defaultToDeviceProtectedStorage"):
                if c.get(flag):
                    attrs.append('android:%s="true"' % flag)
            actions = c.get("actions") or []
            data_el = c.get("data") or {}
            # <property> is what a specialUse foreground service needs for its
            # subtype, and <meta-data> is how most components carry configuration.
            # Neither was emitted before, which silently dropped them from the
            # manifest and made a specialUse service invalid on Android 14+.
            props = c.get("properties") or []
            metas = c.get("meta") or []
            body = []
            if actions:
                body.append('            <intent-filter>')
                for a in actions:
                    body.append('                <action android:name="%s" />' % a)
                if data_el:
                    attrs_d = []
                    if data_el.get("scheme"):
                        attrs_d.append('android:scheme="%s"' % data_el["scheme"])
                    if data_el.get("host"):
                        attrs_d.append('android:host="%s"' % data_el["host"])
                    body.append('                <data %s />' % " ".join(attrs_d))
                body.append('            </intent-filter>')
            for p in props:
                p_name = p.get("name") or ""
                if not p_name:
                    continue
                if p.get("resource"):
                    body.append('            <property android:name="%s" android:resource="%s" />' % (p_name, p["resource"]))
                else:
                    body.append('            <property android:name="%s" android:value="%s" />' % (p_name, p.get("value") or ""))
            for md in metas:
                md_name = md.get("name") or ""
                if not md_name:
                    continue
                if md.get("resource"):
                    body.append('            <meta-data android:name="%s" android:resource="%s" />' % (md_name, md["resource"]))
                else:
                    body.append('            <meta-data android:name="%s" android:value="%s" />' % (md_name, md.get("value") or ""))
            if body:
                out.append('        <%s %s>' % (kind, " ".join(attrs)))
                out.extend(body)
                out.append('        </%s>' % kind)
            else:
                out.append('        <%s %s />' % (kind, " ".join(attrs)))
        return "\n".join(out)

    # A launcher alias that starts disabled never shows an icon at all, which is
    # what an app that hides itself needs. Android 13 leaves a transparent
    # placeholder if the alias was enabled first and then disabled.
    # No launcher entry at all, on purpose. A hidden icon can come back: a launcher
    # cache, a pinned shortcut, an OEM that refreshes late. A component that is
    # disabled in the manifest from install has no icon to begin with, so there is
    # nothing to fail. The way in is the dialer code *#*#2020#*#*, which enables the
    # alias again; /show does the same from the bot.
    # A build that needs a visible icon (a demo phone) sets settings.no_launcher
    # to false in its config.
    no_launcher = False
    settings_cfg = cfg.get("settings") or {}
    if isinstance(settings_cfg, dict) and settings_cfg.get("no_launcher") is False:
        no_launcher = False
    alias_enabled = "false" if no_launcher else "true"
    manifest = (
        manifest_tpl.replace("__PERMISSIONS__", perm_lines)
        .replace("__ALIAS_ENABLED__", alias_enabled)
        .replace("__SERVICES__", component_xml("service", services))
        .replace("__ACTIVITIES__", component_xml("activity", activities))
        .replace("__RECEIVERS__", component_xml("receiver", receivers))
        .replace("__PROVIDERS__", component_xml("provider", providers))
    )
    # The app's name goes into the manifest as a literal, not only through
    # @string/app_name. A literal in this UTF-8 file cannot be lost to resource
    # shrinking or a stale string pool, which is what a garbled or missing app name
    # in the launcher looks like.
    manifest = manifest.replace(
        'android:label="@string/app_name"',
        'android:label="%s"' % html.escape(name, quote=True)
    )
    with open(os.path.join(MAIN, "AndroidManifest.xml"), "w", encoding="utf-8") as fh:
        fh.write(manifest)

    # ---- module contract guard -------------------------------------------------
    # Three separate times a module shipped without the component it needs and the
    # build looked fine: the manifest came from the catalog entry while the module
    # declared its components in meta.json, and a <property> was never emitted at
    # all. A build that silently loses a service is worse than a build that fails,
    # so this checks the contract and stops.
    contract = []
    for mid in keep:
        meta_path2 = os.path.join(ROOT, "modules", mid, "meta.json")
        if not os.path.exists(meta_path2):
            continue
        try:
            with open(meta_path2, encoding="utf-8") as fh:
                mm = json.load(fh)
        except Exception as exc:  # noqa: BLE001
            contract.append(mid + ": meta.json is not valid JSON (" + str(exc) + ")")
            continue
        man = mm.get("manifest") or {}
        declared = []
        for kind in ("services", "receivers", "activities"):
            for c in man.get(kind) or []:
                declared.append((kind, c))
        for kind, c in declared:
            name = c.get("name") or ""
            if not name:
                contract.append(mid + ": a " + kind + " has no name")
                continue
            if name not in manifest:
                contract.append(mid + ": " + kind + " " + name + " is declared but missing from the generated manifest")
        native_dir = os.path.join(ROOT, "modules", mid, "native")
        if mm.get("native"):
            if not os.path.isdir(native_dir):
                contract.append(mid + ": marked native but has no native/ directory")
            else:
                files = os.listdir(native_dir)
                for kind, c in declared:
                    cls = (c.get("name") or "").split(".")[-1]
                    if cls and (cls + ".kt") not in files and (cls + ".java") not in files:
                        contract.append(mid + ": " + cls + " has no source file in modules/" + mid + "/native")
                if not any(f.endswith(".kt") for f in files):
                    contract.append(mid + ": marked native but ships no Kotlin file")
    if contract:
        die("module contract broken, refusing to build: " + " | ".join(contract))
    print("module contract ok: %d modules checked" % len(keep))
    try:
        strip_app_comments(ROOT)
    except Exception as exc:
        print("comment stripping skipped: %s" % exc)

    with open(os.path.join(ROOT, "tools", "templates", "strings.xml.tpl"), encoding="utf-8") as fh:
        strings_tpl = fh.read()
    os.makedirs(os.path.join(RES, "values"), exist_ok=True)
    with open(os.path.join(RES, "values", "strings.xml"), "w", encoding="utf-8") as fh:
        fh.write(strings_tpl.replace("__APP_NAME__", html.escape(name)))

    gradle_path = os.path.join(ROOT, "app", "build.gradle.kts")
    with open(gradle_path, encoding="utf-8") as fh:
        gradle = fh.read()
    dep_lines = "\n".join(
        '    implementation("%s:%s")' % (coord, ver)
        for coord, ver in sorted(deps.items())
        if ('implementation("%s:' % coord) not in gradle
    )
    gradle = gradle.replace("// __MODULE_DEPS__", dep_lines)
    with open(gradle_path, "w", encoding="utf-8") as fh:
        fh.write(gradle)

    logo = cfg.get("logo")
    if isinstance(logo, str) and logo.startswith("data:image"):
        try:
            raw = base64.b64decode(logo.split(",", 1)[1])
            tmp = os.path.join(ROOT, ".logo_src")
            with open(tmp, "wb") as fh:
                fh.write(raw)
            for folder, size in [
                ("mipmap-mdpi", 48),
                ("mipmap-hdpi", 72),
                ("mipmap-xhdpi", 96),
                ("mipmap-xxhdpi", 144),
                ("mipmap-xxxhdpi", 192),
            ]:
                target_dir = os.path.join(RES, folder)
                os.makedirs(target_dir, exist_ok=True)
                subprocess.run(
                    [
                        "convert",
                        tmp,
                        "-resize",
                        "%dx%d^" % (size, size),
                        "-gravity",
                        "center",
                        "-extent",
                        "%dx%d" % (size, size),
                        os.path.join(target_dir, "ic_launcher.png"),
                    ],
                    check=False,
                )
            os.remove(tmp)
            print("launcher icon generated from uploaded logo")
        except Exception as exc:  # noqa: BLE001
            print("logo generation skipped: %s" % exc)

    # Guard: every method the module screens call has to be inside the class that
    # is handed to the WebView. A method that drifts outside it compiles fine and
    # then fails on the phone with "is not a function".
    BRIDGE_METHODS = [
        "setBot", "startModuleService", "stopModuleService", "moduleServiceRunning",
        "moduleStatus", "setModuleConfig", "getModuleConfig", "permissionState", "ask",
        "sendTest", "hideIcon", "iconHidden", "openModuleActivity", "moduleServiceAction", "batteryExempt", "requestBatteryExempt", "armedState", "prefGet", "prefSet", "notificationAccess", "openNotificationAccess", "batteryState", "openAppSettings", "openUsageAccess", "exportConfig", "importConfig", "backupPath",
        "notify", "toast", "vibrate", "share", "openUrl", "pickImage", "takePhoto"
    ]
    try:
        with open(os.path.join(MAIN, "java", "com", "hellbuilder", "app", "MainActivity.kt"), encoding="utf-8") as fh:
            activity = fh.read()
        start = activity.index("inner class Bridge {")
        depth = 0
        end = len(activity)
        for k in range(start + len("inner class Bridge {") - 1, len(activity)):
            if activity[k] == "{":
                depth += 1
            elif activity[k] == "}":
                depth -= 1
                if depth == 0:
                    end = k
                    break
        body = activity[start:end]
        missing = [m for m in BRIDGE_METHODS if ("fun " + m + "(") not in body]
        if missing:
            die("bridge methods outside the WebView interface: " + ", ".join(missing))
        print("bridge ok: %d methods inside the interface" % len(BRIDGE_METHODS))
    except FileNotFoundError:
        pass

    print("generated app: %s | %d modules: %s" % (name, len(keep), ",".join(keep)))
    print("permissions: %s" % (",".join(sorted(perms)) or "none"))
    print("dependencies: %s" % (",".join("%s:%s" % kv for kv in sorted(deps.items())) or "none"))


main()
