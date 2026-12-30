-- Schema 加固：补齐手机号部分唯一索引、清理与后台分页索引、cms_nav 父级索引。
-- 仅新增索引（幂等），不修改已执行过的 V1–V22。

CREATE UNIQUE INDEX IF NOT EXISTS uk_iam_user_phone
    ON iam_user (phone)
    WHERE deleted_at IS NULL AND phone IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_sys_sms_recipient_created
    ON sys_sms_recipient (created_at);

CREATE INDEX IF NOT EXISTS idx_sys_sms_inbound_received
    ON sys_sms_inbound (received_at DESC);

CREATE INDEX IF NOT EXISTS idx_sys_sms_log_provider_created
    ON sys_sms_log (provider_code, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_sys_sms_log_template_created
    ON sys_sms_log (template_code, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_sys_sms_log_campaign
    ON sys_sms_log (campaign_id)
    WHERE campaign_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_cms_nav_parent
    ON cms_nav (parent_id)
    WHERE deleted_at IS NULL;
