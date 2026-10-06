package com.beykent.servisrandevu.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Yukleme guvenligi: tur, istemci basligina degil dosyanin ilk baytlarina gore belirlenir.
 */
class FileUploadControllerTest {

    @Test
    @DisplayName("gercek resim imzalari taninir")
    void recognizesImages() {
        assertThat(FileUploadController.detectImageExtension(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0})).isEqualTo(".jpg");
        assertThat(FileUploadController.detectImageExtension(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A})).isEqualTo(".png");
        assertThat(FileUploadController.detectImageExtension("GIF89a".getBytes())).isEqualTo(".gif");
        assertThat(FileUploadController.detectImageExtension("RIFF\0\0\0\0WEBP".getBytes())).isEqualTo(".webp");
    }

    @Test
    @DisplayName("resim olmayan icerik (html, exe, svg, bos) reddedilir")
    void rejectsNonImages() {
        assertThat(FileUploadController.detectImageExtension("<html><script>alert(1)</script>".getBytes())).isNull();
        assertThat(FileUploadController.detectImageExtension("MZ\u0090\u0000".getBytes())).isNull();
        assertThat(FileUploadController.detectImageExtension(new byte[0])).isNull();
        assertThat(FileUploadController.detectImageExtension("<svg xmlns=".getBytes())).isNull();
    }
}
