package vantix.vk;

import org.lwjgl.util.shaderc.Shaderc;

import java.util.HashSet;
import java.util.Set;
import java.util.function.LongUnaryOperator;
import java.util.regex.Pattern;

/** Shaders of resource packs may use a name that's a word of the language in newer versions of it. Those get another name. */
public final class Words {
    private Words() {}

    private static final Pattern TAKEN = Pattern.compile("'(\\w+)' : Reserved word");

    /** Compiles, and does it again with other names for as long as that's what's wrong. The first answer is given when it never works. */
    public static long compile(long options, LongUnaryOperator compiler) {
        long first = compiler.applyAsLong(options);
        if (works(first)) return first;
        Set<String> renamed = new HashSet<>();
        long with = 0, last = first;
        try {
            while (true) {
                int before = renamed.size();
                for (var found = TAKEN.matcher(String.valueOf(Shaderc.shaderc_result_get_error_message(last))); found.find(); ) {
                    if (!renamed.add(found.group(1))) continue;
                    if (with == 0) with = Shaderc.shaderc_compile_options_clone(options);
                    Shaderc.shaderc_compile_options_add_macro_definition(with, found.group(1), "vantix_" + found.group(1));
                }
                if (last != first) Shaderc.shaderc_result_release(last);
                if (renamed.size() == before) return first;
                last = compiler.applyAsLong(with);
                if (works(last)) {
                    Shaderc.shaderc_result_release(first);
                    return last;
                }
            }
        } finally {
            if (with != 0) Shaderc.shaderc_compile_options_release(with);
        }
    }

    private static boolean works(long result) { return Shaderc.shaderc_result_get_compilation_status(result) == Shaderc.shaderc_compilation_status_success; }
}
