"""Prepares Animatium's sources for one Minecraft version for Vantage's build of it.

What it changes:
- Animatium's own settings library (YetAnotherConfigLib) is swapped for the small stand-in in settings/, so players
  don't need another mod. Only the import lines change, and the config file stays the same.
- The oldest Fabric Loader it accepts is the one Vantage does.
- One import in the 1.21.11 sources that names a class of a newer Minecraft.
- What Animatium's own build tools fill in: the version, fabric.mod.json's fields and its entry points.

Usage: prepare.py <unpacked sources for that version> <output folder> <Minecraft version> <oldest Fabric Loader>
"""
import json
import pathlib
import re
import shutil
import sys

SRC, OUT, MC, LOADER = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]), sys.argv[3], sys.argv[4]
HERE = pathlib.Path(__file__).resolve().parent
PACKAGE = 'org.visuals.legacy.animatium.settings'

shutil.copytree(SRC / 'src/main', OUT)
props = dict(line.split('=', 1) for line in (SRC / 'gradle.properties').read_text().splitlines()
             if '=' in line and not line.startswith('#'))
tokens = {'@MODID@': props['mod.id'], '@VERSION@': props['mod.version'], '@DEVELOPMENT@': 'false', '@COMMIT@': 'vantage'}

for path in [*OUT.rglob('*.java'), *OUT.rglob('*.kt')]:
    text = path.read_text(encoding='utf-8')
    new = re.sub(r'import dev\.isxander\.yacl3\.(?:\w+\.)*(\w+)', 'import ' + PACKAGE + r'.\1', text)
    new = re.sub(r'import dev\.kikugie\.fletching_table\S*\n|@Entrypoint(\("\w+"\))?\n', '', new)
    if MC == '1.21.11':  # the 4.4.1 release has the 26.x name here, which does not compile
        new = new.replace('client.renderer.state.level.SkyRenderState', 'client.renderer.state.SkyRenderState')
    for token, value in tokens.items():
        new = new.replace(token, value)
    if new != text:
        path.write_text(new, encoding='utf-8')

settings = OUT / 'java' / PACKAGE.replace('.', '/')
settings.mkdir(parents=True)
for path in (HERE / 'settings').glob('*.java'):
    text = path.read_text(encoding='utf-8')
    if MC == '1.21.11':
        for old, new in {'GuiGraphicsExtractor': 'GuiGraphics', 'extractRenderState': 'render', 'graphics.text(': 'graphics.drawString(',
                         'graphics.centeredText(': 'graphics.drawCenteredString(', 'minecraft.gui.setScreen': 'minecraft.setScreen'}.items():
            text = text.replace(old, new)
    (settings / path.name).write_text(text, encoding='utf-8')

mod = OUT / 'resources/fabric.mod.json'
text = mod.read_text(encoding='utf-8')
fields = {'fabric_loader_version': LOADER, 'minecraft_version_range': MC}
text = re.sub(r'\$\{(\w+)}', lambda m: fields.get(m[1]) or props['mod.' + m[1]], text)
data = json.loads(text)
del data['depends']['yet_another_config_lib_v3']
data['description'] += ' Changed for Vantage in December 2026: its settings screen needs no other mod.'
data['mixins'] = ['animatium.mixins.json']
data['entrypoints'] = {
    'client': [{'adapter': 'kotlin', 'value': 'org.visuals.legacy.animatium.AnimatiumFabricClient'}],
    'modmenu': [{'adapter': 'kotlin', 'value': 'org.visuals.legacy.animatium.handler.config.ModMenuIntegration'}]}
data['custom']['modmenu']['update_checker'] = False
mod.write_text(json.dumps(data, indent=2, ensure_ascii=False), encoding='utf-8')
lang = OUT / 'resources/assets/animatium/lang/en_us.json'
text = lang.read_text(encoding='utf-8')
for key, value in {'animatium.title': 'Old Animations', 'key.category.animatium.common': 'Old Animations'}.items():
    text = re.sub(f'("{re.escape(key)}": ")[^"]*', lambda m: m[1] + value, text)
lang.write_text(text.replace('${name}', props['mod.name']).replace('${description}', props['mod.description']), encoding='utf-8')
