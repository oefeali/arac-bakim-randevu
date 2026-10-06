package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.config.SecurityProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

/**
 * Istemci IP adresini GUVENLI cozer.
 *
 * <p>{@code X-Forwarded-For} basligini istemci istedigi gibi yazabilir; en SOLdaki deger sahte olabilir.
 * Bu yuzden varsayilan olarak baslik hic okunmaz ({@code trustedProxies = 0}). Guvenilir ters vekil varsa
 * deger SAGdan okunur: yalnizca en yakin vekilin ekledigi adres guvenilirdir.
 * Hiz sinirlari (giris, kayit) bu adresi anahtar olarak kullanir.
 */
@Component
public class ClientIpResolver {

    private static final int MAX_HEADER = 1024;

    private final SecurityProperties props;

    public ClientIpResolver(SecurityProperties props) {
        this.props = props;
    }

    public String resolve(HttpServletRequest request) {
        String remote = request.getRemoteAddr();
        int trusted = props.trustedProxies();
        if (trusted <= 0) {
            return remote;
        }
        String xff = request.getHeader("X-Forwarded-For");
        if (xff == null || xff.isBlank() || xff.length() > MAX_HEADER) {
            return remote;
        }
        return pick(xff, trusted, remote);
    }

    /** Sagdan {@code trusted}. adresi secer; zincir beklenenden kisaysa en yakin hop'a (remote) duser. */
    static String pick(String xff, int trusted, String remote) {
        String[] parts = xff.split(",");
        int idx = parts.length - trusted;
        if (idx < 0) {
            return remote;
        }
        String ip = parts[idx].trim();
        return ip.isEmpty() ? remote : ip;
    }
}