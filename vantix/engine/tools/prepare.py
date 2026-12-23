"""Makes Vantix's sources for one Minecraft version from Polydium's, with Vantage's changes in ../src and ../changes.

Usage: prepare.py <unpacked Polydium sources> <output folder> <Minecraft version> <Vantix version> <oldest Fabric Loader> [names...]
names: which optional mods the build has at hand (sodium, iris, skyboxify, xaerominimap, xaeroworldmap)
"""
import json
import pathlib
import re
import shutil
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
from stonecut import number, resolve, swaps  # noqa: E402

SRC, OUT, MC, VERSION, LOADER = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), *sys.argv[3:6]
NAMES = set(sys.argv[6:]) | {'fabric'}
HERE = pathlib.Path(__file__).resolve().parent.parent
TARGET = (MC, NAMES)
BACKPORT = MC == '1.21.11'  # Polydium brings the newer Minecrafts' Vulkan renderer to this one
at_least = lambda v: number(MC) >= number(v)

build = (SRC / 'stonecutter.gradle.kts').read_text('utf-8')
pairs = lambda name: re.findall(r'"([^"]+)" to "([^"]+)"', re.search(rf'val {name} = mapOf\((.*?)\n\)', build, re.S)[1])
MOVED, RENAMES = pairs('renderpearl264Moves'), pairs('renderpearlRenames')
REVERTED = set(re.findall(r'"(renderpearl[^"]+)"', re.search(r'renderpearlRevertedIn264 = setOf\((.*?)\n\)', build, re.S)[1]))
BACKPORTED = re.findall(r'"([\w.]+)"', re.search(r'for \(name in listOf\((.*?)\)\)', build, re.S)[1])


def renames():
    """Classes whose package differs between versions, as (name in the sources, name here) without com.mojang."""
    out = []
    if not at_least('26.4'):
        out += [(new, old) for old, new in MOVED]
    for new, old in RENAMES:
        if not at_least('26.3'):
            out.append((new, old))
        elif new in REVERTED and not at_least('26.4'):
            out.append((old, new))
    return out


NAMES_HERE = [(a, b) for old, new in renames() for a, b in
              (('com.mojang.' + old, 'com.mojang.' + new), ('com/mojang/' + old.replace('.', '/'), 'com/mojang/' + new.replace('.', '/')))]
if not at_least('26.4'):
    NAMES_HERE += [('net.minecraft.client.renderer.pipeline.RenderPipelines', 'net.minecraft.client.renderer.RenderPipelines'),
                   ('net/minecraft/client/renderer/pipeline/RenderPipelines', 'net/minecraft/client/renderer/RenderPipelines')]
# a longer name first; what follows a name may go on, as GpuSurfaceBackend does after GpuSurface
NAMES_HERE = [(re.compile(re.escape(a)), b) for a, b in sorted(NAMES_HERE, key=lambda p: -len(p[0]))]


def make(text):
    text = swaps(resolve(text, TARGET), TARGET)
    for a, b in NAMES_HERE:
        text = a.sub(lambda m: b, text)
    if not at_least('26.1'):
        for name in BACKPORTED:
            text = re.sub(r'com\.mojang\.blaze3d\.' + re.escape(name) + r'(?!\w)', 'org.polyfrost.polydium.vulkan.compat.' + name.split('.')[-1], text)
        text = text.replace('accessWidener v2 official', 'accessWidener v2 named')
    return text


def left_out(path):
    """Files this version has no use for, as in Polydium's own build."""
    mixin = 'org/polyfrost/polydium/mixin/'
    out = ['assets/polydium/shaders/core/imgui.', 'assets/polydium/shaders/include/sodium/', 'assets/polydium/shaders/sodium/',
           'assets/polydium/textures/gui/graphics_api_', 'assets/polydium/textures/gui/vulkan_prompt']
    if not BACKPORT:
        if path.startswith('org/polyfrost/polydium/vulkan/'):
            return not (MC == '26.2' and path.endswith('/IrisVulkanGate.java'))
        out += [mixin + 'client/perf/vulkan/backport/', mixin + 'client/perf/sodium/vulkan/', mixin + 'late/', 'mixins.polydium.late.json']
    if 'sodium' not in NAMES:
        out += [mixin + 'client/perf/sodium/', mixin + 'client/perf/sodiumextra/']
    if 'iris' not in NAMES:
        out.append(mixin + 'client/perf/iris/')
    return path.startswith(tuple(out))


