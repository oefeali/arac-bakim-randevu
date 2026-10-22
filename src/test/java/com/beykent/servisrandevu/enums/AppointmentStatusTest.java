package com.beykent.servisrandevu.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Durum gecis mantigi icin saf (bagimliliksiz) birim testleri.
 */
class AppointmentStatusTest {

    @Test
    @DisplayName("BEKLEMEDE yalnizca ONAYLANDI ve IPTAL'e gecebilir")
    void beklemedeTransitions() {
        assertThat(AppointmentStatus.BEKLEMEDE.canTransitionTo(AppointmentStatus.ONAYLANDI)).isTrue();
        assertThat(AppointmentStatus.BEKLEMEDE.canTransitionTo(AppointmentStatus.IPTAL)).isTrue();
        assertThat(AppointmentStatus.BEKLEMEDE.canTransitionTo(AppointmentStatus.TAMAMLANDI)).isFalse();
    }

    @Test
    @DisplayName("TAMAMLANDI son durumdur, hicbir gecise izin vermez")
    void tamamlandiIsTerminal() {
        for (AppointmentStatus target : AppointmentStatus.values()) {
            assertThat(AppointmentStatus.TAMAMLANDI.canTransitionTo(target)).isFalse();
        }
    }

    @Test
    @DisplayName("GELMEDI yalnizca ONAYLANDI'dan gelinir ve son durumdur")
    void gelmediTransitions() {
        assertThat(AppointmentStatus.ONAYLANDI.canTransitionTo(AppointmentStatus.GELMEDI)).isTrue();
        assertThat(AppointmentStatus.BEKLEMEDE.canTransitionTo(AppointmentStatus.GELMEDI)).isFalse();
        assertThat(AppointmentStatus.DEVAM_EDIYOR.canTransitionTo(AppointmentStatus.GELMEDI)).isFalse();
        assertThat(AppointmentStatus.GELMEDI.isTerminal()).isTrue();
        for (AppointmentStatus target : AppointmentStatus.values()) {
            assertThat(AppointmentStatus.GELMEDI.canTransitionTo(target)).isFalse();
        }
    }

    @Test
    @DisplayName("Ayni duruma veya null'a gecis gecersizdir")
    void sameOrNullIsInvalid() {
        assertThat(AppointmentStatus.ONAYLANDI.canTransitionTo(AppointmentStatus.ONAYLANDI)).isFalse();
        assertThat(AppointmentStatus.ONAYLANDI.canTransitionTo(null)).isFalse();
    }

    @Test
    @DisplayName("Aktif durumlar BEKLEMEDE/ONAYLANDI/DEVAM_EDIYOR; son durumlar TAMAMLANDI/IPTAL")
    void activeAndTerminal() {
        assertThat(AppointmentStatus.ACTIVE).containsExactlyInAnyOrder(
                AppointmentStatus.BEKLEMEDE, AppointmentStatus.ONAYLANDI, AppointmentStatus.DEVAM_EDIYOR);
        assertThat(AppointmentStatus.TAMAMLANDI.isTerminal()).isTrue();
        assertThat(AppointmentStatus.IPTAL.isTerminal()).isTrue();
        assertThat(AppointmentStatus.BEKLEMEDE.isTerminal()).isFalse();
        assertThat(AppointmentStatus.DEVAM_EDIYOR.isActive()).isTrue();
    }

    @Test
    @DisplayName("Yalnizca BEKLEMEDE duzenlenebilir/silinebilir")
    void onlyBeklemedeIsEditable() {
        assertThat(AppointmentStatus.BEKLEMEDE.isEditable()).isTrue();
        assertThat(AppointmentStatus.ONAYLANDI.isEditable()).isFalse();
        assertThat(AppointmentStatus.TAMAMLANDI.isEditable()).isFalse();
    }
}
