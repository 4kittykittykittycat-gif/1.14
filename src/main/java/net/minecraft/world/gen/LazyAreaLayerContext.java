package net.minecraft.world.gen;

import net.lax1dude.eaglercraft.Random;
import net.minecraft.world.gen.area.IntPairCache;
import net.minecraft.world.gen.area.LazyArea;
import net.minecraft.world.gen.layer.traits.IPixelTransformer;

/**
 * Eaglercraft Online: the per-pixel position random (an LCG mix on a 64-bit state) is computed with two
 * 32-bit halves instead of Java longs. Results are bit-for-bit identical to vanilla, so world seeds
 * produce exactly the same biomes, but it avoids TeaVM's allocating long emulation, which was the
 * largest cost of world generation in the browser.
 */
public class LazyAreaLayerContext implements IExtendedNoiseRandom<LazyArea> {
    // 6364136223846793005L and 1442695040888963407L split into hi/lo words
    private static final int MUL_HI = 0x5851F42D, MUL_LO = 0x4C957F2D;
    private static final int ADD_HI = 0x14057B7E, ADD_LO = 0xF767814F;

    private final IntPairCache cache;
    private final int maxCacheSize;
    protected long field_215717_a;
    protected ImprovedNoiseGenerator field_215718_b;
    private long field_215719_e;

    // field_215719_e (world/layer seed) and field_215720_f (position state) as hi/lo words
    private int seedHi, seedLo;
    private int posHi, posLo;

    // result registers for the 64-bit helpers (no allocation)
    private int rHi, rLo;

    public LazyAreaLayerContext(int maxCacheSizeIn, long seedIn, long seedModifierIn) {
        this.field_215717_a = seedModifierIn;
        this.field_215717_a *= this.field_215717_a * 6364136223846793005L + 1442695040888963407L;
        this.field_215717_a += seedModifierIn;
        this.field_215717_a *= this.field_215717_a * 6364136223846793005L + 1442695040888963407L;
        this.field_215717_a += seedModifierIn;
        this.field_215717_a *= this.field_215717_a * 6364136223846793005L + 1442695040888963407L;
        this.field_215717_a += seedModifierIn;
        this.cache = new IntPairCache();
        this.maxCacheSize = maxCacheSizeIn;
        this.func_215716_a(seedIn);
    }

    public LazyArea func_212861_a_(IPixelTransformer p_212861_1_) {
        return new LazyArea(this.cache, this.maxCacheSize, p_212861_1_);
    }

    public LazyArea func_212859_a_(IPixelTransformer p_212859_1_, LazyArea p_212859_2_) {
        return new LazyArea(this.cache, Math.min(1024, p_212859_2_.getmaxCacheSize() * 4), p_212859_1_);
    }

    public LazyArea makeArea(IPixelTransformer p_212860_1_, LazyArea p_212860_2_, LazyArea p_212860_3_) {
        return new LazyArea(this.cache, Math.min(1024, Math.max(p_212860_2_.getmaxCacheSize(), p_212860_3_.getmaxCacheSize()) * 4), p_212860_1_);
    }

    public void func_215716_a(long p_215716_1_) {
        this.field_215719_e = p_215716_1_;
        this.field_215719_e *= this.field_215719_e * 6364136223846793005L + 1442695040888963407L;
        this.field_215719_e += this.field_215717_a;
        this.field_215719_e *= this.field_215719_e * 6364136223846793005L + 1442695040888963407L;
        this.field_215719_e += this.field_215717_a;
        this.field_215719_e *= this.field_215719_e * 6364136223846793005L + 1442695040888963407L;
        this.field_215719_e += this.field_215717_a;
        this.seedHi = (int) (this.field_215719_e >>> 32);
        this.seedLo = (int) this.field_215719_e;
        this.field_215718_b = new ImprovedNoiseGenerator(new Random(p_215716_1_));
    }

    /** r = a * b (low 64 bits), 16-bit limbs so every partial product fits an unsigned int. */
    private void mul(int aHi, int aLo, int bHi, int bLo) {
        int a48 = aHi >>> 16, a32 = aHi & 0xFFFF, a16 = aLo >>> 16, a00 = aLo & 0xFFFF;
        int b48 = bHi >>> 16, b32 = bHi & 0xFFFF, b16 = bLo >>> 16, b00 = bLo & 0xFFFF;
        int c48, c32, c16, c00;
        c00 = a00 * b00;
        c16 = c00 >>> 16;
        c00 &= 0xFFFF;
        c16 += a16 * b00;
        c32 = c16 >>> 16;
        c16 &= 0xFFFF;
        c16 += a00 * b16;
        c32 += c16 >>> 16;
        c16 &= 0xFFFF;
        c32 += a32 * b00;
        c48 = c32 >>> 16;
        c32 &= 0xFFFF;
        c32 += a16 * b16;
        c48 += c32 >>> 16;
        c32 &= 0xFFFF;
        c32 += a00 * b32;
        c48 += c32 >>> 16;
        c32 &= 0xFFFF;
        c48 += a48 * b00 + a32 * b16 + a16 * b32 + a00 * b48;
        c48 &= 0xFFFF;
        this.rHi = (c48 << 16) | c32;
        this.rLo = (c16 << 16) | c00;
    }

    /** r = r + (bHi:bLo) */
    private void add(int bHi, int bLo) {
        int lo = this.rLo + bLo;
        int carry = (lo ^ 0x80000000) < (this.rLo ^ 0x80000000) ? 1 : 0;
        this.rHi = this.rHi + bHi + carry;
        this.rLo = lo;
    }

    /** pos = pos * (pos * MUL + ADD) + (addHi:addLo) */
    private void step(int addHi, int addLo) {
        int sHi = this.posHi, sLo = this.posLo;
        mul(sHi, sLo, MUL_HI, MUL_LO);
        add(ADD_HI, ADD_LO);
        mul(sHi, sLo, this.rHi, this.rLo);
        add(addHi, addLo);
        this.posHi = this.rHi;
        this.posLo = this.rLo;
    }

    public void setPosition(long x, long z) {
        int xLo = (int) x, xHi = (int) (x >> 32);
        int zLo = (int) z, zHi = (int) (z >> 32);
        this.posHi = this.seedHi;
        this.posLo = this.seedLo;
        step(xHi, xLo);
        step(zHi, zLo);
        step(xHi, xLo);
        step(zHi, zLo);
    }

    public int random(int bound) {
        // (pos >> 24) is a signed 40-bit value: exact as a double, and double % matches long %
        double v = (double) this.posHi * 256.0 + (double) (this.posLo >>> 24);
        int i = (int) (v % (double) bound);
        if (i < 0) {
            i += bound;
        }
        step(this.seedHi, this.seedLo);
        return i;
    }

    public ImprovedNoiseGenerator getNoiseGenerator() {
        return this.field_215718_b;
    }
}
