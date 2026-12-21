package vantage.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.concurrent.CompletableFuture;

/** Everything the game builds from the signed-in account when it starts, so the account switcher can replace it. */
@Mixin(Minecraft.class)
public interface AccountAccessor {
    @Mutable @Accessor("user") void vantage$user(User v);

    @Mutable @Accessor("profileFuture") void vantage$profile(CompletableFuture<?> v);

    @Mutable @Accessor("userApiService") void vantage$api(UserApiService v);

    @Mutable @Accessor("userPropertiesFuture") void vantage$properties(CompletableFuture<?> v);

    @Mutable @Accessor("playerSocialManager") void vantage$social(PlayerSocialManager v);

    @Accessor("remoteFriendListUpdateHandler") RemoteFriendListUpdateHandler vantage$friends();

    @Mutable @Accessor("remoteFriendListUpdateHandler") void vantage$friends(RemoteFriendListUpdateHandler v);

    @Mutable @Accessor("telemetryManager") void vantage$telemetry(ClientTelemetryManager v);

    @Mutable @Accessor("profileKeyPairManager") void vantage$keys(ProfileKeyPairManager v);

    @Accessor("reportingContext") void vantage$reporting(ReportingContext v);
}
