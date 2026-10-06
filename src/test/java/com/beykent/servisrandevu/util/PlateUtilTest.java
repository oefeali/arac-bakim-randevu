package com.beykent.servisrandevu.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PlateUtilTest {

    @Test
    @DisplayName("farkli yazimlar ayni standart bicime gelir")
    void normalizesVariants() {
        assertThat(PlateUtil.normalize("34mb200")).isEqualTo("34 MB 200");
        assertThat(PlateUtil.normalize(" 34  MB 200 ")).isEqualTo("34 MB 200");
        assertThat(PlateUtil.normalize("34-mb-200")).isEqualTo("34 MB 200");
        assertThat(PlateUtil.normalize("06 BM 5001")).isEqualTo("06 BM 5001");
        assertThat(PlateUtil.normalize("35ABC123")).isEqualTo("35 ABC 123");
    }

    @Test
    @DisplayName("taninmayan bicim yalnizca bosluk/buyuk harf duzeltilir; null null kalir")
    void unknownFormat() {
        assertThat(PlateUtil.normalize("  xyz   99 ")).isEqualTo("XYZ 99");
        assertThat(PlateUtil.normalize(null)).isNull();
    }
}
