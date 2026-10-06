package com.beykent.servisrandevu.security;

import com.beykent.servisrandevu.config.SecurityProperties;
import com.beykent.servisrandevu.dto.response.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * JSON istek govdelerine ust sinir koyar (varsayilan 64 KB): devasa govdeler once
 * bellekte ayristirilip sonra reddedilmesin (bellek/CPU tuketimi).
 *
 * <p>Content-Length biliniyorsa dogrudan 413; bilinmiyorsa (chunked) okuma sirasinda sayilir ve
 * sinir asilinca okuma hatasi uretilir. Dosya yukleme (multipart) kendi sinirina (5 MB) sahiptir.
 */
@Component
public class RequestSizeLimitFilter extends OncePerRequestFilter {

    private final long max;
    private final ObjectMapper objectMapper;

    public RequestSizeLimitFilter(SecurityProperties props, ObjectMapper objectMapper) {
        this.max = props.maxJsonBodyBytes();
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String m = request.getMethod();
        boolean writes = "POST".equals(m) || "PUT".equals(m) || "PATCH".equals(m);
        String ct = request.getContentType();
        boolean multipart = ct != null && ct.toLowerCase().startsWith("multipart/");
        return !request.getRequestURI().startsWith("/api/") || !writes || multipart;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long declared = request.getContentLengthLong();
        if (declared > max) {
            ErrorResponse body = ErrorResponse.builder()
                    .timestamp(LocalDateTime.now())
                    .status(HttpStatus.PAYLOAD_TOO_LARGE.value())
                    .error(HttpStatus.PAYLOAD_TOO_LARGE.getReasonPhrase())
                    .message("İstek gövdesi çok büyük (en fazla %d KB).".formatted(max / 1024))
                    .path(request.getRequestURI())
                    .build();
            response.setStatus(HttpStatus.PAYLOAD_TOO_LARGE.value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            objectMapper.writeValue(response.getWriter(), body);
            return;
        }
        chain.doFilter(new LimitedRequest(request, max), response);
    }

    /** Okunan bayt sayisini sayar; sinir asilinca IOException firlatir (Content-Length yalan/chunked durumlari). */
    private static final class LimitedRequest extends HttpServletRequestWrapper {
        private final long max;
        private ServletInputStream stream;

        LimitedRequest(HttpServletRequest request, long max) {
            super(request);
            this.max = max;
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            if (stream == null) {
                stream = new CountingStream(super.getInputStream(), max);
            }
            return stream;
        }

        @Override
        public BufferedReader getReader() throws IOException {
            String enc = getCharacterEncoding();
            Charset cs = enc != null ? Charset.forName(enc) : StandardCharsets.UTF_8;
            return new BufferedReader(new InputStreamReader(getInputStream(), cs));
        }
    }

    private static final class CountingStream extends ServletInputStream {
        private final ServletInputStream delegate;
        private final long max;
        private long count;

        CountingStream(ServletInputStream delegate, long max) {
            this.delegate = delegate;
            this.max = max;
        }

        private void add(long n) throws IOException {
            if (n > 0) {
                count += n;
                if (count > max) {
                    throw new IOException("İstek gövdesi sınırı aşıldı");
                }
            }
        }

        @Override
        public int read() throws IOException {
            int b = delegate.read();
            if (b >= 0) add(1);
            return b;
        }

        @Override
        public int read(byte[] buf, int off, int len) throws IOException {
            int n = delegate.read(buf, off, len);
            add(n);
            return n;
        }

        @Override
        public boolean isFinished() {
            return delegate.isFinished();
        }

        @Override
        public boolean isReady() {
            return delegate.isReady();
        }

        @Override
        public void setReadListener(ReadListener listener) {
            delegate.setReadListener(listener);
        }
    }
}