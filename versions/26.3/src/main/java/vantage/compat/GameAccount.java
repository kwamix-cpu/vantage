package vantage.compat;

import com.mojang.authlib.minecraft.UserApiService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportEnvironment;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.telemetry.ClientTelemetryManager;
import vantage.mixin.AccountAccessor;

import java.util.concurrent.CompletableFuture;

/** Changes the account the game plays as, by building again what Minecraft builds from it at startup. */
public final class GameAccount {
    private GameAccount() {}

    /** Asks Mojang about the account (background thread) and returns the switch itself, to run on the game thread. */
    public static Runnable prepare(Minecraft mc, User user) {
        var auth = com.mojang.authlib.services.MinecraftServicesDiscoveryService.create(mc.getProxy(), true);
        UserApiService api = auth.createUserApiService(user.getAccessToken());
        var friendsService = auth.createFriendsService(user.getAccessToken());
        UserApiService.UserProperties props;
        try {
            props = api.fetchProperties();
        } catch (Exception e) {
            props = UserApiService.OFFLINE_PROPERTIES; // what the game itself falls back to
        }
        var properties = CompletableFuture.completedFuture(props);
        var profile = CompletableFuture.completedFuture(mc.services().sessionService().fetchProfile(user.getProfileId(), true));
        ProfileKeyPairManager keys = ProfileKeyPairManager.create(api, user, mc.gameDirectory.toPath());
        return () -> {
            AccountAccessor a = (AccountAccessor) mc;
            RemoteFriendListUpdateHandler oldFriends = a.vantage$friends();
            ClientTelemetryManager oldTelemetry = mc.getTelemetryManager();
            a.vantage$user(user);
            a.vantage$profile(profile);
            a.vantage$api(api);
            a.vantage$properties(properties);
            // these read the account's properties from the game, so they come after it has the new ones
            RemoteFriendListUpdateHandler friends = new RemoteFriendListUpdateHandler(friendsService, mc);
            PlayerSocialManager social = new PlayerSocialManager(mc, api, friendsService, friends);
            a.vantage$friends(friends);
            a.vantage$social(social);
            a.vantage$telemetry(new ClientTelemetryManager(mc, api, user));
            a.vantage$keys(keys);
            a.vantage$reporting(ReportingContext.create(ReportEnvironment.local(), api));
            oldFriends.close();
            oldTelemetry.close();
            if (social.isFriendListEnabled()) friends.start();
        };
    }
}
