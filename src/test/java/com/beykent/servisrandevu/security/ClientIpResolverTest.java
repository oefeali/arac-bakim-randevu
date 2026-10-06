package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.config.SecurityProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientIpResolverTest {

    private ClientIpResolver resolver(int trusted) {
        return new ClientIpResolver(new SecurityProperties(5, 20, 15, 20, 60, trusted, 65536, 30));
    }

    private MockHttpServletRequest req(String remote, String xff) {
        MockHttpServletRequest r = new MockHttpServletRequest();
        r.setRemoteAddr(remote);
        if (xff != null) r.addHeader("X-Forwarded-For", xff);
        return r;
    }

    @Test
    @DisplayName("guvenilir vekil yoksa (varsayilan) X-Forwarded-For ASLA okunmaz: sahte baslik etkisiz")
    void headerIgnoredByDefault() {
        assertThat(resolver(0).resolve(req("203.0.113.9", "1.1.1.1, 2.2.2.2"))).isEqualTo("203.0.113.9");
    }

    @Test
    @DisplayName("1 vekil: SAGdaki adres guvenilir; istemcinin yazdigi soldaki sahte deger yok sayilir")
    void rightMostWithOneProxy() {
        // istemci "X-Forwarded-For: 6.6.6.6" gonderdi; vekil gercek istemciyi (198.51.100.4) sagdan ekledi
        assertThat(resolver(1).resolve(req("10.0.0.1", "6.6.6.6, 198.51.100.4"))).isEqualTo("198.51.100.4");
        assertThat(resolver(1).resolve(req("10.0.0.1", "198.51.100.4"))).isEqualTo("198.51.100.4");
    }

    @Test
    @DisplayName("2 vekil: sagdan 2. adres; zincir beklenenden kisaysa en yakin hop'a (remote) duser; bos/asiri uzun baslik yok sayilir")
    void multipleProxiesAndFallbacks() {
        assertThat(resolver(2).resolve(req("10.0.0.1", "6.6.6.6, 198.51.100.4, 10.0.0.9"))).isEqualTo("198.51.100.4");
        assertThat(resolver(2).resolve(req("10.0.0.1", "198.51.100.4"))).isEqualTo("10.0.0.1");
        assertThat(resolver(1).resolve(req("10.0.0.1", null))).isEqualTo("10.0.0.1");
        assertThat(resolver(1).resolve(req("10.0.0.1", "  "))).isEqualTo("10.0.0.1");
        assertThat(resolver(1).resolve(req("10.0.0.1", "9".repeat(5000)))).isEqualTo("10.0.0.1");
    }
}