package xyz.byqy.vane.iam.application;

import java.util.Set;
import java.util.UUID;

/**
 * 数据范围上下文：查询层据此注入过滤条件。
 * all=true 表示不受限；否则可见集合为 deptIds ∪ (selfOnly ? 本人 : 空)。
 */
public record DataScopeContext(boolean all, Set<UUID> deptIds, boolean selfOnly, UUID userId) {

    public static DataScopeContext unrestricted(UUID userId) {
        return new DataScopeContext(true, Set.of(), false, userId);
    }

    public static DataScopeContext selfOnly(UUID userId) {
        return new DataScopeContext(false, Set.of(), true, userId);
    }

    /** 是否允许访问/写入指定部门。 */
    public boolean allowsDept(UUID deptId) {
        return all || (deptId != null && deptIds.contains(deptId));
    }

    /** 是否允许访问/操作指定用户（所属部门在范围内，或 SELF 模式下为本人）。 */
    public boolean allowsUser(UUID targetUserId, UUID targetDeptId) {
        return all
                || (targetDeptId != null && deptIds.contains(targetDeptId))
                || (selfOnly && userId != null && userId.equals(targetUserId));
    }
}
