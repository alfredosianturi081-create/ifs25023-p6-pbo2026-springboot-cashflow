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
 * Halaman /login dan /register ringan: HTML biasa dari server (tanpa bundel JavaScript Vaadin)
 * sehingga cepat dimuat. Form memakai ID native (login-username, login-password, login-submit,
 * register-fullname, register-username, register-password, register-confirm, register-submit).
 * Setelah login berhasil, HTTP session baru ditandai login dan pengguna diarahkan ke "/".
 *
 * <p>Permintaan internal Vaadin (query "v-r") dan non-form tidak disentuh.</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class LightLoginFilter implements Filter {

    private static final String LOGIN_PATH = "/login";
    private static final String REGISTER_PATH = "/register";
    private static final String HOME_PATH = "/";
    private static final String FORM_TYPE = "application/x-www-form-urlencoded";
    private static final String MESSAGE_MARKER = "<!--MESSAGE-->";
    private static final String FIELDS_MARKER = "<!--FIELDS-->";

    private static final String PAGE = """
            <!doctype html>
            <html lang="id">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>{{title}} | Cash Flow</title>
            <meta name="description" content="{{description}}">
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
            .ok{margin:0 0 8px;padding:10px 12px;border-radius:8px;background:#F0FDF4;border:1px solid #86EFAC;color:#166534}
            .alt{margin:16px 0 0;text-align:right}
            a{color:#1D4ED8;cursor:pointer}
            </style>
            </head>
            <body>
            <main>
            <form method="post" action="{{action}}">
            <h1>{{heading}}</h1>
            <p class="sub">{{subtitle}}</p>
            <!--MESSAGE-->
            <!--FIELDS-->
            <button id="{{submitId}}" type="submit">{{heading}}</button>
            <p class="alt"><a href="{{altHref}}">{{altText}}</a></p>
            </form>
            </main>
            </body>
            </html>
            """;

    private static final String LOGIN_FIELDS = """
            <label for="login-username">Username</label>
            <input id="login-username" name="username" type="text" autocomplete="username" required>
            <label for="login-password">Password</label>
            <input id="login-password" name="password" type="password" autocomplete="current-password" required>
            """;

    private static final String REGISTER_FIELDS = """
            <label for="register-fullname">Nama Lengkap</label>
            <input id="register-fullname" name="fullName" type="text" autocomplete="name" value="{{fullName}}" required>
            <label for="register-username">Username</label>
            <input id="register-username" name="username" type="text" autocomplete="username" value="{{username}}" required>
            <label for="register-password">Password</label>
            <input id="register-password" name="password" type="password" autocomplete="new-password" required>
            <label for="register-confirm">Konfirmasi Password</label>
            <input id="register-confirm" name="confirm" type="password" autocomplete="new-password" required>
            """;

    private final AuthUseCase authUseCase;

    public LightLoginFilter(AuthUseCase authUseCase) {
        this.authUseCase = authUseCase;
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest req && response instanceof HttpServletResponse res
                && isLightRequest(req)) {
            boolean register = REGISTER_PATH.equals(req.getRequestURI());
            String method = req.getMethod();
            if ("POST".equals(method) && isFormPost(req)) {
                if (register) {
                    handleRegister(req, res);
                } else {
                    handleLogin(req, res);
                }
                return;
            }
            if ("GET".equals(method) || "HEAD".equals(method)) {
                String info = !register && "1".equals(req.getParameter("registered"))
                        ? "<p class=\"ok\" role=\"status\">Registrasi berhasil, silakan masuk</p>"
                        : "";
                render(res, register, info, "", "");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    /** Hanya path /login dan /register murni; permintaan internal Vaadin (v-r=...) dibiarkan lewat. */
    private static boolean isLightRequest(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String query = req.getQueryString();
        return (LOGIN_PATH.equals(uri) || REGISTER_PATH.equals(uri))
                && (query == null || !query.contains("v-r="));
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
            redirect(res, HOME_PATH);
        } catch (ValidationException ex) {
            render(res, false, errorMarkup(ex.getMessage()), "", "");
        }
    }

    private void handleRegister(HttpServletRequest req, HttpServletResponse res) throws IOException {
        req.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String fullName = req.getParameter("fullName");
        String username = req.getParameter("username");
        try {
            String password = req.getParameter("password");
            if (password == null || !password.equals(req.getParameter("confirm"))) {
                throw new ValidationException("Konfirmasi password tidak sama");
            }
            authUseCase.register(username, password, fullName);
            redirect(res, LOGIN_PATH + "?registered=1");
        } catch (ValidationException ex) {
            render(res, true, errorMarkup(ex.getMessage()), fullName, username);
        }
    }

    private static String errorMarkup(String message) {
        return "<p class=\"err\" role=\"alert\">" + HtmlUtils.htmlEscape(message) + "</p>";
    }

    private static void redirect(HttpServletResponse res, String location) {
        res.setHeader("Cache-Control", "no-store");
        res.setStatus(HttpServletResponse.SC_SEE_OTHER);
        res.setHeader("Location", location);
    }

    private static void render(HttpServletResponse res, boolean register, String message,
                               String fullName, String username) throws IOException {
        String fields = register
                ? REGISTER_FIELDS
                .replace("{{fullName}}", HtmlUtils.htmlEscape(fullName == null ? "" : fullName))
                .replace("{{username}}", HtmlUtils.htmlEscape(username == null ? "" : username))
                : LOGIN_FIELDS;
        String page = PAGE
                .replace("{{title}}", register ? "Daftar" : "Login")
                .replace("{{description}}", register
                        ? "Buat akun Cash Flow untuk mulai mencatat pemasukan dan pengeluaran serta memantau saldo."
                        : "Masuk ke Cash Flow, aplikasi catatan keuangan pribadi untuk mencatat pemasukan, pengeluaran, dan memantau saldo.")
                .replace("{{action}}", register ? REGISTER_PATH : LOGIN_PATH)
                .replace("{{heading}}", register ? "Daftar" : "Masuk")
                .replace("{{subtitle}}", register
                        ? "Buat akun baru untuk mulai mencatat keuangan"
                        : "Masuk untuk mengelola catatan keuangan kamu")
                .replace("{{submitId}}", register ? "register-submit" : "login-submit")
                .replace("{{altHref}}", register ? LOGIN_PATH : REGISTER_PATH)
                .replace("{{altText}}", register ? "Sudah punya akun? Masuk" : "Belum punya akun? Daftar")
                .replace(MESSAGE_MARKER, message)
                .replace(FIELDS_MARKER, fields);
        res.setStatus(HttpServletResponse.SC_OK);
        res.setContentType("text/html;charset=UTF-8");
        res.setHeader("Cache-Control", "no-store");
        res.setHeader("X-Content-Type-Options", "nosniff");
        res.setHeader("X-Frame-Options", "DENY");
        res.setHeader("Referrer-Policy", "same-origin");
        res.getWriter().write(page);
    }
}