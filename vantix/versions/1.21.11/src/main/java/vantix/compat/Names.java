package vantix.compat;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.MappingResolver;

/** The names some of the game's methods have while it runs. This version's are changed when the game is put together. */
public final class Names {
    private Names() {}

    private static final String ENTITY = "net.minecraft.class_1297", BLOCK = "net.minecraft.class_4970";
    private static final String POWER = "(Lnet/minecraft/class_2680;Lnet/minecraft/class_1922;Lnet/minecraft/class_2338;Lnet/minecraft/class_2350;)I";

    public static final String CAN_BE_COLLIDED_WITH = name(ENTITY, "method_30948", "(Lnet/minecraft/class_1297;)Z");
    public static final String CAN_COLLIDE_WITH = name(ENTITY, "method_30949", "(Lnet/minecraft/class_1297;)Z");
    public static final String GET_COLLISION_SHAPE = name(BLOCK, "method_9549",
            "(Lnet/minecraft/class_2680;Lnet/minecraft/class_1922;Lnet/minecraft/class_2338;Lnet/minecraft/class_3726;)Lnet/minecraft/class_265;");
    public static final String GET_SIGNAL = name(BLOCK, "method_9524", POWER);
    public static final String GET_DIRECT_SIGNAL = name(BLOCK, "method_9603", POWER);

    private static String name(String owner, String method, String descriptor) {
        MappingResolver names = FabricLoader.getInstance().getMappingResolver();
        return names.mapMethodName("intermediary", owner, method, descriptor);
    }
}
