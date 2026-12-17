package net.minecraft.world.gen.area;

/**
 * Eaglercraft Online: memo cache for biome-layer pixels, keyed by (x, z) ints.
 *
 * Replaces Long2IntLinkedOpenHashMap keyed by ChunkPos.asLong(x, z). Layer pixel values are pure
 * functions of (x, z) and the seed, so any cache policy returns identical results; this one is a
 * direct-mapped table with no 64-bit keys, no allocation and no locking, which matters a lot under
 * TeaVM's JavaScript backend where every long operation allocates.
 */
public final class IntPairCache {
    public static final int MISSING = Integer.MIN_VALUE;

    private int mask = -1;
    private int[] xs;
    private int[] zs;
    private int[] values;

    /** Grow the table so it comfortably holds {@code maxEntries} recent pixels. */
    public void ensureCapacity(int maxEntries) {
        int want = Integer.highestOneBit(Math.max(64, maxEntries) * 4 - 1) << 1;
        if (want > 8192) {
            want = 8192;
        }
        if (this.values != null && this.values.length >= want) {
            return;
        }
        this.mask = want - 1;
        this.xs = new int[want];
        this.zs = new int[want];
        this.values = new int[want];
        java.util.Arrays.fill(this.values, MISSING);
    }

    private int slot(int x, int z) {
        int h = x * 0x9E3779B1 + z * 0x85EBCA77;
        h ^= h >>> 15;
        h *= 0x2C1B3C6D;
        h ^= h >>> 12;
        return h & this.mask;
    }

    public int get(int x, int z) {
        int i = slot(x, z);
        int v = this.values[i];
        if (v != MISSING && this.xs[i] == x && this.zs[i] == z) {
            return v;
        }
        return MISSING;
    }

    public void put(int x, int z, int value) {
        int i = slot(x, z);
        this.xs[i] = x;
        this.zs[i] = z;
        this.values[i] = value;
    }
}
