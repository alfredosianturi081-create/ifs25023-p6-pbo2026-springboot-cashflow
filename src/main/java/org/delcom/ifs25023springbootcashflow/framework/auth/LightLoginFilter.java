package org.delcom.ifs25023springbootcashflow.framework.auth;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.delcom.ifs25023springbootcashflow.domain.entity.User;
import org.delcom.ifs25023springbootcashflow.domain.exception.ValidationException;
import org.delcom.ifs25023springbootcashflow.usecase.AuthUseCase;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Halaman /login ringan: HTML biasa dari server (tanpa bundel JavaScript Vaadin) sehingga cepat dimuat.
 * Form memakai ID native login-username, login-password, dan login-submit. Setelah login berhasil,
 * HTTP session baru ditandai login dan pengguna diarahkan ke "/", lalu sesi dipulihkan oleh AuthSession (tanpa cookie buatan sendiri).
 *
 * <p>Permintaan internal Vaadin (query "v-r") dan non-form tidak disentuh. Halaman tetap bisa dibuka
 * walau sudah login. Header menolak caching dan embedding agar halaman bersifat privat.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class LightLoginFilter implements Filter {

    private static final String LOGIN_PATH = "/login";
    private static final String HOME_PATH = "/";
    private static final String FORM_TYPE = "application/x-www-form-urlencoded";
    private static final String ERROR_MARKER = "<!--ERROR-->";

    private static final String PAGE = """
            <!doctype html>
            <html lang="id">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>Login | Cash Flow</title>
            <meta name="description" content="Masuk ke Cash Flow, aplikasi catatan keuangan pribadi untuk mencatat pemasukan, pengeluaran, dan memantau saldo.">
            <meta name="theme-color" content="#2563EB">
            <link rel="icon" type="image/png" href="/icons/icon.png">
            <style>
            *{box-sizing:border-box}
            body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;background:#F3F4F6;color:#111827;font-family:system-ui,-apple-system,"Segoe UI",Roboto,Helvetica,Arial,sans-serif;font-size:16px;line-height:1.5}
            main{width:100%;max-width:420px;padding:16px}
            form{background:#FFFFFF;border:1px solid #E5E7EB;border-radius:12px;padding:22px;box-shadow:0 8px 24px rgba(15,23,42,.08)}
            h1{margin:0 0 4px;font-size:1.6rem;line-height:1.2}
            .sub{margin:0 0 14px;color:#4B5563}
            label{display:block;margin:12px 0 4px;font-weight:600;color:#374151}
            input{width:100%;padding:10px 12px;border:1px solid #6B7280;border-radius:8px;font-size:1rem;color:#111827;background:#FFFFFF}
            input:focus{outline:3px solid #93C5FD;border-color:#1D4ED8}
            button{width:100%;margin-top:18px;padding:11px 14px;border:0;border-radius:8px;background:#1D4ED8;color:#FFFFFF;font-size:1rem;font-weight:600;cursor:pointer}
            button:hover{background:#1E40AF}
            .err{margin:0 0 8px;padding:10px 12px;border-radius:8px;background:#FEF2F2;border:1px solid #FCA5A5;color:#991B1B}
            .alt{margin:16px 0 0;text-align:right}
            a{color:#1D4ED8;cursor:pointer}
            </style>
            </head>
            <body>
            <main>
            <form method="post" action="/login">
            <h1>Masuk</h1>
            <p class="sub">Masuk untuk mengelola catatan keuangan kamu</p>
            <!--ERROR-->
            <label for="login-username">Username</label>
            <input id="login-username" name="username" type="text" autocomplete="username" required>
            <label for="login-password">Password</label>
            <input id="login-password" name="password" type="password" autocomplete="current-password" required>
            <button id="login-submit" type="submit">Masuk</button>
            <p class="alt"><a href="/register">Belum punya akun? Daftar</a></p>
            </form>
            </main>
            </body>
            </html>
            """;

    private final AuthUseCase authUseCase;

    public LightLoginFilter(AuthUseCase authUseCase) {
        this.authUseCase = authUseCase;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest req && response instanceof HttpServletResponse res
                && isLoginRequest(req)) {
            String method = req.getMethod();
            if ("POST".equals(method) && isFormPost(req)) {
                handleLogin(req, res);
                return;
            }
            if ("GET".equals(method) || "HEAD".equals(method)) {
                render(res, null);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    /** Hanya path /login murni; permintaan internal Vaadin (v-r=...) dibiarkan lewat. */
    private static boolean isLoginRequest(HttpServletRequest req) {
        String query = req.getQueryString();
        return LOGIN_PATH.equals(req.getRequestURI()) && (query == null || !query.contains("v-r="));
    }

    private static boolean isFormPost(HttpServletRequest req) {
        String type = req.getContentType();
        return type != null && type.toLowerCase(Locale.ROOT).startsWith(FORM_TYPE);
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse res) throws IOException {
        req.setCharacterEncoding(StandardCharsets.UTF_8.name());
        try {
            User user = authUseCase.login(req.getParameter("username"), req.getParameter("password"));
            // Sesi lama (mis. berisi penanda "sudah logout") dibuang; sesi baru dibuat dan ditandai login.
            HttpSession oldSession = req.getSession(false);
            if (oldSession != null) {
                oldSession.invalidate();
            }
            AuthSession.markLoggedIn(req.getSession(true), user.getId());
            res.setHeader("Cache-Control", "no-store");
            res.setStatus(HttpServletResponse.SC_SEE_OTHER);
            res.setHeader("Location", HOME_PATH);
        } catch (ValidationException ex) {
            render(res, ex.getMessage());
        }
    }

    private static void render(HttpServletResponse res, String errorMessage) throws IOException {
        String error = errorMessage == null
                ? ""
                : "<p class=\"err\" role=\"alert\">" + HtmlUtils.htmlEscape(errorMessage) + "</p>";
        res.setStatus(HttpServletResponse.SC_OK);
        res.setContentType("text/html;charset=UTF-8");
        res.setHeader("Cache-Control", "no-store");
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("X-Frame-Options", "DENY");
        res.setHeader("Referrer-Policy", "same-origin");
        res.getWriter().write(PAGE.replace(ERROR_MARKER, error));
    }
}