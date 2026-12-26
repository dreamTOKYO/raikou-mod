package jp.raikou.tank.client;

import jp.raikou.tank.RaikouMod;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/** 鉄の稜線から書き出した三角形メッシュ */
final class TankModel {
    record Mesh(float[] v, float[] n, int[] color) {}

    final float[] turretPivot = new float[3], gunPivot = new float[3];
    /** [車体/砲塔/砲][迷彩/単色] */
    final Mesh[][] parts = new Mesh[3][2];

    private static final Map<String, TankModel> CACHE = new HashMap<>();

    static TankModel get(String id) {
        return CACHE.computeIfAbsent(id, TankModel::load);
    }

    private static TankModel load(String id) {
        ResourceLocation path = new ResourceLocation(RaikouMod.ID, "tank/" + id + ".bin");
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                Minecraft.getInstance().getResourceManager().getResourceOrThrow(path).open()))) {
            TankModel m = new TankModel();
            for (int i = 0; i < 3; i++) m.turretPivot[i] = in.readFloat();
            for (int i = 0; i < 3; i++) m.gunPivot[i] = in.readFloat();
            for (int part = 0; part < 3; part++) {
                for (int mat = 0; mat < 2; mat++) {
                    int count = in.readInt();
                    float[] v = new float[count * 5];
                    float[] n = new float[count];
                    int[] color = new int[count];
                    for (int i = 0; i < count; i++) {
                        for (int k = 0; k < 5; k++) v[i * 5 + k] = in.readFloat();
                        color[i] = in.readUnsignedByte() << 16 | in.readUnsignedByte() << 8 | in.readUnsignedByte();
                    }
                    for (int t = 0; t + 2 < count; t += 3) {
                        int a = t * 5, b = a + 5, c = a + 10;
                        float ux = v[b] - v[a], uy = v[b + 1] - v[a + 1], uz = v[b + 2] - v[a + 2];
                        float wx = v[c] - v[a], wy = v[c + 1] - v[a + 1], wz = v[c + 2] - v[a + 2];
                        float nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx;
                        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                        if (len > 0) {
                            n[t] = nx / len;
                            n[t + 1] = ny / len;
                            n[t + 2] = nz / len;
                        }
                    }
                    m.parts[part][mat] = new Mesh(v, n, color);
                }
            }
            return m;
        } catch (IOException ex) {
            throw new IllegalStateException("戦車モデルを読み込めません: " + path, ex);
        }
    }
}
