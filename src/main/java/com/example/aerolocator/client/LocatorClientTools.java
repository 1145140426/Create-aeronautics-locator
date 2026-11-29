package com.example.aerolocator.client;

import com.example.aerolocator.LocatorData;
import com.example.aerolocator.LocatorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 客户端通用小工具：查「有没有未激活定位器」、从 Xaero 路径点管理界面读出当前选中的路径点。
 *
 * <p>Xaero 的实现（实测 26.5.0）：
 * <pre>
 * GuiWaypoints
 *   ├─ private List list;                      // GuiWaypoints$List extends ObjectSelectionList&lt;WaypointEntry&gt;
 *   ...
 * GuiWaypoints$List
 *   ├─ private Waypoint getWaypoint(int)       // 行号 → Waypoint
 *   └─ protected boolean isSelectedItem(int)   // 该行是否被选中（Xaero 用 selectedListSet 维护）
 * GuiWaypoints$List$WaypointEntry
 *   └─ private int index;                      // 行号
 * </pre>
 * 所以这里先找 {@code ObjectSelectionList} 字段，再用「选中行号 → getWaypoint(int)」拿到路径点，
 * 尽量不依赖 Xaero 内部的排序列表字段。
 */
public final class LocatorClientTools {

    /** 路径点信息（名字 + 坐标 + 颜色）。 */
    public record WaypointInfo(String name, int x, int y, int z, int color) {
    }

    private LocatorClientTools() {
    }

    /** 背包里是否还有未激活的定位器（生存模式获取定位需要消耗一枚）。 */
    public static boolean hasInactiveLocator() {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.getItem() instanceof LocatorItem && !LocatorData.isActive(stack)) {
                return true;
            }
        }
        return false;
    }

    /** 创造模式或背包里还有未激活定位器。 */
    public static boolean canGetLocator() {
        Player player = Minecraft.getInstance().player;
        return player != null && (player.isCreative() || hasInactiveLocator());
    }

    /** 从 Xaero 路径点管理界面读出当前选中的路径点；读不到返回 null。 */
    @Nullable
    public static WaypointInfo selectedWaypoint(Object screen) {
        Object list = findSelectionList(screen);
        if (list == null) {
            return null;
        }
        int index = selectedIndex(list);
        if (index < 0) {
            return null;
        }
        Object waypoint = invokeOneInt(list, "getWaypoint", index);
        WaypointInfo info = asWaypoint(waypoint);
        if (info != null) {
            return info;
        }
        // 兜底：直接把选中条目里包着的 Waypoint 找出来
        Object entry = invokeNoArg(list, "getSelected");
        return entry == null ? null : waypointFromEntry(entry);
    }

    /** 找到界面里的选择列表（任何 ObjectSelectionList 子类）。 */
    @Nullable
    private static Object findSelectionList(Object screen) {
        for (Class<?> c = screen.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                Object value = read(field, screen);
                if (value instanceof ObjectSelectionList<?>) {
                    return value;
                }
            }
        }
        return null;
    }

    /** 当前选中行号：优先 getSelected().index，其次扫 isSelectedItem(i)。 */
    private static int selectedIndex(Object list) {
        Object entry = invokeNoArg(list, "getSelected");
        if (entry != null) {
            Integer index = intField(entry, "index");
            if (index != null) {
                return index;
            }
        }
        // 兜底：Xaero 自己用 selectedListSet 标记高亮行
        for (int i = 0; i < 512; i++) {
            Object selected = invokeOneInt(list, "isSelectedItem", i);
            if (Boolean.TRUE.equals(selected)) {
                return i;
            }
        }
        return -1;
    }

    @Nullable
    private static WaypointInfo waypointFromEntry(Object entry) {
        for (Class<?> c = entry.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                WaypointInfo info = asWaypoint(read(field, entry));
                if (info != null) {
                    return info;
                }
            }
        }
        return null;
    }

    /** 把一个 xaero 的 Waypoint 对象读成 WaypointInfo。 */
    @Nullable
    private static WaypointInfo asWaypoint(@Nullable Object object) {
        if (object == null) {
            return null;
        }
        String className = object.getClass().getName().toLowerCase(java.util.Locale.ROOT);
        if (!className.contains("waypoint")) {
            return null;
        }
        Object name = invokeNoArg(object, "getName");
        Integer x = asInt(invokeNoArg(object, "getX"));
        Integer y = asInt(invokeNoArg(object, "getY"));
        Integer z = asInt(invokeNoArg(object, "getZ"));
        if (!(name instanceof String text) || x == null || y == null || z == null) {
            return null;
        }
        Integer color = asInt(invokeNoArg(object, "getColor"));
        return new WaypointInfo(text, x, y, z, color == null ? 0 : color);
    }

    // ------------------------------------------------------------------ 反射小工具

    @Nullable
    private static Object invokeNoArg(Object target, String name) {
        for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method method : c.getDeclaredMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == 0) {
                    try {
                        method.setAccessible(true);
                        return method.invoke(target);
                    } catch (Throwable ignored) {
                        return null;
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    private static Object invokeOneInt(Object target, String name, int argument) {
        for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Method method : c.getDeclaredMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == 1
                        && method.getParameterTypes()[0] == int.class) {
                    try {
                        method.setAccessible(true);
                        return method.invoke(target, argument);
                    } catch (Throwable ignored) {
                        return null;
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    private static Integer intField(Object target, String name) {
        for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (field.getName().equals(name) && field.getType() == int.class) {
                    Object value = read(field, target);
                    return value instanceof Integer i ? i : null;
                }
            }
        }
        return null;
    }

    @Nullable
    private static Integer asInt(@Nullable Object value) {
        return value instanceof Number number ? number.intValue() : null;
    }

    @Nullable
    private static Object read(Field field, Object target) {
        try {
            field.setAccessible(true);
            return field.get(target);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
