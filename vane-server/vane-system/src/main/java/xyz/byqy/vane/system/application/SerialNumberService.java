package xyz.byqy.vane.system.application;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import xyz.byqy.vane.common.error.ApiException;
import xyz.byqy.vane.common.error.CommonErrors;

/**
 * 业务编号规则（ADM-07 / ADR-033）：规则维护 + 原子取号。
 *
 * <p>取号在同一事务内用 {@code SELECT ... FOR UPDATE} 锁住规则行，再递增 {@code last_value}，
 * 因此并发调用不会重号；表上的 {@code version} 同时递增，保留乐观锁语义供将来扩展。
 * 周期按 UTC 自然日 / 月 / 年判断，跨周期把序列重置为 1。</p>
 *
 * <p>其它后端模块可直接注入本服务调用 {@link #next(String)}，不必绕 HTTP。</p>
 */
@Service
public class SerialNumberService {

    public record SerialRuleView(UUID id, String ruleCode, String pattern, String resetPeriod,
                                 long lastValue, Instant lastResetAt, long version, Instant updatedAt) {
    }

    private record RuleRow(String pattern, String resetPeriod, long lastValue, Instant lastResetAt) {
    }

    private static final String COLUMNS = "id, rule_code, pattern, reset_period, last_value, last_reset_at, version, updated_at";
    private static final List<String> PERIODS = List.of("NONE", "DAY", "MONTH", "YEAR");

    private final JdbcTemplate jdbc;

    public SerialNumberService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<SerialRuleView> list() {
        return jdbc.query("select " + COLUMNS + " from sys_serial_rule order by rule_code",
                (rs, n) -> mapView(rs));
    }

    public SerialRuleView get(String ruleCode) {
        List<SerialRuleView> rows = jdbc.query(
                "select " + COLUMNS + " from sys_serial_rule where rule_code = ?",
                (rs, n) -> mapView(rs), ruleCode);
        if (rows.isEmpty()) {
            throw new ApiException(CommonErrors.SERIAL_RULE_NOT_FOUND);
        }
        return rows.get(0);
    }

    @Transactional
    public UUID create(String ruleCode, String pattern, String resetPeriod, UUID actor) {
        SerialPattern.parse(pattern);
        requirePeriod(resetPeriod);
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("""
                    insert into sys_serial_rule (id, rule_code, pattern, reset_period, created_by, updated_by)
                    values (?, ?, ?, ?, ?, ?)
                    """, id, ruleCode, pattern, resetPeriod, actor, actor);
        } catch (DuplicateKeyException e) {
            throw new ApiException(CommonErrors.SERIAL_RULE_CODE_TAKEN);
        }
        return id;
    }

    @Transactional
    public void update(String ruleCode, String pattern, String resetPeriod, UUID actor) {
        SerialPattern.parse(pattern);
        requirePeriod(resetPeriod);
        Timestamp now = Timestamp.from(Instant.now());
        int changed = jdbc.update("""
                update sys_serial_rule
                   set pattern = ?, reset_period = ?, version = version + 1,
                       updated_at = ?, updated_by = ?
                 where rule_code = ?
                """, pattern, resetPeriod, now, actor, ruleCode);
        if (changed == 0) {
            throw new ApiException(CommonErrors.SERIAL_RULE_NOT_FOUND);
        }
    }

    @Transactional
    public void delete(String ruleCode, UUID actor) {
        int changed = jdbc.update("delete from sys_serial_rule where rule_code = ?", ruleCode);
        if (changed == 0) {
            throw new ApiException(CommonErrors.SERIAL_RULE_NOT_FOUND);
        }
    }

    /** 预览下一个编号，不递增序列；并发下仅作展示，不保证与随后取号一致。 */
    public String preview(String ruleCode) {
        RuleRow row = readRow(ruleCode, false);
        Instant now = Instant.now();
        long value = nextValue(row, now);
        return SerialPattern.parse(row.pattern()).render(LocalDate.ofInstant(now, ZoneOffset.UTC), value);
    }

    /** 供业务模块直接调用（无操作者上下文）；必须走代理开启事务，否则行锁会随自动提交立即释放。 */
    @Transactional
    public String next(String ruleCode) {
        return next(ruleCode, null);
    }

    /** 原子取下一个编号：行锁 + 递增 + 渲染，事务提交后其它调用才能继续。 */
    @Transactional
    public String next(String ruleCode, UUID actor) {
        RuleRow row = readRow(ruleCode, true);
        Instant now = Instant.now();
        long value = nextValue(row, now);
        Timestamp stamp = Timestamp.from(now);
        jdbc.update("""
                update sys_serial_rule
                   set last_value = ?, last_reset_at = ?, version = version + 1,
                       updated_at = ?, updated_by = ?
                 where rule_code = ?
                """, value, stamp, stamp, actor, ruleCode);
        return SerialPattern.parse(row.pattern()).render(LocalDate.ofInstant(now, ZoneOffset.UTC), value);
    }

    private RuleRow readRow(String ruleCode, boolean forUpdate) {
        String sql = "select pattern, reset_period, last_value, last_reset_at from sys_serial_rule where rule_code = ?"
                + (forUpdate ? " for update" : "");
        List<RuleRow> rows = jdbc.query(sql, (rs, n) -> new RuleRow(
                rs.getString("pattern"), rs.getString("reset_period"), rs.getLong("last_value"),
                toInstant(rs.getTimestamp("last_reset_at"))), ruleCode);
        if (rows.isEmpty()) {
            throw new ApiException(CommonErrors.SERIAL_RULE_NOT_FOUND);
        }
        return rows.get(0);
    }

    private static long nextValue(RuleRow row, Instant now) {
        return shouldReset(row.resetPeriod(), row.lastResetAt(), now) ? 1 : row.lastValue() + 1;
    }

    private static boolean shouldReset(String period, Instant lastResetAt, Instant now) {
        if ("NONE".equals(period)) {
            return false;
        }
        if (lastResetAt == null) {
            return true;
        }
        LocalDate last = LocalDate.ofInstant(lastResetAt, ZoneOffset.UTC);
        LocalDate current = LocalDate.ofInstant(now, ZoneOffset.UTC);
        return switch (period) {
            case "DAY" -> !last.equals(current);
            case "MONTH" -> last.getYear() != current.getYear() || last.getMonthValue() != current.getMonthValue();
            case "YEAR" -> last.getYear() != current.getYear();
            default -> false;
        };
    }

    private static void requirePeriod(String period) {
        if (period == null || !PERIODS.contains(period)) {
            throw new ApiException(CommonErrors.VALIDATION_INVALID);
        }
    }

    private static SerialRuleView mapView(ResultSet rs) throws SQLException {
        return new SerialRuleView(
                rs.getObject("id", UUID.class), rs.getString("rule_code"), rs.getString("pattern"),
                rs.getString("reset_period"), rs.getLong("last_value"),
                toInstant(rs.getTimestamp("last_reset_at")), rs.getLong("version"),
                toInstant(rs.getTimestamp("updated_at")));
    }

    private static Instant toInstant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
