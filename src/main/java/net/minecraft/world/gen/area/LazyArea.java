package net.minecraft.world.gen.area;

import net.minecraft.world.gen.layer.traits.IPixelTransformer;

public final class LazyArea implements IArea {
    private final IPixelTransformer pixelTransformer;
    private final IntPairCache cachedValues;
    private final int maxCacheSize;

    public LazyArea(IntPairCache cache, int maxCacheSize, IPixelTransformer pixelTransformer) {
        this.cachedValues = cache;
        this.maxCacheSize = maxCacheSize;
        this.pixelTransformer = pixelTransformer;
        cache.ensureCapacity(maxCacheSize);
    }

    public int getValue(int x, int z) {
        int j = this.cachedValues.get(x, z);
        if (j != IntPairCache.MISSING) {
            return j;
        }
        int k = this.pixelTransformer.apply(x, z);
        this.cachedValues.put(x, z, k);
        return k;
    }

    public int getmaxCacheSize() {
        return this.maxCacheSize;
    }
}
