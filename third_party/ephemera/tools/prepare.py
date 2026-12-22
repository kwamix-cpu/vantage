"""Makes Vantage's changes to Ephemera's sources, in place.

- It starts with its visual effects off: they change how the game looks and cost FPS. Players can turn them on in Video Settings.
- It leaves hiding what's behind walls to Vantage, so that isn't worked out twice.
- Next to Polydium it changes nothing. Both change the same code, and the game crashes with the two together otherwise.

Usage: prepare.py <unpacked Ephemera sources>
"""
import pathlib
import re
import sys

SRC = pathlib.Path(sys.argv[1])
CONFIG = SRC / 'core/src/main/java/com/ephemera/core/config/EphemeraConfig.java'
PLUGINS = [SRC / 'src/main/java/com/ephemera/mixin/EphemeraCommonMixinPlugin.java',
           SRC / 'src/client/java/com/ephemera/mixin/EphemeraClientMixinPlugin.java']

text = CONFIG.read_text(encoding='utf-8')
text, effects = re.subn(r'(public boolean visual\w+ = )true;', r'\1false;', text)
text, smoothing = re.subn(r'(public int visualAnisotropicLevel = )4;', r'\g<1>0;', text)
text, walls = re.subn(r'(public boolean (?:entity|blockEntity)OcclusionCulling = )true;', r'\1false;', text)
if not effects or smoothing != 1 or walls != 2:
    raise SystemExit("EphemeraConfig.java isn't what this script expects")
CONFIG.write_text(text, encoding='utf-8')

START = '	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {\n'
for plugin in PLUGINS:
    text = plugin.read_text(encoding='utf-8')
    if text.count(START) != 1:
        raise SystemExit(f"{plugin.name} isn't what this script expects")
    plugin.write_text(text.replace(START, START + '''		if (FabricLoader.getInstance().isModLoaded("polydium")) {
			MixinHealth.recordStoodDown(mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1), "polydium");
			return false;
		}
'''), encoding='utf-8')