shutil.rmtree(OUT, ignore_errors=True)
for kind in ('java', 'resources'):
    for base in (SRC / 'src/main' / kind, HERE / 'src' / kind):
        for path in sorted(p for p in base.rglob('*') if p.is_file()):
            name = path.relative_to(base).as_posix()
            if left_out(name):
                continue
            target = OUT / kind / name
            target.parent.mkdir(parents=True, exist_ok=True)
            if path.suffix in ('.java', '.json', '.accesswidener'):
                target.write_text(make(path.read_text('utf-8')), 'utf-8')
            else:
                shutil.copy(path, target)

# Vantage's edits to Polydium's files: file, text there, text instead (which must be there, so a new Polydium can't slip past them)
for change in json.loads((HERE / 'changes.json').read_text('utf-8')):
    if MC not in change.get('versions', [MC]):
        continue
    path = OUT / change['file']
    if not path.exists() and change.get('optional'):
        continue
    text = path.read_text('utf-8')
    if 'to' in change:  # everything from "from" up to "to", which stays
        start = text.find(change['from'])
        end = text.find(change['to'], start + 1)
        if start < 0 or end < 0:
            raise SystemExit(f"{change['file']} has no {change['from' if start < 0 else 'to']!r}")
        path.write_text(text[:start] + text[end:], 'utf-8')
        continue
    if change['old'] not in text:
        raise SystemExit(f"{change['file']} has no {change['old']!r}")
    path.write_text(text.replace(change['old'], change['new']), 'utf-8')

# Parts of Polydium that Vantix has its own version of, which leave the engine
PERF = 'org/polyfrost/polydium/'
gone, settings = set(), set()
for part in json.loads((HERE / 'replaced.json').read_text('utf-8')):
    if MC not in part.get('versions', [MC]):
        continue
    # without "ours" it says in "why" that nobody needs it
    if 'ours' in part and not list(HERE.parent.glob(f"**/src/main/java/vantix/{part['ours']}.java")):
        raise SystemExit(f"Vantix has no {part['ours']}")
    found = False
    for name in part.get('files', []):
        for path in (OUT / 'java' / PERF).glob(name + '.java'):
            path.unlink()
            found = True
            inside = path.relative_to(OUT / 'java' / PERF).with_suffix('').as_posix()
            if inside.startswith('mixin/'):
                gone.add(inside[len('mixin/'):].replace('/', '.'))
                gone.add(inside[len('mixin/client/'):].replace('/', '.'))
    for folder, names in (('mixin/client/perf/', part.get('mixins', [])), ('client/perf/', part.get('classes', [])), ('mixin/client/fix/', part.get('fixes', []))):
        for name in names:
            path = OUT / 'java' / PERF / folder / f'{name}.java'
            if path.exists():
                path.unlink()
                found = True
    if not found:
        raise SystemExit(f"nothing left out for {part.get('ours', part.get('why'))}")
    gone |= {prefix + 'perf.' + name.replace('/', '.') for name in part.get('mixins', []) for prefix in ('client.', '')}
    gone |= {prefix + 'fix.' + name for name in part.get('fixes', []) for prefix in ('client.', '')}
    settings |= set(part.get('settings', []))
toggles = OUT / 'java' / PERF / 'client/PolydiumToggles.java'
text = toggles.read_text('utf-8')
for name in settings:
    text, n = re.subn(rf'(?:@Switch\([^\n]*\)\s*)?public static boolean {name} = \w+;', '', text)
    if n != 1:
        raise SystemExit(f'no setting {name}')
toggles.write_text(text, 'utf-8')

