package vantix.speed;

/** What all parts of a world with entities share: how many there are of a few kinds, and who waits for one to come. */
public final class Crowd {
    public final int[] counts = new int[SolidCount.KINDS];
    public final Idle.Watch parts = new Idle.Watch();
}
