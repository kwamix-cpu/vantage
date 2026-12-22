"""Makes Vantage's changes to Ephemera's sources, in place.

- It starts with its visual effects off: they change how the game looks and cost FPS. Players can turn them on in Video Settings.
- It leaves hiding what's behind walls to Vantage, so that isn't worked out twice.
- Next to Polydium it leaves out the parts listed in polydium-clashes.txt. Those change game classes that Polydium also changes,
  or depend on parts that do, or keep drawn text and menus, which was slower than leaving that to Polydium. The list is for
  Polydium 1.4.48 on Minecraft 26.2. Next to any other Polydium, Ephemera changes nothing.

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

CLASHES = (pathlib.Path(__file__).resolve().parent / 'polydium-clashes.txt').read_text(encoding='utf-8').split()
names = ',\n'.join(f'\t\t"{name}"' for name in CLASHES)
(PLUGINS[0].parent / 'PolydiumClashes.java').write_text(f'''package com.ephemera.mixin;

import com.ephemera.core.diagnostics.MixinHealth;
import net.fabricmc.loader.api.FabricLoader;

import java.util.Set;

/** The mixins that stay off next to Polydium: these for the version they were tested with, and all of them for any other. */
public final class PolydiumClashes {{
	private static final Set<String> NAMES = Set.of(
{names}
	);

	private static final boolean LOADED = FabricLoader.getInstance().isModLoaded("polydium");
	private static final boolean TESTED = version("polydium").startsWith("1.4.48") && version("minecraft").startsWith("26.2");

	private PolydiumClashes() {{}}

	private static String version(String mod) {{
		return FabricLoader.getInstance().getModContainer(mod).map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
	}}

	public static boolean standsDown(String mixinClassName) {{
		String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
		if (!LOADED || TESTED && !NAMES.contains(simple)) return false;
		MixinHealth.recordStoodDown(simple, "polydium");
		return true;
	}}
}}
''', encoding='utf-8')

START = '	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {\n'
for plugin in PLUGINS:
    text = plugin.read_text(encoding='utf-8')
    if text.count(START) != 1:
        raise SystemExit(f"{plugin.name} isn't what this script expects")
    plugin.write_text(text.replace(START, START + '		if (PolydiumClashes.standsDown(mixinClassName)) return false;\n'), encoding='utf-8')
