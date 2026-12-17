package me.jellysquid.mods.sodium.client.util.rand;

import net.lax1dude.eaglercraft.Random;

/**
 * Client-side fast random, used for display ticks, chunk meshing and model variants.
 *
 * Eaglercraft Online: originally XoRoShiRo128** on 64-bit longs (Sodium). That is fast on a JVM,
 * but the TeaVM JavaScript backend has no native 64-bit integers and emulates every long
 * operation with objects, which made this class the single biggest CPU cost in-game.
 * It is now xoshiro128** on 32-bit ints, which JS (and WASM) run natively. The class name
 * and API are kept so callers don't change. It is never used for world generation, so
 * world seeds are unaffected.
 */
public class XoRoShiRoRandom extends Random {
    private static final long serialVersionUID = 1L;

    private static int seedUniquifier = (int) System.nanoTime() ^ 0x9E3779B9;

    private long seed = Long.MIN_VALUE;
    private boolean hasSavedState;
    private int p0, p1, p2, p3; // state right after the last setSeed, for fast re-seeding
    private int s0, s1, s2, s3;

    public static long randomSeed() {
        seedUniquifier = seedUniquifier * 0x2C1B3C6D + 0x297A2D39;
        return ((long) seedUniquifier << 32) ^ System.nanoTime();
    }

    public XoRoShiRoRandom() {
        this(XoRoShiRoRandom.randomSeed());
    }

    public XoRoShiRoRandom(final long seed) {
        this.setSeed(seed);
    }

    private static int mix32(int z) {
        z = (z ^ (z >>> 16)) * 0x85EBCA6B;
        z = (z ^ (z >>> 13)) * 0xC2B2AE35;
        return z ^ (z >>> 16);
    }

    @Override
    public void setSeed(final long seed) {
        if (this.hasSavedState && this.seed == seed) {
            this.s0 = this.p0;
            this.s1 = this.p1;
            this.s2 = this.p2;
            this.s3 = this.p3;
            return;
        }
        int x = (int) seed ^ (int) (seed >>> 32);
        // splitmix32-style expansion into four non-zero words
        int a = mix32(x += 0x9E3779B9);
        int b = mix32(x += 0x9E3779B9);
        int c = mix32(x += 0x9E3779B9);
        int d = mix32(x + 0x9E3779B9);
        if ((a | b | c | d) == 0) {
            a = 1;
        }
        this.p0 = this.s0 = a;
        this.p1 = this.s1 = b;
        this.p2 = this.s2 = c;
        this.p3 = this.s3 = d;
        this.seed = seed;
        this.hasSavedState = true;
    }

    public XoRoShiRoRandom setSeedAndReturn(final long seed) {
        this.setSeed(seed);
        return this;
    }

    @Override
    public int nextInt() {
        final int s1 = this.s1;
        final int result = Integer.rotateLeft(s1 * 5, 7) * 9;
        final int t = s1 << 9;
        this.s2 ^= this.s0;
        this.s3 ^= s1;
        this.s1 ^= this.s2;
        this.s0 ^= this.s3;
        this.s2 ^= t;
        this.s3 = Integer.rotateLeft(this.s3, 11);
        return result;
    }

    @Override
    protected int next(int bits) {
        return this.nextInt() >>> (32 - bits);
    }

    @Override
    public int nextInt(final int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("illegal bound " + n + " (must be positive)");
        }
        int r = this.nextInt() >>> 1;
        final int m = n - 1;
        if ((n & m) == 0) {
            return r & m;
        }
        for (int u = r; u - (r = u % n) + m < 0; u = this.nextInt() >>> 1)
            ;
        return r;
    }

    @Override
    public long nextLong() {
        return ((long) this.nextInt() << 32) ^ (this.nextInt() & 0xFFFFFFFFL);
    }

    public long nextLong(final long n) {
        if (n <= 0) {
            throw new IllegalArgumentException("illegal bound " + n + " (must be positive)");
        }
        if (n <= Integer.MAX_VALUE) {
            return this.nextInt((int) n);
        }
        long u = this.nextLong() >>> 1, t;
        final long m = n - 1;
        while (u + m - (t = u % n) < 0) {
            u = this.nextLong() >>> 1;
        }
        return t;
    }

    @Override
    public double nextDouble() {
        return ((this.nextInt() >>> 6) * 134217728.0 + (this.nextInt() >>> 5)) * 0x1.0p-53;
    }

    @Override
    public float nextFloat() {
        return (this.nextInt() >>> 8) * 0x1.0p-24f;
    }

    @Override
    public boolean nextBoolean() {
        return this.nextInt() < 0;
    }

    @Override
    public void nextBytes(final byte[] bytes) {
        int i = bytes.length, n;
        while (i != 0) {
            n = Math.min(i, 4);
            for (int bits = this.nextInt(); n-- != 0; bits >>= 8) {
                bytes[--i] = (byte) bits;
            }
        }
    }
}
