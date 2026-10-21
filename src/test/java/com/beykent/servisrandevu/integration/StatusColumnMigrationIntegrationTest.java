package com.beykent.servisrandevu.integration;

import com.beykent.servisrandevu.config.AppointmentStatusColumnMigration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Eski surumde olusmus veritabani: Hibernate {@code status} sutununa o gunun deger listesini sabitlemisti
 * (eski surumde CHECK kisiti, guncel surumde H2 ENUM tipi) ve {@code ddl-auto=update} GELMEDI'yi eklemez.
 * DDL kendi kendine commit ettiginden testler islemsiz calisir; her iki sonuc da (ENUM/VARCHAR) tum degerleri kabul eder.
 */
class StatusColumnMigrationIntegrationTest extends AbstractIntegrationTest {

    private static final String OLD_VALUES = "'BEKLEMEDE','ONAYLANDI','DEVAM_EDIYOR','TAMAMLANDI','IPTAL'";

    @Autowired JdbcTemplate jdbc;
    @Autowired AppointmentStatusColumnMigration migration;

    @AfterEach
    void cleanUp() {
        jdbc.execute("alter table service_appointments drop constraint if exists stale_status_check");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("eski surum: GELMEDI'yi bilmeyen CHECK kisiti kaldirilir")
    void dropsStaleCheck() {
        jdbc.execute("alter table service_appointments add constraint stale_status_check check (status in (" + OLD_VALUES + "))");
        assertThat(staleChecks()).isEqualTo(1);

        migration.run(null);

        assertThat(staleChecks()).isZero();
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("guncel surum: GELMEDI'yi bilmeyen ENUM sutunu VARCHAR'a cevrilir")
    void widensStaleEnum() {
        jdbc.execute("alter table service_appointments alter column status set data type enum(" + OLD_VALUES + ")");

        migration.run(null);

        assertThat(statusType()).isEqualTo("CHARACTER VARYING");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    @DisplayName("GELMEDI'yi iceren ENUM sutununa dokunulmaz")
    void keepsCurrentEnum() {
        jdbc.execute("alter table service_appointments alter column status set data type enum(" + OLD_VALUES + ",'GELMEDI')");

        migration.run(null);

        assertThat(statusType()).isEqualTo("ENUM");
    }

    private String statusType() {
        return jdbc.queryForObject("select data_type from information_schema.columns "
                + "where table_name = 'SERVICE_APPOINTMENTS' and column_name = 'STATUS'", String.class);
    }

    private int staleChecks() {
        return jdbc.queryForObject("""
                select count(*) from information_schema.table_constraints tc
                join information_schema.check_constraints cc
                  on cc.constraint_schema = tc.constraint_schema and cc.constraint_name = tc.constraint_name
                where tc.table_name = 'SERVICE_APPOINTMENTS' and cc.check_clause like '%''BEKLEMEDE''%'
                  and cc.check_clause not like '%''GELMEDI''%'""", Integer.class);
    }
}
