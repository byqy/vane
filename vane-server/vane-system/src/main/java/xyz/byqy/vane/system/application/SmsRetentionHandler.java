package xyz.byqy.vane.system.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 内置任务：按保留期分批清理短信数据（ADR-022 P3），避免长事务与全表锁。 */
@Component
public class SmsRetentionHandler implements JobHandler {

    private static final Logger log = LoggerFactory.getLogger(SmsRetentionHandler.class);
    private static final int BATCH_SIZE = 5000;

    private final JdbcTemplate jdbc;
    private final int logDays;
    private final int recipientDays;
    private final int inboundDays;

    public SmsRetentionHandler(JdbcTemplate jdbc,
                               @Value("${vane.sms.retention.log-days:180}") int logDays,
                               @Value("${vane.sms.retention.recipient-days:90}") int recipientDays,
                               @Value("${vane.sms.retention.inbound-days:180}") int inboundDays) {
        this.jdbc = jdbc;
        this.logDays = logDays;
        this.recipientDays = recipientDays;
        this.inboundDays = inboundDays;
    }

    @Override
    public String name() {
        return "sms-retention";
    }

    @Override
    public void run(String params) {
        int logs = deleteBatched("""
                delete from sys_sms_log
                 where id in (
                     select id from sys_sms_log
                      where created_at < now() - make_interval(days => ?)
                      limit ?
                 )
                """, logDays);
        int recipients = deleteBatched("""
                delete from sys_sms_recipient
                 where id in (
                     select r.id from sys_sms_recipient r
                       join sys_sms_campaign c on r.campaign_id = c.id
                      where c.status in ('DONE', 'CANCELLED')
                        and r.created_at < now() - make_interval(days => ?)
                      limit ?
                 )
                """, recipientDays);
        int inbounds = deleteBatched("""
                delete from sys_sms_inbound
                 where id in (
                     select id from sys_sms_inbound
                      where received_at < now() - make_interval(days => ?)
                      limit ?
                 )
                """, inboundDays);
        log.info("SMS retention cleanup: logs={}, recipients={}, inbounds={}", logs, recipients, inbounds);
    }

    private int deleteBatched(String sql, int days) {
        int total = 0;
        while (true) {
            int deleted = jdbc.update(sql, days, BATCH_SIZE);
            total += deleted;
            if (deleted < BATCH_SIZE) {
                return total;
            }
        }
    }
}
