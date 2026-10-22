package com.beykent.servisrandevu.dto.response;

/**
 * Yoneticinin urettigi gecici parola. Yalnizca bu yanitta BIR KEZ gorunur; sunucuda yalnizca BCrypt ozeti saklanir.
 *
 * @param temporaryPassword kullaniciya iletilecek parola (ilk giriste degistirmesi istenir)
 */
public record TemporaryPasswordResponse(String temporaryPassword) {
}
