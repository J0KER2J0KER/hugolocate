package com.j0ker2j0ker.hugolocate.client.locate;

import com.j0ker2j0ker.hugolocate.client.native_.CubiomesBridge;

/**
 * Predicts End City positions from the region seed formula (triangular
 * distribution) and filters by biome viability via the native cubiomes
 * binding (CubiomesBridge).
 */
public class EndCityLocator {

    private static final long WORLD_SEED = -2394875239847523984L;
    private static final long SALT = -214701234L;

    private static final int REGION_SIZE = 20; // chunks per region
    private static final int CHUNK_RANGE = 9; // sub-region range

    private static final long MASK_48 = (1L << 48) - 1;

    /** Returns {chunkX, chunkZ} of the End City attempt position for the given region. */
    public static long[] predictChunk(long worldSeed, long salt, long regX, long regZ) {
        long seed = worldSeed + regX * 341873128712L + regZ * 132897987541L + salt;
        seed ^= 0x5deece66dL;

        // triangular distribution: average of two draws per axis
        long[] draws = new long[4];
        for (int i = 0; i < draws.length; i++) {
            seed = (seed * 0x5deece66dL + 0xbL) & MASK_48;
            draws[i] = (seed >> 17) % CHUNK_RANGE;
        }

        long chunkX = regX * REGION_SIZE + (draws[0] + draws[1]) / 2;
        long chunkZ = regZ * REGION_SIZE + (draws[2] + draws[3]) / 2;
        return new long[]{chunkX, chunkZ};
    }

    private static long regionOfBlock(long coord) {
        return Math.floorDiv(coord, (long) REGION_SIZE * 16);
    }

    /** Up to 3 nearest biome-viable predicted End City positions, sorted by distance. */
    public static java.util.List<LocateResult> findNearest(long playerX, long playerZ, int searchRadiusRegions) {
        long playerRegX = regionOfBlock(playerX);
        long playerRegZ = regionOfBlock(playerZ);

        java.util.List<LocateResult> results = new java.util.ArrayList<>();

        for (int dx = -searchRadiusRegions; dx <= searchRadiusRegions; dx++) {
            for (int dz = -searchRadiusRegions; dz <= searchRadiusRegions; dz++) {
                long regX = playerRegX + dx;
                long regZ = playerRegZ + dz;
                long[] chunk = predictChunk(WORLD_SEED, SALT, regX, regZ);
                long blockX = chunk[0] * 16; // no +9 offset - large structure placement
                long blockZ = chunk[1] * 16;

                if (!CubiomesBridge.isViableEndCityPos(WORLD_SEED, (int) blockX, (int) blockZ)
                        || !CubiomesBridge.isViableEndCityTerrain(WORLD_SEED, (int) blockX, (int) blockZ)) {
                    continue;
                }

                double dist = Math.hypot(blockX - playerX, blockZ - playerZ);
                results.add(new LocateResult(blockX, blockZ, dist));
            }
        }

        results.sort(java.util.Comparator.comparingDouble(LocateResult::distance));
        return results.subList(0, Math.min(3, results.size()));
    }
}