# What's empty for this version, and what nothing uses anymore. Names are looked for in all files, as some are only used by name.
sources = {p: p.read_text('utf-8') for p in (OUT / 'java' / PERF).rglob('*.java')}
others = '\n'.join(p.read_text('utf-8') for p in (OUT / 'resources').rglob('*') if p.suffix in ('.json', '.accesswidener'))
for path, text in list(sources.items()):
    if not re.search(r'\b(class|interface|enum|record)\s+\w', text):
        path.unlink()
        del sources[path]
while True:
    words = {}
    for path, text in sources.items():
        for word in set(re.findall(r'\w+', text)):
            words.setdefault(word, set()).add(path)
    unused = [p for p in sources if 'mixin' not in p.relative_to(OUT / 'java' / PERF).parts and words[p.stem] == {p} and not re.search(rf'\b{p.stem}\b', others)]
    if not unused:
        break
    for path in unused:
        path.unlink()
        del sources[path]

toml = (SRC / 'stonecutter.properties.toml').read_text('utf-8')
section = re.search(rf'\["{re.escape(".".join(MC.split(".")) )}"\](.*?)(?:\n\[|\Z)', toml, re.S)[1]
sodium = re.search(r'mod\.sodium_min = "(.*?)"', section)[1]
iris = re.search(r'mod\.iris_min = "(.*?)"', section)
mod = OUT / 'resources/fabric.mod.json'
data = json.loads(re.sub(r'\$\{(\w+)}', lambda m: {'mod_id': 'polydium', 'mod_version': VERSION}.get(m[1], m[1]), mod.read_text('utf-8')))
data |= {
    'id': 'vantix_engine', 'provides': ['polydium'], 'name': 'Vantix engine',
    'description': 'The engine inside Vantix.', 'icon': 'assets/vantix/icon.png',
    'authors': ['KwamiX'], 'license': 'PolyForm-Shield-1.0.0',
    'depends': {'minecraft': MC, 'fabric-api': '*', 'fabricloader': '>=' + LOADER, 'java': '>=21'},
    'breaks': {'gpu_booster': '*', 'ichor': '*', 'lunarclient': '*', 'sodium': '<' + sodium}}
data.pop('recommends', None)  # Polydium's own is a placeholder its build fills in
if iris:
    data['breaks']['iris'] = '<' + iris[1]
for key in ('depends', 'recommends', 'suggests', 'breaks', 'conflicts'):
    if not isinstance(data.get(key, {}), dict):
        raise SystemExit(f'{key} in fabric.mod.json is not a list of mods')
icon = OUT / 'resources/assets/vantix/icon.png'
icon.parent.mkdir(parents=True, exist_ok=True)
icon.write_bytes((pathlib.Path(__file__).parents[2] / 'src/main/resources/assets/vantix/icon.png').read_bytes())
there = lambda name: (OUT / 'java' / (name.split('$')[0].replace('.', '/') + '.java')).exists()
data['entrypoints'] = {k: v for k, names in data.get('entrypoints', {}).items() if (v := [n for n in names if there(n if isinstance(n, str) else n['value'])])}
data['languageAdapters'] = {k: n for k, n in data.get('languageAdapters', {}).items() if there(n)}
mod.write_text(json.dumps(data, indent=2) + '\n', 'utf-8')
for path in (OUT / 'resources').glob('mixins.*.json'):
    text = re.sub(r'(?m)^\s*//.*\n', '', path.read_text('utf-8')).replace('${id}', 'polydium')
    listed = json.loads(re.sub(r',(\s*[\]}])', r'\1', text))
    for side in ('mixins', 'client', 'server'):
        if side in listed:
            listed[side] = [name for name in listed[side] if name not in gone]
    path.write_text(json.dumps(listed, indent=2) + '\n', 'utf-8')
left = [p for p in OUT.rglob('*') if p.suffix in ('.java', '.json', '.accesswidener') and re.search(r'//\?|/\*\?|(?m:^#\?)', p.read_text('utf-8'))]
if left:
    raise SystemExit(f'version comments left in {left}')
