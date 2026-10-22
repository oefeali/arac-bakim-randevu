package com.beykent.servisrandevu.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Hibernate {@code status} sutununu ilk olustururken o gunun durum listesini sabitler (H2: eski surumde CHECK kisiti,
 * guncelde ENUM tipi; MySQL: {@code enum(...)} tipi); {@code ddl-auto=update} sonradan eklenen GELMEDI'yi eklemez ve
 * eski veritabaninda "Gelmedi" yazimi kisita takilir. Bu calistirici eski listeyi bir kez kaldirir; gecerli deger
 * denetimi zaten JPA enum eslemesindedir. Tekrar calistirmak zararsizdir.
 *
 * <p>shortcut: elle yazilmis tek seferlik goc; surumlu sema (Flyway) gelince oraya tasinmali.
 */
@Component
@Order(0)
public class AppointmentStatusColumnMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AppointmentStatusColumnMigration.class);

    private final JdbcTemplate jdbc;

    public AppointmentStatusColumnMigration(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            String product = jdbc.execute((ConnectionCallback<String>) c -> c.getMetaData().getDatabaseProductName());
            if ("H2".equals(product)) {
                dropStaleH2Checks();
                widenStaleH2Enum();
            } else if ("MySQL".equals(product)) {
                widenMySqlEnum();
            }
        } catch (DataAccessException e) {
            // goc basarisizsa uygulama yine acilir; yalnizca "Gelmedi" isaretleme hata verir
            log.warn("status sütunu güncellenemedi ({}). Bkz. docs/DEPLOYMENT.md — yükseltme notu.", e.getClass().getSimpleName());
        }
    }

    private void dropStaleH2Checks() {
        List<String> stale = jdbc.queryForList("""
                select tc.constraint_name from information_schema.table_constraints tc
                join information_schema.check_constraints cc
                  on cc.constraint_schema = tc.constraint_schema and cc.constraint_name = tc.constraint_name
                where tc.table_name = 'SERVICE_APPOINTMENTS' and cc.check_clause like '%''BEKLEMEDE''%'
                  and cc.check_clause not like '%''GELMEDI''%'""", String.class);
        for (String name : stale) {
            jdbc.execute("alter table service_appointments drop constraint \"" + name.replace("\"", "") + "\"");
            log.info("service_appointments.status: eski durum kısıtı ({}) kaldırıldı.", name);
        }
    }

    /** Guncel Hibernate H2'de ENUM tipi uretir; GELMEDI'yi icermeyen eski ENUM VARCHAR'a cevrilir. */
    private void widenStaleH2Enum() {
        Integer stale = jdbc.queryForObject("""
                select count(*) from information_schema.columns c
                where c.table_name = 'SERVICE_APPOINTMENTS' and c.column_name = 'STATUS' and c.data_type = 'ENUM'
                  and not exists (select 1 from information_schema.enum_values e
                                  where e.object_schema = c.table_schema and e.object_name = c.table_name
                                    and e.enum_identifier = c.dtd_identifier and e.value_name = 'GELMEDI')""",
                Integer.class);
        if (stale != null && stale > 0) {
            jdbc.execute("alter table service_appointments alter column status set data type varchar(20)");
            log.info("service_appointments.status: eski enum tipi varchar(20) olarak genişletildi.");
        }
    }

    private void widenMySqlEnum() {
        String type = jdbc.queryForObject("""
                select column_type from information_schema.columns
                where table_schema = database() and table_name = 'service_appointments' and column_name = 'status'""",
                String.class);
        if (type != null && type.startsWith("enum(") && !type.contains("'GELMEDI'")) {
            jdbc.execute("alter table service_appointments modify status varchar(20) not null");
            log.info("service_appointments.status: enum tipi varchar(20) olarak genişletildi.");
        }
    }
}
