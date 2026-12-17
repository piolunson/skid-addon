package we.arketamine.christmasgift.util;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Checks whether chunks along a flight heading ahead of the player are loaded.
 */
public final class ChunkLoadAhead {
    private static final double SAMPLE_STEP = 4.0;

    private ChunkLoadAhead() {}

    public static boolean hasUnloadedChunkAhead(ClientLevel level, Vec3 position, Vec3 direction,
                                                double lookAhead) {
        double horizontalLength = direction.horizontalDistance();
        if (horizontalLength < 1.0e-4 || lookAhead <= 0.0) return false;

        double directionX = direction.x / horizontalLength;
        double directionZ = direction.z / horizontalLength;
        for (double distance = SAMPLE_STEP; distance <= lookAhead; distance += SAMPLE_STEP) {
            int cx = SectionPos.blockToSectionCoord(Mth.floor(position.x + directionX * distance));
            int cz = SectionPos.blockToSectionCoord(Mth.floor(position.z + directionZ * distance));
            if (!level.hasChunk(cx, cz)) return true;
        }
        return false;
    }
}
