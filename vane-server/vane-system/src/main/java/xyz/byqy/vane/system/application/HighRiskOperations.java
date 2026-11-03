package xyz.byqy.vane.system.application;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 高危写操作的判定规则（ADR-030 P2 二次确认的适用范围，口径见 {@code docs/03} §11.4）。
 *
 * <p>规则只认「HTTP 方法 + 路径」，对具体请求 URI 与能力清单里的路径模板（如
 * {@code /api/v1/admin/roles/{id}/permissions}）同样匹配，因此执行侧
 * （{@code ConfirmationInterceptor}）与描述侧（能力清单的 {@code requiresConfirmation}）
 * 共用同一份事实源，不会出现「文档说需要确认、实际不拦」的漂移。</p>
 *
 * <p>判定只覆盖不可逆或提权类写操作：删除、授权/数据范围变更、角色分配、凭据重置、
 * 关闭多因素认证。普通的内容编辑、状态流转不在此列。</p>
 */
public final class HighRiskOperations {

    /**
     * 一条规则。
     *
     * @param method HTTP 方法（大写）
     * @param path   路径正则，匹配整条路径；模板变量 {@code {id}} 按单段任意值处理
     */
    public record Rule(String method, Pattern path) {
    }

    private static final List<Rule> RULES = List.of(
            // 删除类：除 /api/v1/agent/* 自身以外的全部 DELETE（确认接口不能自我加锁）
            new Rule("DELETE", Pattern.compile("^/api/v1/(?!agent(?:/|$)).+$")),
            // 角色授权变更：直接改写「谁能做什么」
            new Rule("PUT", Pattern.compile("^/api/v1/admin/roles/[^/]+/permissions$")),
            // 角色数据范围变更：改写「能看到哪些数据」，越权风险等价于授权变更
            new Rule("PUT", Pattern.compile("^/api/v1/admin/roles/[^/]+/depts$")),
            // 账号角色分配：把高危权限挂到人
            new Rule("PUT", Pattern.compile("^/api/v1/admin/users/[^/]+/roles$")),
            // 凭据重置：可接管他人账号
            new Rule("POST", Pattern.compile("^/api/v1/admin/users/[^/]+/reset-password$")),
            // 关闭多因素认证：削弱本人账号的第二因子
            new Rule("POST", Pattern.compile("^/api/v1/auth/mfa/disable$")));

    private HighRiskOperations() {
    }

    /** 全部规则（只读，供测试与文档核对）。 */
    public static List<Rule> rules() {
        return RULES;
    }

    /**
     * 判断一次请求是否属于高危写操作。
     *
     * @param method HTTP 方法，大小写不敏感
     * @param path   请求路径或路径模板
     * @return true 表示需要二次确认
     */
    public static boolean covers(String method, String path) {
        if (method == null || path == null || method.isBlank() || path.isBlank()) {
            return false;
        }
        String normalized = method.toUpperCase(Locale.ROOT);
        for (Rule rule : RULES) {
            if (rule.method().equals(normalized) && rule.path().matcher(path).matches()) {
                return true;
            }
        }
        return false;
    }
}
