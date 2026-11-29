package com.example.aerolocator;

/**
 * 指针角度的纯数学部分（不依赖客户端类，方便在无头自检里验证）。
 *
 * <p>返回值约定与模型覆盖表一致：0 = 画面上方，0.25 = 画面右方，0.5 = 下方。
 *
 * <ul>
 *   <li>{@link #relative}：手持/背包里，画面上方 = 角色正前方；</li>
 *   <li>{@link #absolute}：固定安装（展示框、导航台），画面上方 = 世界正北。</li>
 * </ul>
 */
public final class LocatorAngles {

    private LocatorAngles() {
    }

    /** 相对角色朝向的方位角；{@code yawDegrees} 为 Minecraft 偏航角（0 = 南，90 = 西）。 */
    public static float relative(double yawDegrees, double x, double z, double targetX, double targetZ) {
        double dx = targetX - x;
        double dz = targetZ - z;
        if (dx * dx + dz * dz < 1.0E-6) {
            return 0.0F;
        }
        // 目标世界偏航角：0 = +Z（南），90 = -X（西）
        double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
        return normalize(targetYaw - yawDegrees);
    }

    /** 绝对方位角：画面上方 = 正北（-Z），右方 = 正东（+X）。 */
    public static float absolute(double originX, double originZ, double targetX, double targetZ) {
        double dx = targetX - originX;
        double dz = targetZ - originZ;
        if (dx * dx + dz * dz < 1.0E-6) {
            return 0.0F;
        }
        // 顺时针从北算起：atan2(东, 北)
        double bearing = Math.toDegrees(Math.atan2(dx, -dz));
        return normalize(bearing);
    }

    private static float normalize(double degrees) {
        double fraction = (degrees / 360.0) % 1.0;
        if (fraction < 0.0) {
            fraction += 1.0;
        }
        return (float) fraction;
    }
}
