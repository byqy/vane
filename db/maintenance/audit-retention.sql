-- 审计日志保留期清理（ADR-023 §8、docs/07 §10）。
--
-- 应用账号对 sys_oper_log / iam_login_log 只有 INSERT / SELECT，清理必须由部署侧
-- 维护账号执行。执行前请按备份策略归档。
--
-- 用法：
--   psql "$DB_URL" -v ON_ERROR_STOP=1 -v retention_days=730 -f db/maintenance/audit-retention.sql
-- 或使用包装脚本：
--   powershell -ExecutionPolicy Bypass -File .\db\maintenance\audit-retention.ps1
--   sh ./db/maintenance/audit-retention.sh

SET lock_timeout = '5s';
SET statement_timeout = '5min';

-- 注入为 psql 会话参数，供分批循环读取
SELECT set_config('vane.retention_days', :'retention_days', false);

DO $$
DECLARE
    v_days integer := current_setting('vane.retention_days')::integer;
    v_cutoff timestamptz := now() - make_interval(days => v_days);
    v_deleted integer;
BEGIN
    IF v_days < 1 OR v_days > 36500 THEN
        RAISE EXCEPTION 'retention_days out of range: %', v_days;
    END IF;

    LOOP
        DELETE FROM sys_oper_log
         WHERE id IN (
             SELECT id FROM sys_oper_log
              WHERE created_at < v_cutoff
              LIMIT 5000
         );
        GET DIAGNOSTICS v_deleted = ROW_COUNT;
        EXIT WHEN v_deleted = 0;
    END LOOP;

    LOOP
        DELETE FROM iam_login_log
         WHERE id IN (
             SELECT id FROM iam_login_log
              WHERE created_at < v_cutoff
              LIMIT 5000
         );
        GET DIAGNOSTICS v_deleted = ROW_COUNT;
        EXIT WHEN v_deleted = 0;
    END LOOP;
END;
$$;
