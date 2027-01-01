package vantage.ui;

/** What signing in as another account comes down to, in words a player knows (2.0.2). The switcher reports it in more and stranger ones. */
final class SignInSteps {
    private SignInSteps() {}

    static final int OPEN = 0, CHECK = 1, READY = 2, DONE = 3;
    static final String[] NAMES = {"Open the saved sign-in", "Check with Microsoft", "Get the game ready"};
    static final String[] ADDING = {"Sign in on Microsoft's page", "Check the account", "Save it"};

    /** Which step one of the switcher's stages belongs to. One it adds later counts as checking. */
    static int of(String stage) {
        return switch (stage.substring(stage.lastIndexOf('.') + 1)) {
            case "initializing", "decrypting" -> OPEN;
            case "encrypting", "finalizing", "services" -> READY;
            default -> CHECK;
        };
    }

    /** The same while adding one. */
    static int adding(String stage) {
        return switch (stage.substring(stage.lastIndexOf('.') + 1)) {
            case "initializing", "server", "link", "linkClient" -> 0;
            case "encrypting", "finalizing" -> 2;
            default -> 1;
        };
    }

    /** What went wrong and what to do about it. key is the switcher's name for it, or null when it has none. */
    static String wrong(String key, boolean adding) {
        return switch (key == null ? "" : key.substring(key.lastIndexOf('.') + 1)) {
            case "connect" -> "Microsoft's sign-in servers can't be reached. Check your internet, then try again.";
            case "decrypt" -> "The saved sign-in didn't open. Check your password if you set one, or remove this account and add it again.";
            case "world" -> "Leave the world or server you're in first, then switch.";
            case "noXbox" -> "This Microsoft account has no Xbox profile. Sign in to the Minecraft launcher with it once, then try again.";
            case "xboxAvailable" -> "Xbox Live isn't available in this account's region.";
            case "xboxAdult" -> "A parent or guardian has to approve this Xbox account first.";
            case "cancel" -> "The sign-in was cancelled on Microsoft's page.";
            case "query" -> "The browser came back without an answer. Try again, and use the page the game opens.";
            case "noProfile" -> "This account has no Minecraft profile. Check in the Minecraft launcher that it owns the game.";
            default -> adding ? "Adding it didn't work. Try again. The game's log has the details." : "Signing in didn't work. Try again, or remove this account and add it again. The game's log has the details.";
        };
    }
}
