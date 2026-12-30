package xyz.byqy.vane.common.audit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * 审计变更采集上下文（ADR-023）：由审计切面开启，service 在事务内上报 before/after。
 * 使用栈结构支持嵌套 {@code @Audit} 调用，内层 clear 不会冲掉外层上下文。
 */
public final class AuditContext {

    private static final ThreadLocal<Deque<AuditContext>> STACK = ThreadLocal.withInitial(ArrayDeque::new);

    private final List<ChangeRecord> records = new ArrayList<>();
    private Integer affectedCount;

    private AuditContext() {
    }

    /** 切面调用前开启并压栈。 */
    public static AuditContext begin() {
        AuditContext context = new AuditContext();
        STACK.get().push(context);
        return context;
    }

    public static AuditContext current() {
        return STACK.get().peek();
    }

    /** 切面 finally 调用：弹出当前层，栈空时清理 ThreadLocal。 */
    public static void clear() {
        Deque<AuditContext> deque = STACK.get();
        if (!deque.isEmpty()) {
            deque.pop();
        }
        if (deque.isEmpty()) {
            STACK.remove();
        }
    }

    public static void record(Object before, Object after, String... fields) {
        AuditContext context = current();
        if (context != null) {
            context.records.add(new ChangeRecord(before, after, List.of(fields)));
        }
    }

    public static void recordCreated(Object after, String... fields) {
        record(null, after, fields);
    }

    public static void recordDeleted(Object before, String... fields) {
        record(before, null, fields);
    }

    public static void setAffectedCount(int count) {
        AuditContext context = current();
        if (context != null) {
            context.affectedCount = count;
        }
    }

    public Integer affectedCount() {
        return affectedCount;
    }

    public List<ChangeRecord> records() {
        return List.copyOf(records);
    }

    /** 单条变更：before/after 为 Map 或普通对象，字段为白名单。 */
    public record ChangeRecord(Object before, Object after, List<String> fields) {
    }
}
