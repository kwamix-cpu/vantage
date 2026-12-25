package vantage.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class BoolOption extends Option<Boolean> {
    public BoolOption(String id, String label, String description, boolean def) {
        super(id, label, description, def);
    }

    public boolean on() { return get(); }

    private Runnable flipped;

    /** Runs {@code r} whenever the player flips this switch, not when it's loaded, reset or copied. */
    public void onFlip(Runnable r) { flipped = r; }

    public void toggle() {
        boolean was = on();
        set(resting() ? !get() : !value);
        if (flipped != null && on() != was) flipped.run();
    }

    @Override public JsonElement toJson() { return new JsonPrimitive(value); }

    @Override public void fromJson(JsonElement e) {
        if (e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) value = e.getAsBoolean();
    }
}
